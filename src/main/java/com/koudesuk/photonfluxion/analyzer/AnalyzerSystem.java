package com.koudesuk.photonfluxion.analyzer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.block.OpticalShutterBlock;
import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;
import com.koudesuk.photonfluxion.config.PhotonConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Every machine behind one Collision Chamber, in all dimensions. It is made of sections: what feeds the chamber, and what
 * feeds each Entangled Mirror whose other half sends its light out into another section. A section hangs on its pair and on
 * nothing else, so once the pair is parted it is gone, together with what the analyzer remembers of it.
 * <p>
 * A view is what the screen shows at a time, one tab: the chamber's section with those close to it, and one more for every
 * section that is in another dimension or too far away to share a view.
 */
final class AnalyzerSystem {
    /** Up to this many blocks apart, both mirrors of a pair are shown in the same view. */
    private static final double VIEW_REACH = 150.0;
    private static final int MAX_VIEWS = 16;
    /** Legs end right on the face of what stops them; this far on they are inside it. */
    private static final double PAST_FACE = 1.0E-3;

    /** What one tab shows. */
    static final class View {
        final GlobalPos root;
        /** Null when the dimension does not exist any more. */
        final @Nullable ServerLevel level;
        /** The mirror where the light of this view goes on, and the number of the view that one is in; null and -1 for the chamber's. */
        final @Nullable GlobalPos exit;
        final int parent;
        /** Whether beams can get from here to the exit. */
        final boolean linked;
        final Set<BlockPos> machines = new LinkedHashSet<>();
        final Map<BlockPos, BeamEmitterBlockEntity> emitters = new LinkedHashMap<>();

        private View(MinecraftServer server, GlobalPos root, @Nullable GlobalPos exit, int parent, boolean linked) {
            this.root = root;
            this.level = server.getLevel(root.dimension());
            this.exit = exit;
            this.parent = parent;
            this.linked = linked;
        }

        boolean holds(GlobalPos machine) {
            return machine.dimension().equals(root.dimension()) && machines.contains(machine.pos());
        }
    }

    private final MinecraftServer server;
    private final int limit = PhotonConfig.ANALYZER_MAX_MACHINES.getAsInt();
    private final List<View> views = new ArrayList<>();
    /** In the order they are found, so each comes after the one it hangs on. */
    private final List<Section> sections = new ArrayList<>();
    private final Set<GlobalPos> roots = new HashSet<>();
    /** The emitters of each level, by what their beams are meant for. */
    private final Map<ServerLevel, Map<BlockPos, List<BeamEmitterBlockEntity>>> aimed = new HashMap<>();

    /** Walks the whole system and brings what the analyzer remembers up to date. */
    AnalyzerSystem(MinecraftServer server, GlobalPos chamber, PhotonAnalyzerBlockEntity analyzer) {
        this.server = server;
        roots.add(chamber);
        views.add(new View(server, chamber, null, -1, true));
        sections.add(new Section(chamber, null, views.getFirst()));
        Map<GlobalPos, List<BlockPos>> remembered = new HashMap<>();
        analyzer.sections().forEach(section -> remembered.put(section.root(), section.machines()));
        for (int i = 0; i < sections.size(); i++) {
            Section section = sections.get(i);
            section.walk(remembered.getOrDefault(section.root, List.of()));
        }
        analyzer.remember(memory(analyzer.sections()));
    }

    /** The chamber's first. */
    List<View> views() {
        return views;
    }

    /** The view with that root, or the chamber's when there is none (any more). */
    View view(@Nullable GlobalPos root) {
        return views.stream().filter(view -> view.root.equals(root)).findFirst().orElse(views.getFirst());
    }

    /**
     * The sections as they are now, and those before that cannot be told because the mirror they hang on is not loaded.
     */
    private List<PhotonAnalyzerBlockEntity.Section> memory(List<PhotonAnalyzerBlockEntity.Section> before) {
        List<PhotonAnalyzerBlockEntity.Section> now = new ArrayList<>(sections.stream().map(Section::memory).toList());
        for (PhotonAnalyzerBlockEntity.Section old : before) {
            GlobalPos exit = old.exit().orElse(null);
            if (exit != null && !roots.contains(old.root()) && !isLoaded(exit) && now.stream()
                    .anyMatch(section -> section.root().dimension().equals(exit.dimension()) && section.machines().contains(exit.pos()))) {
                now.add(old);
            }
        }
        return now;
    }

    private boolean isLoaded(GlobalPos pos) {
        ServerLevel level = server.getLevel(pos.dimension());
        return level != null && LoadedChunks.at(level, pos.pos()) != null;
    }

    private List<BeamEmitterBlockEntity> aimedAt(ServerLevel level, BlockPos target) {
        return aimed.computeIfAbsent(level, AnalyzerSystem::byTarget).getOrDefault(target, List.of());
    }

    private static Map<BlockPos, List<BeamEmitterBlockEntity>> byTarget(ServerLevel level) {
        Map<BlockPos, List<BeamEmitterBlockEntity>> map = new HashMap<>();
        for (BeamEmitterBlockEntity emitter : ActiveBeams.in(level)) {
            BlockPos target = intendedTarget(level, emitter.tracedPath());
            if (target != null) {
                map.computeIfAbsent(target, key -> new ArrayList<>()).add(emitter);
            }
        }
        return map;
    }

    /** The receiver this full path ends in, or the chamber whose chassis stops it; null for anything else. */
    private static @Nullable BlockPos intendedTarget(ServerLevel level, @Nullable BeamPath traced) {
        if (traced == null || traced.target() == null || LoadedChunks.at(level, traced.target()) == null) {
            return null;
        }
        if (traced.end() == BeamEnd.RECEIVED) {
            return traced.target();
        }
        if (traced.end() == BeamEnd.BLOCKED && MachineBlockEntity.at(level, traced.target()) instanceof CollisionChamberBlockEntity chamber) {
            return chamber.getBlockPos();
        }
        return null;
    }

    /** The light of {@code exit}, a mirror of {@code from}, comes in at the other one: a section of its own hangs on that. */
    private void followPair(View from, EntangledMirrorBlockEntity exit) {
        GlobalPos entrance = exit.twin();
        if (entrance == null || !roots.add(entrance)) {
            return;
        }
        GlobalPos here = GlobalPos.of(from.root.dimension(), exit.getBlockPos());
        View view = from;
        if (!entrance.dimension().equals(here.dimension()) || entrance.pos().distSqr(here.pos()) > VIEW_REACH * VIEW_REACH) {
            if (views.size() >= MAX_VIEWS) {
                return;
            }
            view = new View(server, entrance, here, views.indexOf(from), exit.isLinked());
            views.add(view);
        }
        sections.add(new Section(entrance, here, view));
    }

    /** The machines whose light comes in at one place, found breadth first from there. */
    private final class Section {
        private final GlobalPos root;
        private final @Nullable GlobalPos exit;
        private final View view;
        private final Set<BlockPos> machines = new LinkedHashSet<>();
        /** Remembered, but not to be seen now: not loaded, or one too many for the view. */
        private final List<BlockPos> unseen = new ArrayList<>();
        private final Set<BlockPos> emitters = new HashSet<>();
        private final Set<BlockPos> receivers = new HashSet<>();
        private final ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        private Section(GlobalPos root, @Nullable GlobalPos exit, View view) {
            this.root = root;
            this.exit = exit;
            this.view = view;
        }

        /** What feeds the root first, then (once nothing new turns up) the remembered machines and what feeds them. */
        private void walk(List<BlockPos> remembered) {
            ServerLevel level = view.level;
            if (level == null) {
                unseen.addAll(remembered);
                return;
            }
            if (LoadedChunks.at(level, root.pos()) != null) {
                include(root.pos());
                queue.add(root.pos());
                drain(level);
            }
            for (BlockPos member : remembered) {
                if (!machines.contains(member) && !recall(level, member)) {
                    unseen.add(member);
                }
            }
            drain(level);
        }

        private void drain(ServerLevel level) {
            while (!queue.isEmpty()) {
                BlockPos receiver = queue.poll();
                if (receivers.add(receiver)) {
                    aimedAt(level, receiver).forEach(emitter -> add(level, emitter));
                }
            }
        }

        /** Takes a remembered machine in again, or forgets it when it is gone; false when it cannot be seen now. */
        private boolean recall(ServerLevel level, BlockPos member) {
            if (LoadedChunks.at(level, member) == null) {
                return false;
            }
            return switch (LoadedChunks.blockEntity(level, member)) {
                case BeamEmitterBlockEntity emitter -> add(level, emitter);
                case MachineBlockEntity _ -> include(member);
                case null, default -> true;
            };
        }

        private boolean add(ServerLevel level, BeamEmitterBlockEntity emitter) {
            BlockPos pos = emitter.getBlockPos();
            if (!include(pos)) {
                return false;
            }
            if (!emitters.add(pos)) {
                return true;
            }
            view.emitters.put(pos, emitter);
            BeamPath traced = emitter.tracedPath();
            if (traced != null) {
                traced.mirrors().forEach(this::include);
                traced.legs().forEach(leg -> includeShutters(level, leg));
            }
            switch (emitter) {
                case EntangledMirrorBlockEntity exit -> followPair(view, exit);
                case PhotonReleaserBlockEntity releaser -> includeLiquefier(level, pos.relative(releaser.inputSide()));
                case BeamReceiver _ -> queue.add(pos);
                default -> {}
            }
            return true;
        }

        /** False when the view is full. */
        private boolean include(BlockPos machine) {
            if (view.machines.size() >= limit && !view.machines.contains(machine)) {
                return false;
            }
            view.machines.add(machine);
            machines.add(machine);
            return true;
        }

        private void includeLiquefier(ServerLevel level, BlockPos pos) {
            if (LoadedChunks.blockEntity(level, pos) instanceof PhotonLiquefierBlockEntity) {
                include(pos);
            }
        }

        /** The Optical Shutters this leg runs through or ends at: each of them can cut the beam off. */
        private void includeShutters(ServerLevel level, BeamRay leg) {
            BlockGetter.<Boolean, Section>traverseBlocks(leg.from(), leg.to().add(leg.dir().scale(PAST_FACE)), this, (section, cell) -> {
                LevelChunk chunk = LoadedChunks.at(level, cell);
                if (chunk != null && chunk.getBlockState(cell).getBlock() instanceof OpticalShutterBlock) {
                    section.include(cell.immutable());
                }
                return null;
            }, section -> null);
        }

        private PhotonAnalyzerBlockEntity.Section memory() {
            return new PhotonAnalyzerBlockEntity.Section(root, Optional.ofNullable(exit), Stream.concat(machines.stream(), unseen.stream())
                    .filter(pos -> !pos.equals(root.pos())).limit(limit).toList());
        }
    }
}

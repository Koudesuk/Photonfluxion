package com.koudesuk.photonfluxion.analyzer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamCrossings;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.beam.BeamTracer;
import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.block.WrenchActions;
import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.compat.claims.ClaimProtection;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Beam;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Machine;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.SceneBlock;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Summary;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Collects the system of one Collision Chamber on the server: the chamber, every beam meant for it, and upstream of
 * those every beam meant for a condenser of the system, with the mirrors on their way. A beam is "meant for" the
 * receiver its full traced path ends in (a crossing beam may still annihilate it on the way), or the chamber whose
 * chassis stops it. Machines the analyzer remembers from earlier stay in the system even when their beam no longer
 * reaches it.
 * <p>
 * With a preview (unsaved settings of one machine), every beam of the system is traced again as if the machine were
 * set that way, crossing beams included; the world itself does not change.
 */
public final class AnalyzerNetwork {
    private static final double HALF_BLOCK = 0.5;

    /** Unsaved settings of one machine, shown in the view only. */
    public record Preview(BlockPos pos, MachineSettings settings) {}

    /** What one player gets, and the machines their actions may touch. */
    public record Result(AnalyzerSnapshotPayload payload, Set<BlockPos> machines) {}

    public static Result collect(ServerLevel level, ServerPlayer player, int containerId, PhotonAnalyzerBlockEntity analyzer,
            @Nullable Preview preview) {
        CollisionChamberBlockEntity chamber = analyzer.chamber();
        if (chamber == null) {
            Summary summary = new Summary(analyzer.status().ordinal(), 0, 0, 0, 0L, 0L, 0, 0, 0, 0, -1, 0L, 0L);
            BlockPos at = analyzer.link() != null ? analyzer.link().pos() : analyzer.getBlockPos();
            return new Result(new AnalyzerSnapshotPayload(containerId, at, summary, List.of(), List.of(), List.of(), false), Set.of());
        }
        BlockPos chamberPos = chamber.getBlockPos();
        SystemGraph system = new SystemGraph(level, PhotonConfig.ANALYZER_MAX_MACHINES.getAsInt());
        system.walk(chamberPos, analyzer);

        Set<BlockPos> found = new LinkedHashSet<>(system.machines);
        found.remove(chamberPos);
        analyzer.remember(found);
        analyzer.forget(system.gone);

        Map<BlockPos, Double> shares = new HashMap<>();
        for (CollisionChamberBlockEntity.BeamShare share : chamber.beamShares()) {
            shares.merge(share.source(), share.collided(), Double::sum);
        }
        Map<BlockPos, Beam> previewBeams = preview == null ? Map.of() : previewBeams(level, system, preview);
        List<Beam> beams = new ArrayList<>();
        long emittedTotal = 0L;
        long lostTotal = 0L;
        for (BeamEmitterBlockEntity emitter : system.emitters) {
            Beam real = beam(level, emitter, chamberPos, shares);
            if (real == null) {
                continue;
            }
            emittedTotal += real.emitted();
            lostTotal += real.emitted() - real.delivered();
            Beam previewed = previewBeams.get(emitter.getBlockPos());
            beams.add(previewed != null ? previewed : real);
        }

        List<SceneBlock> blocks = new ArrayList<>();
        List<Machine> machineList = new ArrayList<>();
        for (BlockPos pos : system.machines) {
            if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
                continue;
            }
            blocks.add(new SceneBlock(pos, machine.getBlockState(), machine.getUpdateTag(level.registryAccess())));
            int[] values = new int[machine.kind().valueCount()];
            for (int i = 0; i < values.length; i++) {
                values[i] = machine.menuValue(i);
            }
            machineList.add(new Machine(pos, machine.kind().ordinal(), values, mayEdit(level, player, pos),
                    WrenchActions.canTurn(machine.getBlockState())));
        }

        Summary summary = new Summary(analyzer.status().ordinal(),
                chamber.menuValue(CollisionChamberBlockEntity.STATUS),
                chamber.menuValue(CollisionChamberBlockEntity.CONDENSED_BEAMS),
                chamber.menuValue(CollisionChamberBlockEntity.WEAK_BEAMS),
                chamber.menuValue(CollisionChamberBlockEntity.INPUT),
                chamber.menuValue(CollisionChamberBlockEntity.COLLIDED),
                chamber.menuValue(CollisionChamberBlockEntity.GENERATED),
                (int) Math.round(analyzer.averageGeneration()),
                chamber.menuValue(CollisionChamberBlockEntity.ENERGY),
                chamber.menuValue(CollisionChamberBlockEntity.ENERGY_CAPACITY),
                analyzer.stabilityPermille(),
                emittedTotal,
                lostTotal);
        return new Result(new AnalyzerSnapshotPayload(containerId, chamberPos, summary, blocks, machineList, beams, preview != null),
                Set.copyOf(system.machines));
    }

    /** Whether this player may change the machine at {@code pos}: not in adventure mode, and no claim forbids it. */
    public static boolean mayEdit(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return player.mayBuild() && ClaimProtection.mayAffect(level, player.getUUID(), pos);
    }

    /** The machines and emitters of one system, found breadth first from the chamber. */
    private static final class SystemGraph {
        private final ServerLevel level;
        private final int limit;
        private final Map<BlockPos, List<BeamEmitterBlockEntity>> byTarget = new HashMap<>();
        private final Set<BlockPos> machines = new LinkedHashSet<>();
        private final List<BeamEmitterBlockEntity> emitters = new ArrayList<>();
        private final Set<BlockPos> emitterPositions = new HashSet<>();
        private final Set<BlockPos> visited = new HashSet<>();
        private final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        /** Remembered positions where there is no machine any more. */
        private final List<BlockPos> gone = new ArrayList<>();

        SystemGraph(ServerLevel level, int limit) {
            this.level = level;
            this.limit = limit;
            for (BeamEmitterBlockEntity emitter : ActiveBeams.in(level)) {
                BlockPos target = intendedTarget(level, emitter.tracedPath());
                if (target != null) {
                    byTarget.computeIfAbsent(target, key -> new ArrayList<>()).add(emitter);
                }
            }
        }

        /** The chamber's beams first, then (once nothing new turns up) the remembered machines and what feeds them. */
        void walk(BlockPos chamberPos, PhotonAnalyzerBlockEntity analyzer) {
            machines.add(chamberPos);
            queue.add(chamberPos);
            drain();
            for (BlockPos member : analyzer.members()) {
                if (machines.size() >= limit) {
                    break;
                }
                if (machines.contains(member) || !level.isLoaded(member)) {
                    continue;
                }
                if (level.getBlockEntity(member) instanceof BeamEmitterBlockEntity emitter) {
                    add(emitter);
                } else if (level.getBlockEntity(member) instanceof MachineBlockEntity) {
                    machines.add(member);
                } else {
                    gone.add(member);
                }
            }
            drain();
        }

        private void drain() {
            while (!queue.isEmpty() && machines.size() < limit) {
                BlockPos target = queue.poll();
                if (!visited.add(target)) {
                    continue;
                }
                for (BeamEmitterBlockEntity emitter : byTarget.getOrDefault(target, List.of())) {
                    if (machines.size() >= limit) {
                        break;
                    }
                    add(emitter);
                }
            }
        }

        private void add(BeamEmitterBlockEntity emitter) {
            if (!emitterPositions.add(emitter.getBlockPos())) {
                return;
            }
            machines.add(emitter.getBlockPos());
            emitters.add(emitter);
            BeamPath traced = emitter.tracedPath();
            for (BlockPos mirror : traced == null ? List.<BlockPos>of() : traced.mirrors()) {
                if (machines.size() < limit) {
                    machines.add(mirror);
                }
            }
            if (emitter instanceof BeamReceiver) {
                queue.add(emitter.getBlockPos());
            }
        }
    }

    /**
     * Every beam of the system as it would go if the previewed machine were set that way: the settings go on its block
     * entity for the length of this call only (nothing is synced or saved), so the tracer, the mirrors and the emitters
     * all use their usual code. Crossing beams then annihilate by the same rules as in the world
     * ({@link BeamCrossings#cuts}), among every live condensed beam of the level: the system's beams and any other
     * beam that passes the previewed machine are traced again, the rest keep their current paths. Beams that end up
     * exactly as they are keep their real data. Only geometry is previewed: a condenser's input faces still follow its
     * real facing.
     */
    private static Map<BlockPos, Beam> previewBeams(ServerLevel level, SystemGraph system, Preview preview) {
        if (!system.machines.contains(preview.pos()) || !(level.getBlockEntity(preview.pos()) instanceof MachineBlockEntity machine)
                || !preview.settings().fits(machine.getBlockState())) {
            return Map.of();
        }
        Map<BlockPos, Beam> beams = new HashMap<>();
        Runnable undo = preview.settings().applyTo(machine, false);
        try {
            AABB near = new AABB(preview.pos()).inflate(1.0);
            Map<BeamEmitterBlockEntity, BeamPath> full = new LinkedHashMap<>();
            for (BeamEmitterBlockEntity emitter : ActiveBeams.in(level)) {
                BeamPath current = emitter.tracedPath();
                boolean retrace = system.emitterPositions.contains(emitter.getBlockPos()) || current == null || passes(current, near);
                full.put(emitter, retrace
                        ? BeamTracer.trace(level, emitter.getBlockPos(), emitter.emissionOrigin(), emitter.emissionDirection(), emitter.emissionRange())
                        : current);
            }
            List<BeamEmitterBlockEntity> live = full.keySet().stream()
                    .filter(emitter -> emitter.beamKind() == BeamKind.CONDENSED && emitter.emittedFlux() > 0)
                    .toList();
            double[] cuts = BeamCrossings.cuts(level, live.stream().map(full::get).toList(),
                    live.stream().map(BeamEmitterBlockEntity::owner).toList());
            Map<BeamEmitterBlockEntity, Double> cutOf = new HashMap<>();
            for (int i = 0; i < live.size(); i++) {
                cutOf.put(live.get(i), cuts[i]);
            }
            for (BeamEmitterBlockEntity emitter : system.emitters) {
                BeamPath whole = full.get(emitter);
                if (whole == null) {
                    continue;
                }
                BeamPath path = whole.cutAt(cutOf.getOrDefault(emitter, Double.POSITIVE_INFINITY));
                BeamPath real = emitter.path();
                if (real == null || !path.points().equals(real.points()) || path.end() != real.end()) {
                    beams.put(emitter.getBlockPos(), previewBeam(level, emitter, whole, path));
                }
            }
        } finally {
            undo.run();
        }
        return beams;
    }

    /** Whether any leg of {@code path} runs through {@code box}. */
    private static boolean passes(BeamPath path, AABB box) {
        List<Vec3> points = path.points();
        for (int i = 0; i + 1 < points.size(); i++) {
            if (box.contains(points.get(i)) || box.clip(points.get(i), points.get(i + 1)).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** {@code whole}: the full previewed path; {@code path}: the same, ended where a crossing beam annihilates it. */
    private static Beam previewBeam(ServerLevel level, BeamEmitterBlockEntity emitter, BeamPath whole, BeamPath path) {
        long emitted = emitter.emittedFlux();
        boolean received = path.end() == BeamEnd.RECEIVED && path.target() != null;
        long delivered = received ? BeamTracer.attenuate(emitted, path.mirrors().size()) : 0L;
        return new Beam(emitter.getBlockPos(), emitter.beamKind() == BeamKind.CONDENSED, emitted, delivered, path.mirrors().size(),
                path.end().ordinal(), path.target(), List.copyOf(path.points()), lostPart(whole, path), received ? margin(level, path) : -1,
                -1L);
    }

    /** The receiver this full path ends in, or the chamber whose chassis stops it; null for anything else. */
    private static @Nullable BlockPos intendedTarget(ServerLevel level, @Nullable BeamPath traced) {
        if (traced == null || traced.target() == null) {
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

    private static @Nullable Beam beam(ServerLevel level, BeamEmitterBlockEntity emitter, BlockPos chamberPos, Map<BlockPos, Double> shares) {
        BeamPath traced = emitter.tracedPath();
        BeamPath path = emitter.path();
        if (traced == null || path == null) {
            return null;
        }
        long emitted = emitter.emittedFlux();
        boolean received = path.end() == BeamEnd.RECEIVED && path.target() != null;
        long delivered = received ? BeamTracer.attenuate(emitted, path.mirrors().size()) : 0L;
        long collided = received && path.target().equals(chamberPos)
                ? (long) Math.floor(shares.getOrDefault(emitter.getBlockPos(), 0.0))
                : -1L;
        return new Beam(emitter.getBlockPos(), emitter.beamKind() == BeamKind.CONDENSED, emitted, delivered,
                path.mirrors().size(), path.end().ordinal(), path.target(), List.copyOf(path.points()), lostPart(traced, path),
                received ? margin(level, path) : -1, collided);
    }

    /** The rest of the intended path after the point where a crossing beam annihilated it. */
    private static List<Vec3> lostPart(BeamPath traced, BeamPath path) {
        if (path.end() != BeamEnd.CROSSED || path.points().size() < 2) {
            return List.of();
        }
        List<Vec3> lost = new ArrayList<>();
        lost.add(path.points().getLast());
        int next = path.points().size() - 1;
        if (next < traced.points().size()) {
            lost.addAll(traced.points().subList(next, traced.points().size()));
        }
        return lost;
    }

    /**
     * Aim margin, 0..1000: how centered the beam meets every mirror on its way (distance of the bounce from the mirror
     * pivot, against half a block) and its receiver (distance of its axis from the receiver's center, against the
     * receiver's radius). The worst of them counts; 1000 is dead center.
     */
    private static int margin(ServerLevel level, BeamPath path) {
        List<Vec3> points = path.points();
        double margin = 1.0;
        for (int i = 0; i < path.mirrors().size() && i + 1 < points.size(); i++) {
            if (level.getBlockEntity(path.mirrors().get(i)) instanceof MirrorBlockEntity mirror) {
                margin = Math.min(margin, 1.0 - points.get(i + 1).distanceTo(mirror.planePoint()) / HALF_BLOCK);
            }
        }
        BlockPos target = path.target();
        if (target != null && points.size() >= 2) {
            boolean chamber = level.getBlockEntity(target) instanceof CollisionChamberBlockEntity;
            Vec3 center = chamber ? Vec3.atLowerCornerOf(target).add(ChamberStructure.RECEIVER_OFFSET) : Vec3.atCenterOf(target);
            double radius = chamber ? ChamberStructure.RECEIVER_RADIUS : HALF_BLOCK;
            margin = Math.min(margin, 1.0 - axisDistance(points.get(points.size() - 2), points.getLast(), center) / radius);
        }
        return (int) Math.round(Math.clamp(margin, 0.0, 1.0) * 1000.0);
    }

    /** Distance from {@code point} to the line through {@code a} and {@code b}. */
    private static double axisDistance(Vec3 a, Vec3 b, Vec3 point) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1.0E-12) {
            return point.distanceTo(b);
        }
        dir = dir.normalize();
        Vec3 offset = point.subtract(a);
        return offset.subtract(dir.scale(offset.dot(dir))).length();
    }

    private AnalyzerNetwork() {}
}

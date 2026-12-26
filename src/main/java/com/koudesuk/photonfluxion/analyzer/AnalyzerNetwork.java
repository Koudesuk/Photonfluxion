package com.koudesuk.photonfluxion.analyzer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamCrossings;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamTracer;
import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.block.WrenchActions;
import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorMachine;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.compat.claims.ClaimProtection;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Beam;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Machine;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.SceneBlock;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Summary;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Tab;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Collects the system of one Collision Chamber on the server: the chamber, every beam meant for it, and upstream of
 * those every beam meant for a condenser of the system, with the mirrors and shutters on their way. A beam is "meant for"
 * the receiver its full traced path ends in (a crossing beam may still annihilate it on the way), or the chamber whose
 * chassis stops it. A beam that comes out of an Entangled Mirror is followed up at the other one, wherever that is, and a
 * Releaser brings the Liquefier behind it. Machines the analyzer remembers from earlier stay in the system even when their
 * beam no longer reaches it. {@link AnalyzerSystem} finds them and sorts them into tabs; a snapshot holds one of those.
 * <p>
 * With a preview (unsaved settings of one machine), every beam of the tab is traced again as if the machine were
 * set that way, crossing beams included; the world itself does not change.
 */
public final class AnalyzerNetwork {
    private static final double HALF_BLOCK = 0.5;

    /** Unsaved settings of one machine, shown in the view only. */
    public record Preview(GlobalPos machine, MachineSettings settings) {}

    /** What one player gets, and the machines their actions may touch. */
    public record Result(AnalyzerSnapshotPayload payload, Set<GlobalPos> machines) {}

    /** {@code open}: the root of the tab to show; the chamber's own when it is null, or not there (any more). */
    public static Result collect(ServerLevel level, ServerPlayer player, int containerId, PhotonAnalyzerBlockEntity analyzer,
            @Nullable GlobalPos open, @Nullable Preview preview) {
        CollisionChamberBlockEntity chamber = analyzer.chamber();
        if (chamber == null) {
            Summary summary = new Summary(analyzer.status().ordinal(), 0, 0, 0, 0L, 0L, 0, 0, 0, 0, -1, 0L, 0L);
            GlobalPos at = analyzer.link() != null ? analyzer.link() : GlobalPos.of(level.dimension(), analyzer.getBlockPos());
            return new Result(new AnalyzerSnapshotPayload(containerId, List.of(new Tab(at, null, -1, analyzer.status().ordinal())), 0, summary,
                    List.of(), List.of(), List.of(), false), Set.of());
        }
        AnalyzerSystem system = new AnalyzerSystem(level.getServer(), GlobalPos.of(level.dimension(), chamber.getBlockPos()), analyzer);
        AnalyzerSystem.View view = system.view(open);
        boolean previewing = preview != null && view.holds(preview.machine());

        List<SceneBlock> blocks = new ArrayList<>();
        List<Machine> machines = new ArrayList<>();
        List<Beam> beams = new ArrayList<>();
        if (view.level != null) {
            addMachines(view.level, player, view, blocks, machines);
            beams.addAll(beams(view.level, view, chamber, previewing ? preview : null));
        }
        long emitted = 0L;
        long lost = 0L;
        for (BeamEmitterBlockEntity emitter : view.emitters.values()) {
            emitted += sent(emitter);
            lost += sent(emitter) - delivered(emitter);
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
                emitted,
                lost);
        List<Tab> tabs = system.views().stream().map(tab -> new Tab(tab.root, tab.exit, tab.parent, status(tab, analyzer))).toList();
        return new Result(new AnalyzerSnapshotPayload(containerId, tabs, system.views().indexOf(view), summary, blocks, machines, beams, previewing),
                view.machines.stream().map(pos -> GlobalPos.of(view.root.dimension(), pos)).collect(Collectors.toUnmodifiableSet()));
    }

    /** The analyzer's own status for the chamber's tab; for the others that of the Entangled Mirror their light comes in at. */
    private static int status(AnalyzerSystem.View view, PhotonAnalyzerBlockEntity analyzer) {
        if (view.exit == null) {
            return analyzer.status().ordinal();
        }
        BlockPos root = view.root.pos();
        return view.linked && view.level != null && LoadedChunks.blockEntity(view.level, root) instanceof EntangledMirrorBlockEntity mirror
                ? mirror.status().ordinal() : MachineStatus.TWIN_ASLEEP.ordinal();
    }

    private static void addMachines(ServerLevel level, ServerPlayer player, AnalyzerSystem.View view, List<SceneBlock> blocks, List<Machine> machines) {
        for (BlockPos pos : view.machines) {
            if (!(LoadedChunks.blockEntity(level, pos) instanceof MachineBlockEntity machine)) {
                continue;
            }
            blocks.add(new SceneBlock(pos, machine.getBlockState(), machine.getUpdateTag(level.registryAccess())));
            int[] values = new int[machine.kind().valueCount()];
            for (int i = 0; i < values.length; i++) {
                values[i] = machine.menuValue(i);
            }
            machines.add(new Machine(pos, machine.kind().ordinal(), values, mayEdit(level, player, pos),
                    WrenchActions.canTurn(machine.getBlockState())));
        }
    }

    /** The beams of this view, as they are or, where a preview changes them, as they would be. */
    private static List<Beam> beams(ServerLevel level, AnalyzerSystem.View view, CollisionChamberBlockEntity chamber, @Nullable Preview preview) {
        Map<BlockPos, Double> shares = new HashMap<>();
        for (CollisionChamberBlockEntity.BeamShare share : chamber.beamShares()) {
            shares.merge(share.source(), share.collided(), Double::sum);
        }
        // positions alone do not tell dimensions apart
        BlockPos chamberPos = chamber.getLevel() == level ? chamber.getBlockPos() : null;
        Map<BlockPos, Beam> previewed = preview == null ? Map.of() : previewBeams(level, view, preview);
        List<Beam> beams = new ArrayList<>();
        for (BeamEmitterBlockEntity emitter : view.emitters.values()) {
            Beam beam = previewed.getOrDefault(emitter.getBlockPos(), beam(level, emitter, chamberPos, shares));
            if (beam != null) {
                beams.add(beam);
            }
        }
        return beams;
    }

    /** Photons this machine sends off now, once its beam has a path. */
    private static long sent(BeamEmitterBlockEntity emitter) {
        return emitter.tracedPath() == null || emitter.path() == null ? 0L : emitter.emittedFlux();
    }

    /** Photons of this machine's beam that arrive now. */
    private static long delivered(BeamEmitterBlockEntity emitter) {
        BeamPath path = emitter.path();
        return path != null && isReceived(path) ? BeamTracer.attenuate(sent(emitter), path.mirrors().size()) : 0L;
    }

    private static boolean isReceived(BeamPath path) {
        return path.end() == BeamEnd.RECEIVED && path.target() != null;
    }

    /** Whether this player may change the machine at {@code pos}: not in adventure mode, and no claim forbids it. */
    public static boolean mayEdit(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return player.mayBuild() && ClaimProtection.mayAffect(level, player.getUUID(), pos);
    }

    /**
     * Every beam of the view as it would go if the previewed machine were set that way: the settings go on its block
     * entity for the length of this call only (nothing is synced or saved), so the tracer, the mirrors and the emitters
     * all use their usual code. Crossing beams then annihilate by the same rules as in the world
     * ({@link BeamCrossings#cuts}), among every live condensed beam of the level: the view's beams and any other
     * beam that passes the previewed machine are traced again, the rest keep their current paths. Beams that end up
     * exactly as they are keep their real data. Only geometry is previewed: a condenser's input faces still follow its
     * real facing.
     */
    private static Map<BlockPos, Beam> previewBeams(ServerLevel level, AnalyzerSystem.View view, Preview preview) {
        BlockPos pos = preview.machine().pos();
        if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)
                || !preview.settings().fits(machine.getBlockState())) {
            return Map.of();
        }
        Map<BlockPos, Beam> beams = new HashMap<>();
        Runnable undo = preview.settings().applyTo(machine, false);
        try {
            AABB near = new AABB(pos).inflate(1.0);
            Map<BeamEmitterBlockEntity, BeamPath> full = new LinkedHashMap<>();
            for (BeamEmitterBlockEntity emitter : ActiveBeams.in(level)) {
                BeamPath current = emitter.tracedPath();
                boolean retrace = view.emitters.containsKey(emitter.getBlockPos()) || current == null || passes(current, near);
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
            for (BeamEmitterBlockEntity emitter : view.emitters.values()) {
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
        boolean received = isReceived(path);
        long delivered = received ? BeamTracer.attenuate(emitted, path.mirrors().size()) : 0L;
        return new Beam(emitter.getBlockPos(), emitter.beamKind() == BeamKind.CONDENSED, emitted, delivered, path.mirrors().size(),
                path.end().ordinal(), path.target(), List.copyOf(path.points()), lostPart(whole, path), received ? margin(level, path) : -1,
                -1L);
    }

    /** {@code chamberPos}: null when the chamber is in another dimension. */
    private static @Nullable Beam beam(ServerLevel level, BeamEmitterBlockEntity emitter, @Nullable BlockPos chamberPos, Map<BlockPos, Double> shares) {
        BeamPath traced = emitter.tracedPath();
        BeamPath path = emitter.path();
        if (traced == null || path == null) {
            return null;
        }
        boolean received = isReceived(path);
        long collided = received && path.target().equals(chamberPos)
                ? (long) Math.floor(shares.getOrDefault(emitter.getBlockPos(), 0.0))
                : -1L;
        return new Beam(emitter.getBlockPos(), emitter.beamKind() == BeamKind.CONDENSED, sent(emitter), delivered(emitter),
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
            if (LoadedChunks.blockEntity(level, path.mirrors().get(i)) instanceof MirrorBlockEntity mirror) {
                margin = Math.min(margin, 1.0 - points.get(i + 1).distanceTo(mirror.planePoint()) / HALF_BLOCK);
            }
        }
        BlockPos target = path.target();
        if (target != null && points.size() >= 2) {
            BlockEntity receiver = LoadedChunks.blockEntity(level, target);
            boolean chamber = receiver instanceof CollisionChamberBlockEntity;
            Vec3 center = chamber ? Vec3.atLowerCornerOf(target).add(ChamberStructure.RECEIVER_OFFSET)
                    : receiver instanceof MirrorMachine mirror ? mirror.planePoint() : Vec3.atCenterOf(target);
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

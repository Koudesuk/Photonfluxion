package com.koudesuk.photonfluxion.item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.block.MultiblockPartBlock;
import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightProjectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.Gimbal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Photon Detector auto-aim, in two ways. {@link #point} turns any machine that can turn towards a target; a Mirror does it
 * with the beam that hits it now. {@link #aim} turns a Mirror so a beam goes source -> mirror -> target, with or without light.
 * <p>
 * The mirror normal is the bisector of the reversed incoming direction and the direction to the target, aimed at
 * the mirror's plane point (the plane passes through it whatever the angles). In {@link #aim} a source that can turn, a
 * Condenser or an Entangled Mirror, is turned to that point as well; other sources must already shoot at the mirror. Nothing
 * turns unless everything fits, and every refusal says why.
 * <p>
 * Any block can be the target. One that takes beams gets the beam where it takes it, any other one where it was clicked.
 * <p>
 * The way of a hard light road counts as a beam in both, whether the projector runs or not.
 */
final class BeamAimer {
    /** How far from the middle of a mirror a beam may pass and still count as one for this mirror. */
    private static final double REACH = 0.5;
    /** Rounds of working out where a beam bounces: enough for any that still hits the mirror's cell. */
    private static final int ROUNDS = 8;

    /** Why nothing was turned; the message is shown to the player. */
    static final class Refused extends Exception {
        private final Component reason;

        Refused(String key, Object... args) {
            super(key, null, false, false);
            this.reason = Component.translatable("photonfluxion.detector.error." + key, args);
        }

        Component reason() {
            return reason;
        }
    }

    /** What the player clicked as the target: a block, and the middle of the side they clicked. */
    record Target(BlockPos pos, Vec3 spot) {
        /**
         * The side is where the block's shape ends: the top of a slab is lower than the top of its cell. Beams go through the
         * middle of an Optical Shutter, whatever side of it was clicked.
         */
        static Target of(UseOnContext context) {
            BlockPos pos = context.getClickedPos();
            if (context.getLevel().getBlockEntity(pos) instanceof OpticalShutterBlockEntity shutter) {
                return new Target(pos, shutter.aimPoint());
            }
            Direction.Axis axis = context.getClickedFace().getAxis();
            return new Target(pos, Vec3.atCenterOf(pos).with(axis, context.getClickLocation().get(axis)));
        }
    }

    /** Beam arriving at the mirror; a source that has to turn for it comes with the angles it needs. */
    private record Incoming(BeamRay ray, @Nullable Aimable source, @Nullable Angles angles) {
        Incoming(BeamRay ray) {
            this(ray, null, null);
        }
    }

    /** Machines that can send a beam to a mirror. */
    static void checkSource(Level level, BlockPos pos) throws Refused {
        switch (level.getBlockEntity(pos)) {
            case PhotonCollectorBlockEntity _ -> {}
            case PhotonReleaserBlockEntity _ -> {}
            case PhotonCondenserBlockEntity _ -> {}
            case MirrorBlockEntity _ -> {}
            case EntangledMirrorBlockEntity _ -> {}
            case HardLightProjectorBlockEntity _ -> {}
            case null, default -> throw new Refused("bad_source", name(level, pos));
        }
    }

    /** Turns the mirror (and a source that can turn); returns the success message. */
    static Component aim(Level level, MirrorBlockEntity mirror, BlockPos sourcePos, Target target) throws Refused {
        BlockPos mirrorPos = mirror.getBlockPos();
        if (sourcePos.equals(mirrorPos) || target.pos().equals(mirrorPos)) {
            throw new Refused("self");
        }
        Incoming incoming = incoming(level, sourcePos, mirror);
        mirror.setAngles(reflecting(level, mirror, incoming.ray(), target));
        boolean both = incoming.source() != null && incoming.angles() != null;
        if (both) {
            incoming.source().setAngles(incoming.angles());
        }
        return Component.translatable(both ? "photonfluxion.detector.aimed_both" : "photonfluxion.detector.aimed",
                name(level, sourcePos), name(level, target.pos()));
    }

    /** Points a machine at the target, so that the beam it sends, reflects or lets through goes there; returns the success message. */
    static Component point(Level level, Aimable machine, Optional<BlockPos> source, Target target) throws Refused {
        Vec3 at = machine.aimPoint();
        BlockPos pos = BlockPos.containing(at);
        if (target.pos().equals(pos)) {
            throw new Refused("self");
        }
        if (machine instanceof MirrorBlockEntity mirror) {
            return reflect(level, mirror, source, target);
        }
        Vec3 end = machine instanceof PhotonCondenserBlockEntity ? reach(level, target, at) : eitherEnd(level, target, at);
        machine.setAngles(fitting(machine, end.subtract(at)));
        return Component.translatable("photonfluxion.detector.pointed", name(level, pos), name(level, target.pos()));
    }

    /** A mirror turns all its beams together, so with several of them the player has to say which one is to get to the target. */
    private static Component reflect(Level level, MirrorBlockEntity mirror, Optional<BlockPos> source, Target target) throws Refused {
        Map<BlockPos, BeamRay> arriving = arriving(level, mirror);
        if (arriving.isEmpty()) {
            throw new Refused("no_beam");
        }
        BlockPos from = arriving.size() == 1 ? arriving.keySet().iterator().next() : source.filter(arriving::containsKey).orElse(null);
        if (from == null) {
            throw new Refused("several_beams", arriving.size());
        }
        mirror.setAngles(reflecting(level, mirror, arriving.get(from), target));
        int others = arriving.size() - 1;
        return others == 0 ? Component.translatable("photonfluxion.detector.aimed", name(level, from), name(level, target.pos()))
                : Component.translatable("photonfluxion.detector.aimed_others", name(level, from), name(level, target.pos()), others);
    }

    /**
     * The beams that hit this mirror now, front or back, or that would if it did not look past them; by the machine or mirror
     * they come from. Several from the same one come the same way, so the one closest to the middle stands for them.
     */
    static Map<BlockPos, BeamRay> arriving(Level level, MirrorBlockEntity mirror) {
        Vec3 middle = mirror.planePoint();
        List<ActiveBeams.Leg> legs = new ArrayList<>(ActiveBeams.into(level, mirror.getBlockPos()));
        for (HardLightProjectorBlockEntity projector : HardLightProjectorBlockEntity.in(level)) {
            if (projector.path() != null) {
                legs.addAll(ActiveBeams.into(projector.getBlockPos(), projector.path(), mirror.getBlockPos()));
            }
        }
        Map<BlockPos, BeamRay> arriving = new LinkedHashMap<>();
        for (ActiveBeams.Leg leg : legs) {
            if (leg.ray().distanceTo(middle) <= REACH) {
                arriving.merge(leg.from(), leg.ray(), (a, b) -> b.distanceTo(middle) < a.distanceTo(middle) ? b : a);
            }
        }
        return arriving;
    }

    /**
     * The angles at which the mirror sends a beam that arrives along {@code incoming} to the target.
     * <p>
     * A beam through the middle of the cell passes the plane point an eighth of a block beside it, and goes on as far beside
     * the line from there to the target. Machines and mirrors have room for that, and beams between mirrors stay level. On a
     * plain block it could end blocks away from the spot, so there it counts where the beam bounces. That depends on the
     * angles in turn, hence the rounds.
     */
    private static Angles reflecting(Level level, MirrorBlockEntity mirror, BeamRay incoming, Target target) throws Refused {
        Vec3 at = mirror.planePoint();
        Vec3 receiver = receiver(level, target, at);
        Vec3 normal = halfway(incoming.dir(), (receiver != null ? receiver : target.spot()).subtract(at));
        for (int i = 0; receiver == null && i < ROUNDS; i++) {
            Vec3 bounce = incoming.at(at.subtract(incoming.from()).dot(normal) / incoming.dir().dot(normal));
            normal = halfway(incoming.dir(), target.spot().subtract(bounce));
        }
        return fitting(mirror, normal);
    }

    /** The normal of a mirror that turns a beam along {@code incoming} into one along {@code out}. */
    private static Vec3 halfway(Vec3 incoming, Vec3 out) throws Refused {
        Vec3 normal = out.normalize().subtract(incoming);
        if (normal.lengthSqr() < 1.0E-6) {
            throw new Refused("straight");
        }
        return normal.normalize();
    }

    /** The angles that turn the machine's axis along {@code dir}, if it can turn that far. */
    private static Angles fitting(Aimable machine, Vec3 dir) throws Refused {
        Angles angles = machine.anglesFor(dir);
        Gimbal gimbal = machine.gimbal();
        if (gimbal.accepts(angles)) {
            return angles;
        }
        throw gimbal.yawLimit() > 0.0F
                ? new Refused("condenser_angle", degrees(gimbal.yawLimit()), degrees(Mth.wrapDegrees(angles.yaw())), degrees(angles.pitch()))
                : new Refused("mirror_angle", degrees(angles.pitch()));
    }

    private static Incoming incoming(Level level, BlockPos pos, MirrorBlockEntity mirror) throws Refused {
        Vec3 at = mirror.planePoint();
        return switch (level.getBlockEntity(pos)) {
            case PhotonCondenserBlockEntity condenser -> {
                BeamRay ray = between(condenser.pivot(), at);
                yield new Incoming(ray, condenser, fitting(condenser, ray.dir()));
            }
            case EntangledMirrorBlockEntity exit -> {
                // its beam leaves straight ahead of its front, which can look anywhere
                BeamRay ray = between(exit.planePoint(), at);
                yield new Incoming(ray, exit, exit.anglesFor(ray.dir()));
            }
            // the beam it sends here now, or the one it would send if it were aimed at this mirror
            case MirrorBlockEntity other -> new Incoming(arriving(level, mirror).getOrDefault(pos, between(other.planePoint(), at)));
            case PhotonCollectorBlockEntity collector -> straight(collector, collector.emissionOrigin(), collector.emissionDirection(), at);
            case PhotonReleaserBlockEntity releaser -> straight(releaser, releaser.emissionOrigin(), releaser.emissionDirection(), at);
            case HardLightProjectorBlockEntity projector -> straight(projector, projector.roadOrigin(), projector.roadDirection(), at);
            case null, default -> throw new Refused("bad_source", name(level, pos));
        };
    }

    private static BeamRay between(Vec3 from, Vec3 to) {
        return new BeamRay(from, to, to.subtract(from).normalize());
    }

    /** A beam that cannot be turned: it must already pass through the mirror cell. */
    private static Incoming straight(MachineBlockEntity source, Vec3 origin, Vec3 dir, Vec3 at) throws Refused {
        double along = at.subtract(origin).dot(dir);
        if (along <= 0.0 || origin.add(dir.scale(along)).distanceTo(at) > REACH) {
            throw new Refused("collector_miss", source.getDisplayName());
        }
        return new Incoming(new BeamRay(origin, origin.add(dir.scale(along)), dir));
    }

    /**
     * Beams go either way through an Optical Shutter, and an Entangled Mirror takes and sends them with the same front. So these
     * two can also look at the machine a beam comes from.
     */
    private static Vec3 eitherEnd(Level level, Target target, Vec3 from) throws Refused {
        return switch (level.getBlockEntity(target.pos())) {
            case PhotonCollectorBlockEntity collector -> collector.emissionOrigin();
            case PhotonReleaserBlockEntity releaser -> releaser.emissionOrigin();
            case HardLightProjectorBlockEntity projector -> projector.roadOrigin();
            case PhotonCondenserBlockEntity condenser when atOutput(condenser, from) -> condenser.pivot();
            case null, default -> reach(level, target, from);
        };
    }

    private static boolean atOutput(PhotonCondenserBlockEntity condenser, Vec3 from) {
        return Direction.getApproximateNearest(from.subtract(Vec3.atCenterOf(condenser.getBlockPos()))) == condenser.facing();
    }

    /** The point that a beam from the machine around {@code from} must reach at the target. */
    private static Vec3 reach(Level level, Target target, Vec3 from) throws Refused {
        Vec3 receiver = receiver(level, target, from);
        return receiver != null ? receiver : target.spot();
    }

    /** The same if it is a machine that takes beams, or null for any other block. */
    private static @Nullable Vec3 receiver(Level level, Target target, Vec3 from) throws Refused {
        Component sender = name(level, BlockPos.containing(from));
        BlockPos machine = MultiblockPartBlock.resolve(level, target.pos());
        return switch (level.getBlockEntity(machine)) {
            case MirrorBlockEntity other -> other.planePoint();
            case PhotonCondenserBlockEntity condenser -> {
                if (atOutput(condenser, from)) {
                    throw new Refused("output_face");
                }
                yield Vec3.atCenterOf(machine);
            }
            case CollisionChamberBlockEntity _ -> Vec3.atLowerCornerOf(machine).add(ChamberStructure.RECEIVER_OFFSET);
            case PhotonActivatorBlockEntity activator -> activatorTarget(machine, activator.facing(), from, sender);
            case EntangledMirrorBlockEntity entrance -> {
                // it is not turned: where its front looks is also where the beams from the other side go
                Vec3 point = entrance.planePoint();
                if (from.subtract(point).dot(entrance.normal()) <= 0.0) {
                    throw new Refused("mirror_back");
                }
                yield point;
            }
            case PhotonLiquefierBlockEntity liquefier -> {
                Vec3 center = Vec3.atCenterOf(machine);
                if (!liquefier.takesBeams(Direction.getApproximateNearest(from.subtract(center)))) {
                    throw new Refused("liquefier_face", sender);
                }
                yield center;
            }
            case PhotonRiderBlockEntity _ -> {
                // beams that start beside a platform pass through it
                if (RiderStructure.touches(machine, BlockPos.containing(from))) {
                    throw new Refused("rider_beside", sender);
                }
                yield Vec3.atCenterOf(machine);
            }
            case null, default -> null;
        };
    }

    /**
     * A Photon Activator only takes a beam that enters its back square on, travelling along its facing. So the
     * sender must sit in the column right behind the back face; the target is then the point of the back face straight
     * ahead of it, which makes the beam exactly perpendicular.
     */
    private static Vec3 activatorTarget(BlockPos machine, Direction facing, Vec3 from, Component sender) throws Refused {
        Vec3 along = facing.getUnitVec3();
        Vec3 offset = from.subtract(Vec3.atCenterOf(machine));
        double behind = -offset.dot(along);
        Vec3 sideways = offset.add(along.scale(behind));
        if (behind <= 0.5 || Math.abs(sideways.x) >= 0.5 || Math.abs(sideways.y) >= 0.5 || Math.abs(sideways.z) >= 0.5) {
            throw new Refused("activator_behind", sender);
        }
        return from.add(along.scale(behind - 0.5));
    }

    static Component name(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock().getName();
    }

    private static String degrees(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private BeamAimer() {}
}

package com.koudesuk.photonfluxion.item;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.machine.Angles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Photon Detector auto-aim: turns the bound mirror so a beam goes source -> mirror -> target.
 * <p>
 * The mirror normal is the bisector of the reversed incoming direction and the direction to the target, aimed at
 * the mirror's plane point (the plane passes through it whatever the angles). A Condenser source also turns its
 * nozzle at that point; other sources must already shoot at the mirror. Nothing turns unless everything fits,
 * and every refusal says why.
 */
final class MirrorAimer {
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

    /** Beam arriving at the mirror; a Condenser source also carries the nozzle angles it needs. */
    private record Incoming(Vec3 direction, @Nullable PhotonCondenserBlockEntity condenser, @Nullable Angles nozzle) {}

    /** Machines that can send a beam to a mirror. */
    static void checkSource(Level level, BlockPos pos) throws Refused {
        switch (level.getBlockEntity(pos)) {
            case PhotonCollectorBlockEntity _ -> {}
            case PhotonCondenserBlockEntity _ -> {}
            case MirrorBlockEntity _ -> {}
            case null, default -> throw new Refused("bad_source", name(level, pos));
        }
    }

    /** Turns the mirror (and a Condenser source); returns the success message. */
    static Component aim(Level level, MirrorBlockEntity mirror, BlockPos sourcePos, BlockPos targetPos) throws Refused {
        BlockPos mirrorPos = mirror.getBlockPos();
        if (sourcePos.equals(mirrorPos) || ChamberStructure.resolve(level, targetPos).equals(mirrorPos)) {
            throw new Refused("self");
        }
        Vec3 at = mirror.planePoint();
        Incoming incoming = incoming(level, sourcePos, at);
        Vec3 toTarget = target(level, targetPos, at).subtract(at).normalize();
        Vec3 normal = toTarget.subtract(incoming.direction());
        if (normal.lengthSqr() < 1.0E-6) {
            throw new Refused("straight");
        }
        Angles angles = mirror.anglesFor(normal.normalize());
        if (!mirror.gimbal().accepts(angles)) {
            throw new Refused("mirror_angle", degrees(angles.pitch()));
        }

        mirror.setAngles(angles);
        boolean condenser = incoming.condenser() != null && incoming.nozzle() != null;
        if (condenser) {
            incoming.condenser().setAngles(incoming.nozzle());
        }
        return Component.translatable(condenser ? "photonfluxion.detector.aimed_both" : "photonfluxion.detector.aimed",
                name(level, sourcePos), name(level, targetPos));
    }

    private static Incoming incoming(Level level, BlockPos pos, Vec3 at) throws Refused {
        return switch (level.getBlockEntity(pos)) {
            case PhotonCondenserBlockEntity condenser -> {
                Vec3 out = at.subtract(condenser.pivot());
                Angles nozzle = condenser.anglesFor(out);
                if (!condenser.gimbal().accepts(nozzle)) {
                    throw new Refused("condenser_angle", degrees(condenser.gimbal().yawLimit()),
                            degrees(Mth.wrapDegrees(nozzle.yaw())), degrees(nozzle.pitch()));
                }
                yield new Incoming(out.normalize(), condenser, nozzle);
            }
            case MirrorBlockEntity other -> new Incoming(at.subtract(other.planePoint()).normalize(), null, null);
            case PhotonCollectorBlockEntity collector -> {
                // fixed straight output: it must already pass through the mirror cell
                Vec3 origin = collector.emissionOrigin();
                Vec3 dir = collector.emissionDirection();
                double along = at.subtract(origin).dot(dir);
                if (along <= 0.0 || origin.add(dir.scale(along)).distanceTo(at) > 0.5) {
                    throw new Refused("collector_miss");
                }
                yield new Incoming(dir, null, null);
            }
            case null, default -> throw new Refused("bad_source", name(level, pos));
        };
    }

    /** The point the reflected beam must reach on the machine at {@code pos}. */
    private static Vec3 target(Level level, BlockPos pos, Vec3 from) throws Refused {
        BlockPos machine = ChamberStructure.resolve(level, pos);
        return switch (level.getBlockEntity(machine)) {
            case MirrorBlockEntity other -> other.planePoint();
            case PhotonCondenserBlockEntity condenser -> {
                Vec3 center = Vec3.atCenterOf(machine);
                if (Direction.getApproximateNearest(from.subtract(center)) == condenser.facing()) {
                    throw new Refused("output_face");
                }
                yield center;
            }
            case CollisionChamberBlockEntity _ -> Vec3.atLowerCornerOf(machine).add(ChamberStructure.RECEIVER_OFFSET);
            case PhotonActivatorBlockEntity activator -> activatorTarget(machine, activator.facing(), from);
            case null, default -> throw new Refused("bad_target", name(level, pos));
        };
    }

    /**
     * A Photon Activator only takes a beam that enters its back square on, travelling along its facing. So the
     * mirror must sit in the column right behind the back face; the target is then the point of the back face straight
     * ahead of it, which makes the reflected beam exactly perpendicular.
     */
    private static Vec3 activatorTarget(BlockPos machine, Direction facing, Vec3 from) throws Refused {
        Vec3 along = facing.getUnitVec3();
        Vec3 offset = from.subtract(Vec3.atCenterOf(machine));
        double behind = -offset.dot(along);
        Vec3 sideways = offset.add(along.scale(behind));
        if (behind <= 0.5 || Math.abs(sideways.x) >= 0.5 || Math.abs(sideways.y) >= 0.5 || Math.abs(sideways.z) >= 0.5) {
            throw new Refused("activator_behind");
        }
        return from.add(along.scale(behind - 0.5));
    }

    static Component name(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock().getName();
    }

    private static String degrees(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private MirrorAimer() {}
}

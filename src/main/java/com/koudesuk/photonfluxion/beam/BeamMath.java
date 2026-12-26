package com.koudesuk.photonfluxion.beam;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Angle conventions shared by game logic and renderers.
 * <p>
 * Every model points "north" (-Z) at rest. {@code direction(yaw, pitch) = Ry(yaw) * Rx(pitch) * (0,0,-1)} with
 * right-handed rotations, which is exactly what {@code Axis.YP/XP.rotationDegrees} do in the renderers.
 * Positive pitch points up. A block facing is just another yaw: {@link #facingYaw(Direction)}.
 */
public final class BeamMath {
    /** Coarser than the noise of angles stored as floats, far finer than the 0.1° a machine can be turned by. */
    private static final double ALIGNMENT_STEPS = 1.0E6;

    public static Vec3 direction(double yawDeg, double pitchDeg) {
        double yaw = Math.toRadians(yawDeg);
        double pitch = Math.toRadians(pitchDeg);
        double horizontal = Math.cos(pitch);
        return new Vec3(-horizontal * Math.sin(yaw), Math.sin(pitch), -horizontal * Math.cos(yaw));
    }

    public static double yawOf(Vec3 dir) {
        return Math.toDegrees(Math.atan2(-dir.x, -dir.z));
    }

    public static double pitchOf(Vec3 dir) {
        return Math.toDegrees(Math.asin(Mth.clamp(dir.y / dir.length(), -1.0, 1.0)));
    }

    /** Yaw that turns a north-facing model to {@code facing}; matches blockstate {@code y} rotations. */
    public static double facingYaw(Direction facing) {
        return 180.0 - facing.toYRot();
    }

    public static Vec3 rotateY(Vec3 v, double deg) {
        double r = Math.toRadians(deg);
        double c = Math.cos(r);
        double s = Math.sin(r);
        return new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
    }

    public static Vec3 rotateX(Vec3 v, double deg) {
        double r = Math.toRadians(deg);
        double c = Math.cos(r);
        double s = Math.sin(r);
        return new Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
    }

    public static Vec3 reflect(Vec3 dir, Vec3 normal) {
        return dir.subtract(normal.scale(2.0 * dir.dot(normal)));
    }

    /**
     * Alignment of two beams: 1 head-on, 0.5 perpendicular, 0 parallel. Rounded to 1 / {@link #ALIGNMENT_STEPS}:
     * directions carry float noise, and a right angle must be exactly 0.5 whichever way the two beams point.
     */
    public static double alignment(Vec3 a, Vec3 b) {
        return Math.round((1.0 - a.dot(b)) * 0.5 * ALIGNMENT_STEPS) / ALIGNMENT_STEPS;
    }

    public static long saturatedAdd(long a, long b) {
        long r = a + b;
        return ((a ^ r) & (b ^ r)) < 0 ? Long.MAX_VALUE : r;
    }

    public static int clampToInt(long v) {
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v));
    }

    private BeamMath() {}
}

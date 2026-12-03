package com.koudesuk.photonfluxion.machine;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Client-side look of a {@link Gimbal}: the drawn angles follow the real ones through a critically damped spring per
 * axis, so a turn (screen button, Detector, computer, redstone) glides there and settles without overshooting. Only
 * the picture moves smoothly; the server's angles, and so the beams, change at once.
 * <p>
 * Plain maths, updated once per frame by the renderer. Yaw takes the short way round. It snaps instead of gliding on
 * the first frame and when the block's facing changes (a wrench turn), and never glides for a block entity outside a
 * world (the Photon Analyzer's copies).
 */
public final class GimbalSpring {
    /** Stiffness (1/s): about 95 % of a turn is done after 4.7 / OMEGA = 0.47 s. */
    private static final double OMEGA = 10.0;
    /** A frame longer than this (lag, the block was off screen) is taken as this long. */
    private static final double MAX_FRAME_SECONDS = 0.1;

    private boolean started;
    private Direction frame = Direction.UP;
    private long lastNanos;
    private double yaw;
    private double pitch;
    private double yawSpeed;
    private double pitchSpeed;

    /** Moves towards the gimbal's angles; {@code nanos} is the frame time ({@code Util.getNanos()}). */
    public void follow(Gimbal gimbal, Direction facing, boolean glide, long nanos) {
        if (!glide || !started || facing != frame) {
            started = true;
            frame = facing;
            lastNanos = nanos;
            yaw = gimbal.yaw();
            pitch = gimbal.pitch();
            yawSpeed = 0.0;
            pitchSpeed = 0.0;
            return;
        }
        double seconds = Math.min(MAX_FRAME_SECONDS, Math.max(0.0, (nanos - lastNanos) / 1.0E9));
        lastNanos = nanos;
        double decay = Math.exp(-OMEGA * seconds);
        // exact step of x'' = -OMEGA^2 x - 2 OMEGA x', x being the distance left to the target
        double yawLeft = Mth.wrapDegrees(yaw - gimbal.yaw());
        double yawPush = (yawSpeed + OMEGA * yawLeft) * seconds;
        yaw = gimbal.yaw() + (yawLeft + yawPush) * decay;
        yawSpeed = (yawSpeed - OMEGA * yawPush) * decay;
        double pitchLeft = pitch - gimbal.pitch();
        double pitchPush = (pitchSpeed + OMEGA * pitchLeft) * seconds;
        pitch = gimbal.pitch() + (pitchLeft + pitchPush) * decay;
        pitchSpeed = (pitchSpeed - OMEGA * pitchPush) * decay;
    }

    public float yaw() {
        return (float) yaw;
    }

    public float pitch() {
        return (float) pitch;
    }
}

package com.koudesuk.photonfluxion.machine;

import net.minecraft.util.Mth;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Yaw/pitch pair of a steerable part (condenser nozzle, mirror). Clamping lives here, so every way of
 * changing the angles (GUI buttons, Detector aiming, computers, loading a save) obeys the same limits.
 * A {@code yawLimit} of 0 means free 360° rotation.
 */
public final class Gimbal {
    /** GUI step buttons: ids {@code 0..5} step yaw, {@code 6..11} step pitch, then reset. */
    public static final float[] STEPS = {-15.0F, -1.0F, -0.1F, 0.1F, 1.0F, 15.0F};
    public static final int BUTTON_RESET = 2 * STEPS.length;
    /** First button id free for machine specific buttons. */
    public static final int FIRST_EXTRA_BUTTON = BUTTON_RESET + 1;
    private static final double EPSILON = 1.0E-4;

    /**
     * Angle limits of one kind of gimbal. Plain data, so the GUI can grey out buttons with the very limits the
     * server enforces.
     */
    public record Limits(float yawLimit, float minPitch, float maxPitch, float defaultPitch) {
        /**
         * True only when the whole step fits inside the limits, computed exactly like {@link Gimbal#press}. A step
         * that would overshoot (e.g. +1 at 29.9° of a ±30° nozzle) is unavailable; the finer steps remain.
         */
        public boolean canStep(boolean yawAxis, double current, double step) {
            if (yawAxis && yawLimit <= 0.0F) {
                return true;
            }
            double target = tenth(current + step);
            double min = yawAxis ? -yawLimit : minPitch;
            double max = yawAxis ? yawLimit : maxPitch;
            return target >= min - EPSILON && target <= max + EPSILON;
        }

        public boolean isDefault(double yaw, double pitch) {
            return Math.abs(yaw) < EPSILON && Math.abs(pitch - defaultPitch) < EPSILON;
        }
    }

    private final float yawLimit;
    private final float minPitch;
    private final float maxPitch;
    private final float defaultPitch;
    private float yaw;
    private float pitch;

    public Gimbal(Limits limits) {
        this.yawLimit = limits.yawLimit();
        this.minPitch = limits.minPitch();
        this.maxPitch = limits.maxPitch();
        this.defaultPitch = limits.defaultPitch();
        this.pitch = defaultPitch;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public float yawLimit() {
        return yawLimit;
    }

    /** Whether {@link #set} would take these angles without clamping them. */
    public boolean accepts(Angles angles) {
        double y = Mth.wrapDegrees(angles.yaw());
        return (yawLimit <= 0.0F || Math.abs(y) <= yawLimit + EPSILON)
                && angles.pitch() >= minPitch - EPSILON && angles.pitch() <= maxPitch + EPSILON;
    }

    /** Returns true when the angles changed. */
    public boolean set(double newYaw, double newPitch) {
        float y = Mth.wrapDegrees((float) newYaw);
        if (yawLimit > 0.0F) {
            y = Mth.clamp(y, -yawLimit, yawLimit);
        }
        float p = Mth.clamp((float) newPitch, minPitch, maxPitch);
        boolean changed = y != yaw || p != pitch;
        yaw = y;
        pitch = p;
        return changed;
    }

    public boolean set(Angles angles) {
        return set(angles.yaw(), angles.pitch());
    }

    /** Applies a GUI button; returns true when the angles changed. */
    public boolean press(int button) {
        if (button == BUTTON_RESET) {
            return set(0.0, defaultPitch);
        }
        if (button < 0 || button >= BUTTON_RESET) {
            return false;
        }
        float step = STEPS[button % STEPS.length];
        // snap to 0.1° so repeated fine steps never accumulate float noise
        return button < STEPS.length
                ? set(tenth(yaw + step), pitch)
                : set(yaw, tenth(pitch + step));
    }

    /** Rounds to 0.1°, as every step button does. */
    public static double tenth(double degrees) {
        return Math.round(degrees * 10.0) / 10.0;
    }

    public void save(ValueOutput output) {
        output.putFloat("yaw", yaw);
        output.putFloat("pitch", pitch);
    }

    public void load(ValueInput input) {
        set(input.getFloatOr("yaw", 0.0F), input.getFloatOr("pitch", defaultPitch));
    }
}

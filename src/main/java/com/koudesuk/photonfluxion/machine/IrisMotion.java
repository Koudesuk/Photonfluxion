package com.koudesuk.photonfluxion.machine;

/**
 * Client-side look of an iris: how far it is open, on its way to being all open or shut. Like {@link GimbalSpring} it only
 * moves the picture, is updated once per frame by the renderer, and snaps on the first frame and outside a world. Turned
 * back half way, the iris goes back from where it is.
 */
public final class IrisMotion {
    /** From shut to open, and back. */
    private static final double SECONDS = 0.5;
    /** A frame longer than this (lag, the block was off screen) is taken as this long. */
    private static final double MAX_FRAME_SECONDS = 0.1;

    private boolean started;
    private long lastNanos;
    /** The part of the way it has gone, 0 to 1. */
    private double way;

    /** Moves towards open or shut; {@code nanos} is the frame time ({@code Util.getNanos()}). */
    public void follow(boolean open, boolean glide, long nanos) {
        double seconds = Math.clamp((nanos - lastNanos) / 1.0E9, 0.0, MAX_FRAME_SECONDS);
        lastNanos = nanos;
        double step = glide && started ? seconds / SECONDS : 1.0;
        started = true;
        way = Math.clamp(way + (open ? step : -step), 0.0, 1.0);
    }

    /** 0 is shut, 1 is open; it sets off and arrives slowly. */
    public float openness() {
        return (float) (way * way * (3.0 - 2.0 * way));
    }
}

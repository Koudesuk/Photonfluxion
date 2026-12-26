package com.koudesuk.photonfluxion.machine;

import net.minecraft.world.phys.Vec3;

/**
 * Machines with a steerable axis: the Condenser nozzle and the Entangled Mirror (the beam leaves along it), the Mirror (its
 * reflective normal) and the Optical Shutter (beams pass along it). Everything that turns them (GUI, Detector, computers)
 * goes through these methods.
 */
public interface Aimable {
    Gimbal gimbal();

    /** Local angles that point the steerable axis along the world direction {@code dir} (not clamped). */
    Angles anglesFor(Vec3 dir);

    /** Sets the local angles (clamped by the gimbal) and syncs the change. */
    void setAngles(Angles angles);

    /** The point in its block that it turns about: beams leave from there, bounce there or pass through it. */
    Vec3 aimPoint();
}

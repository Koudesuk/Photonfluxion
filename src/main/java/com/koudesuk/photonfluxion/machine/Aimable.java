package com.koudesuk.photonfluxion.machine;

import net.minecraft.world.phys.Vec3;

/**
 * Machines with a steerable axis: the Condenser nozzle (the beam leaves along it) and the Mirror (its
 * reflective normal). Everything that turns them (GUI, Detector, computers) goes through these methods.
 */
public interface Aimable {
    Gimbal gimbal();

    /** Local angles that point the steerable axis along the world direction {@code dir} (not clamped). */
    Angles anglesFor(Vec3 dir);

    /** Sets the local angles (clamped by the gimbal) and syncs the change. */
    void setAngles(Angles angles);

    /** Photon Detector quick aim: the outgoing beam leaves along the player's line of sight. */
    void aimAlong(Vec3 look);
}

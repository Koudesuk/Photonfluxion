package com.koudesuk.photonfluxion.blockentity;

import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.GimbalSpring;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** A machine with a {@link MirrorHead}: the Mirror and the Entangled Mirror, which look and turn alike. */
public interface MirrorMachine extends Aimable {
    MirrorHead head();

    default float yaw() {
        return head().gimbal().yaw();
    }

    default float pitch() {
        return head().gimbal().pitch();
    }

    default float yawStep() {
        return head().yawStep();
    }

    default float pitchStep() {
        return head().pitchStep();
    }

    /** Client: the drawn angles, gliding after the real ones. */
    default GimbalSpring spring() {
        return head().spring();
    }

    /** Where the top of the mirror points; the base sits on the opposite face. */
    default Direction facing() {
        return head().facing();
    }

    default Vec3 normal() {
        return head().normal();
    }

    /** The point the mirror turns about, on its plane. */
    default Vec3 planePoint() {
        return head().planePoint();
    }

    /** Sets both redstone steps (clamped to {@link MirrorBlockEntity#MAX_STEP}); the mirror turns at once if it gets a signal. */
    default void setRedstoneSteps(double yawStep, double pitchStep) {
        head().setRedstoneSteps(yawStep, pitchStep);
    }

    /** Redstone dust connects to a side whose axis has a step (dust does not connect to the base or the top). */
    default boolean connectsRedstone(Direction side) {
        return head().connectsRedstone(side);
    }

    /** New mirrors face the player who placed them (keeping the default tilt). */
    default void faceTowards(Direction towards) {
        head().faceTowards(towards);
    }

    @Override
    default Gimbal gimbal() {
        return head().gimbal();
    }

    @Override
    default Vec3 aimPoint() {
        return planePoint();
    }

    /** {@code dir} is the wanted normal. */
    @Override
    default Angles anglesFor(Vec3 dir) {
        return head().anglesFor(dir);
    }

    @Override
    default void setAngles(Angles angles) {
        head().setAngles(angles);
    }
}

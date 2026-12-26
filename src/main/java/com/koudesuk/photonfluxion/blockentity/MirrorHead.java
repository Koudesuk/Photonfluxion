package com.koudesuk.photonfluxion.blockentity;

import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.block.AbstractMirrorBlock;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.koudesuk.photonfluxion.machine.Mount;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The part of a mirror that turns, the same on a Mirror and an Entangled Mirror. Its angles are local to the base: the
 * normal is {@code mount(direction(yaw, pitch))}, where the mount is the face the base sits on (floor = identity).
 * The Blockbench model has the default 45° pitch baked in, so the renderer adds {@code pitch - 45}.
 * <p>
 * Redstone: per axis, {@code angle = manual angle + signal x step}. The signal is the stronger of the axis's two sides
 * in the model's frame (model east/west turn the yaw, model north/south the pitch; on a wall that is up/down), and a
 * step of 0 (the default) ignores redstone. The gimbal holds the resulting angle, which is what every edit (screen,
 * Detector, computer, Analyzer) sets; the manual angle is then worked back from it. Changing a step keeps the manual
 * angle, so the mirror turns at once. Redstone dust only connects to the sides of an axis with a step.
 */
public final class MirrorHead {
    /** Pitch pivot [8,10,8] of the model, relative to the block center: the mirror plane passes through it. */
    private static final Vec3 PIVOT = new Vec3(0.0, 2.0 / 16.0, 0.0);

    private final MachineBlockEntity machine;
    /** Saves the new angles and tells the clients. */
    private final Runnable turned;
    private final Gimbal gimbal = new Gimbal(MirrorBlockEntity.LIMITS);
    private final Drive yawDrive = new Drive(gimbal.yaw());
    private final Drive pitchDrive = new Drive(gimbal.pitch());
    /** Which axes the neighbours were last told have a step (bit 0 yaw, bit 1 pitch), for the dust connections. */
    private int announcedSteps;
    /** Client: the drawn angles, gliding after the real ones. */
    private final GimbalSpring spring = new GimbalSpring();

    MirrorHead(MachineBlockEntity machine, Runnable turned) {
        this.machine = machine;
        this.turned = turned;
    }

    Gimbal gimbal() {
        return gimbal;
    }

    GimbalSpring spring() {
        return spring;
    }

    float yawStep() {
        return yawDrive.step;
    }

    float pitchStep() {
        return pitchDrive.step;
    }

    int yawSignal() {
        return yawDrive.signal;
    }

    int pitchSignal() {
        return pitchDrive.signal;
    }

    /** Where the top of the mirror points; the base sits on the opposite face. */
    Direction facing() {
        return machine.getBlockState().getValueOrElse(AbstractMirrorBlock.FACING, Direction.UP);
    }

    Vec3 normal() {
        return Mount.COLUMN.toWorld(facing(), BeamMath.direction(gimbal.yaw(), gimbal.pitch()));
    }

    Vec3 planePoint() {
        return Vec3.atCenterOf(machine.getBlockPos()).add(Mount.COLUMN.toWorld(facing(), PIVOT));
    }

    // ---- turning -----------------------------------------------------------------------------------------------------------

    /** The angles whose normal is {@code dir}. */
    Angles anglesFor(Vec3 dir) {
        Vec3 model = Mount.COLUMN.toModel(facing(), dir);
        double yaw = model.x * model.x + model.z * model.z > 1.0E-6 ? BeamMath.yawOf(model) : gimbal.yaw();
        return new Angles(yaw, BeamMath.pitchOf(model));
    }

    /** Every edit sets the actual angles; the manual ones follow from the signals and steps of now. */
    void setAngles(Angles angles) {
        boolean changed = gimbal.set(angles);
        followGimbal();
        if (changed) {
            turned.run();
        }
    }

    /** New mirrors face the player who placed them (keeping the default tilt). */
    void faceTowards(Direction towards) {
        Vec3 model = Mount.COLUMN.toModel(facing(), Vec3.atLowerCornerOf(towards.getUnitVec3i()));
        double yaw = model.x * model.x + model.z * model.z > 1.0E-6 ? BeamMath.yawOf(model) : 0.0;
        setAngles(new Angles(yaw, MirrorBlockEntity.DEFAULT_PITCH));
    }

    private void followGimbal() {
        yawDrive.follow(gimbal.yaw());
        pitchDrive.follow(gimbal.pitch());
        machine.setChanged();
    }

    /** The buttons of the mirror's screen: the gimbal's, then those of the redstone steps. */
    void press(int id) {
        int stepButton = id - MirrorBlockEntity.BUTTON_YAW_STEP;
        if (stepButton >= 0 && stepButton < 2 * Gimbal.STEPS.length) {
            double step = Gimbal.STEPS[stepButton % Gimbal.STEPS.length];
            boolean yawAxis = stepButton < Gimbal.STEPS.length;
            setRedstoneSteps(yawAxis ? Gimbal.tenth(yawDrive.step + step) : yawDrive.step,
                    yawAxis ? pitchDrive.step : Gimbal.tenth(pitchDrive.step + step));
            return;
        }
        // Reset restores everything the screen can change: angles and steps
        boolean reset = id == Gimbal.BUTTON_RESET;
        if (reset) {
            yawDrive.step = 0.0F;
            pitchDrive.step = 0.0F;
        }
        if (gimbal.press(id) | reset) {
            followGimbal();
            turned.run();
        }
    }

    // ---- redstone ---------------------------------------------------------------------------------------------------------

    /** Sets both steps (clamped to {@link MirrorBlockEntity#MAX_STEP}); the mirror turns at once if it gets a signal. */
    void setRedstoneSteps(double yawStep, double pitchStep) {
        yawDrive.step = clampStep(yawStep);
        pitchDrive.step = clampStep(pitchStep);
        gimbal.set(yawDrive.angle(), pitchDrive.angle());
        turned.run();
    }

    private static float clampStep(double step) {
        return (float) Mth.clamp(step, -MirrorBlockEntity.MAX_STEP, MirrorBlockEntity.MAX_STEP);
    }

    /** Redstone dust connects to a side whose axis has a step (dust does not connect to the base or the top). */
    boolean connectsRedstone(Direction side) {
        return switch (Mount.COLUMN.toModel(facing(), side).getAxis()) {
            case X -> yawDrive.step != 0.0F;
            case Z -> pitchDrive.step != 0.0F;
            case Y -> false;
        };
    }

    /** Follows the signals on the sides; tells the dust next to it when an axis gains or loses its step. */
    void serverTick(ServerLevel level) {
        if (machine.isRedstoneStale(level)) {
            readRedstone(level);
        }
        int steps = (yawDrive.step != 0.0F ? 1 : 0) | (pitchDrive.step != 0.0F ? 2 : 0);
        if (steps != announcedSteps) {
            announcedSteps = steps;
            machine.getBlockState().updateNeighbourShapes(level, machine.getBlockPos(), Block.UPDATE_ALL);
        }
    }

    private void readRedstone(ServerLevel level) {
        int yawSignal = Math.max(signal(level, Direction.EAST), signal(level, Direction.WEST));
        int pitchSignal = Math.max(signal(level, Direction.NORTH), signal(level, Direction.SOUTH));
        if (yawSignal != yawDrive.signal || pitchSignal != pitchDrive.signal) {
            yawDrive.signal = yawSignal;
            pitchDrive.signal = pitchSignal;
            machine.setChanged();
            drive();
        }
    }

    /** The signal coming in on a side of the model. */
    private int signal(ServerLevel level, Direction modelSide) {
        Direction side = Mount.COLUMN.toWorld(facing(), modelSide);
        return level.getSignal(machine.getBlockPos().relative(side), side);
    }

    /** Turns to {@code manual + signal x step} on both axes. */
    private void drive() {
        if (gimbal.set(yawDrive.angle(), pitchDrive.angle())) {
            turned.run();
        }
    }

    // ---- saving -----------------------------------------------------------------------------------------------------------

    void load(ValueInput input) {
        gimbal.load(input);
        yawDrive.load(input, "yaw", gimbal.yaw());
        pitchDrive.load(input, "pitch", gimbal.pitch());
    }

    void save(ValueOutput output) {
        gimbal.save(output);
        yawDrive.save(output, "yaw");
        pitchDrive.save(output, "pitch");
    }

    /**
     * One axis under redstone: its angle is {@code manual + signal x step} (the gimbal then clamps or wraps it). The
     * manual angle is kept unclamped, so a pitch pushed against its limit comes back to the same place.
     */
    private static final class Drive {
        private double manual;
        private float step;
        private int signal;

        /** Starts at the gimbal's angle, so a mirror placed without a player (setblock, structures) obeys it too. */
        Drive(double manual) {
            this.manual = manual;
        }

        double angle() {
            return manual + signal * (double) step;
        }

        /** The axis was set to {@code angle}: work the manual angle back from it. */
        void follow(double angle) {
            manual = angle - signal * (double) step;
        }

        /** Saves without redstone data (all mirrors before it existed) load as manual = actual, step 0. */
        void load(ValueInput input, String axis, float actual) {
            step = clampStep(input.getFloatOr(axis + "_step", 0.0F));
            signal = Mth.clamp(input.getIntOr(axis + "_signal", 0), 0, 15);
            manual = input.getDoubleOr("manual_" + axis, actual);
        }

        void save(ValueOutput output, String axis) {
            output.putFloat(axis + "_step", step);
            output.putInt(axis + "_signal", signal);
            output.putDouble("manual_" + axis, manual);
        }
    }
}

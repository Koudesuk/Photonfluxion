package com.koudesuk.photonfluxion.blockentity;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.block.MirrorBlock;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.Mount;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Free yaw/pitch mirror. Its angles are local to its base: the reflective normal is
 * {@code mount(direction(yaw, pitch))}, where the mount is the face the base sits on (floor = identity).
 * The Blockbench model has the default 45° pitch baked in, so the renderer adds {@code pitch - 45}.
 * <p>
 * Redstone: per axis, {@code angle = manual angle + signal x step}. The signal is the stronger of the axis's two sides
 * in the model's frame (model east/west turn the yaw, model north/south the pitch; on a wall that is up/down), and a
 * step of 0 (the default) ignores redstone. The gimbal holds the resulting angle, which is what every edit (screen,
 * Detector, computer, Analyzer) sets; the manual angle is then worked back from it. Changing a step keeps the manual
 * angle, so the mirror turns at once. Redstone dust only connects to the sides of an axis with a step.
 */
public class MirrorBlockEntity extends MachineBlockEntity implements Aimable {
    public static final int STATUS = 0, YAW_X10 = 1, PITCH_X10 = 2, REFLECTIONS = 3,
            YAW_STEP_X10 = 4, PITCH_STEP_X10 = 5, YAW_SIGNAL = 6, PITCH_SIGNAL = 7;
    /** Degrees per redstone level, either way: 15 levels of 24° make a full turn. */
    public static final float MAX_STEP = 24.0F;
    /** Screen buttons after the gimbal's: the {@link Gimbal#STEPS} for the yaw step, then for the pitch step. */
    public static final int BUTTON_YAW_STEP = Gimbal.FIRST_EXTRA_BUTTON;
    public static final int BUTTON_PITCH_STEP = BUTTON_YAW_STEP + Gimbal.STEPS.length;
    public static final float DEFAULT_PITCH = 45.0F;
    /** Free yaw, pitch ±90° relative to the base. */
    public static final Gimbal.Limits LIMITS = new Gimbal.Limits(0.0F, -90.0F, 90.0F, DEFAULT_PITCH);
    /** Pitch pivot [8,10,8] of the model, relative to the block center: the reflective plane passes through it. */
    private static final Vec3 PIVOT = new Vec3(0.0, 2.0 / 16.0, 0.0);
    private static final int ACTIVE_TICKS = 10;

    private final Gimbal gimbal = new Gimbal(LIMITS);
    private final Drive yawDrive = new Drive(gimbal.yaw());
    private final Drive pitchDrive = new Drive(gimbal.pitch());
    /** Which axes the neighbours were last told have a step (bit 0 yaw, bit 1 pitch), for the dust connections. */
    private int announcedSteps;
    private final GimbalSpring spring = new GimbalSpring();
    private long lastReflect = Long.MIN_VALUE / 2;
    private int reflections;
    private int reflectionsThisWindow;
    private @Nullable Vec3 lastIncoming;

    public MirrorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MIRROR.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.MIRROR;
    }

    public float yaw() {
        return gimbal.yaw();
    }

    public float pitch() {
        return gimbal.pitch();
    }

    public float yawStep() {
        return yawDrive.step;
    }

    public float pitchStep() {
        return pitchDrive.step;
    }

    /** Client: the drawn angles, gliding after the real ones. */
    public GimbalSpring spring() {
        return spring;
    }

    /** Whether a step button can make its whole step: the result stays within {@link #MAX_STEP}. */
    public static boolean canStepRedstone(double current, double step) {
        return Math.abs(Gimbal.tenth(current + step)) <= MAX_STEP + 1.0E-4;
    }

    /** Sets both steps (clamped to {@link #MAX_STEP}); the mirror turns at once if it gets a signal. */
    public void setRedstoneSteps(double yawStep, double pitchStep) {
        yawDrive.step = clampStep(yawStep);
        pitchDrive.step = clampStep(pitchStep);
        gimbal.set(yawDrive.angle(), pitchDrive.angle());
        syncToClient();
    }

    private static float clampStep(double step) {
        return (float) Mth.clamp(step, -MAX_STEP, MAX_STEP);
    }

    /** Redstone dust connects to a side whose axis has a step (dust does not connect to the base or the top). */
    public boolean connectsRedstone(Direction side) {
        return switch (Mount.COLUMN.toModel(facing(), side).getAxis()) {
            case X -> yawDrive.step != 0.0F;
            case Z -> pitchDrive.step != 0.0F;
            case Y -> false;
        };
    }

    /** Where the top of the mirror points; the base sits on the opposite face. */
    public Direction facing() {
        return getBlockState().getValueOrElse(MirrorBlock.FACING, Direction.UP);
    }

    public Vec3 normal() {
        return Mount.COLUMN.toWorld(facing(), BeamMath.direction(gimbal.yaw(), gimbal.pitch()));
    }

    public Vec3 planePoint() {
        return Vec3.atCenterOf(worldPosition).add(Mount.COLUMN.toWorld(facing(), PIVOT));
    }

    /** Called by emitters whose path bounces here. */
    public void onReflect(long time, Vec3 incoming) {
        lastReflect = time;
        lastIncoming = incoming;
        reflectionsThisWindow++;
    }

    /** New mirrors face the player who placed them (keeping the default tilt). */
    public void faceTowards(Direction towards) {
        Vec3 model = Mount.COLUMN.toModel(facing(), Vec3.atLowerCornerOf(towards.getUnitVec3i()));
        double yaw = model.x * model.x + model.z * model.z > 1.0E-6 ? BeamMath.yawOf(model) : 0.0;
        setAngles(new Angles(yaw, DEFAULT_PITCH));
    }

    private boolean recentlyReflecting(long time) {
        return time - lastReflect <= ACTIVE_TICKS;
    }

    @Override
    public void serverTick(ServerLevel level) {
        long time = level.getGameTime();
        boolean active = recentlyReflecting(time);
        status = active ? MachineStatus.REFLECTING : MachineStatus.IDLE;
        if (time % ACTIVE_TICKS == 0) {
            // average number of beams bouncing here per tick over the last window
            reflections = (reflectionsThisWindow + ACTIVE_TICKS - 1) / ACTIVE_TICKS;
            reflectionsThisWindow = 0;
            updateActive(active);
        }
        readRedstone(level);
    }

    /** Follows the signals on the sides; tells the dust next to it when an axis gains or loses its step. */
    private void readRedstone(ServerLevel level) {
        int yawSignal = Math.max(signal(level, Direction.EAST), signal(level, Direction.WEST));
        int pitchSignal = Math.max(signal(level, Direction.NORTH), signal(level, Direction.SOUTH));
        if (yawSignal != yawDrive.signal || pitchSignal != pitchDrive.signal) {
            yawDrive.signal = yawSignal;
            pitchDrive.signal = pitchSignal;
            setChanged();
            drive();
        }
        int steps = (yawDrive.step != 0.0F ? 1 : 0) | (pitchDrive.step != 0.0F ? 2 : 0);
        if (steps != announcedSteps) {
            announcedSteps = steps;
            getBlockState().updateNeighbourShapes(level, worldPosition, Block.UPDATE_ALL);
        }
    }

    /** The signal coming in on a side of the model. */
    private int signal(ServerLevel level, Direction modelSide) {
        Direction side = Mount.COLUMN.toWorld(facing(), modelSide);
        return level.getSignal(worldPosition.relative(side), side);
    }

    /** Turns to {@code manual + signal x step} on both axes. */
    private void drive() {
        if (gimbal.set(yawDrive.angle(), pitchDrive.angle())) {
            syncToClient();
        }
    }

    @Override
    public Gimbal gimbal() {
        return gimbal;
    }

    /** {@code dir} is the wanted reflective normal. */
    @Override
    public Angles anglesFor(Vec3 dir) {
        Vec3 model = Mount.COLUMN.toModel(facing(), dir);
        double yaw = model.x * model.x + model.z * model.z > 1.0E-6 ? BeamMath.yawOf(model) : gimbal.yaw();
        return new Angles(yaw, BeamMath.pitchOf(model));
    }

    /** Every edit sets the actual angles; the manual ones follow from the signals and steps of now. */
    @Override
    public void setAngles(Angles angles) {
        boolean changed = gimbal.set(angles);
        followGimbal();
        if (changed) {
            syncToClient();
        }
    }

    private void followGimbal() {
        yawDrive.follow(gimbal.yaw());
        pitchDrive.follow(gimbal.pitch());
        setChanged();
    }

    /**
     * With a beam arriving, turn so the reflection leaves along {@code look}: the normal bisects the reversed
     * incoming ray and the look ray. Without a beam, face the player.
     */
    @Override
    public void aimAlong(Vec3 look) {
        Vec3 normal = look.scale(-1.0);
        if (lastIncoming != null && level != null && recentlyReflecting(level.getGameTime())) {
            Vec3 bisector = look.subtract(lastIncoming);
            if (bisector.lengthSqr() > 1.0E-6) {
                normal = bisector;
            }
        }
        setAngles(anglesFor(normal.normalize()));
    }

    @Override
    public boolean handleMenuButton(int id) {
        int stepButton = id - BUTTON_YAW_STEP;
        if (stepButton >= 0 && stepButton < 2 * Gimbal.STEPS.length) {
            double step = Gimbal.STEPS[stepButton % Gimbal.STEPS.length];
            boolean yawAxis = stepButton < Gimbal.STEPS.length;
            setRedstoneSteps(yawAxis ? Gimbal.tenth(yawDrive.step + step) : yawDrive.step,
                    yawAxis ? pitchDrive.step : Gimbal.tenth(pitchDrive.step + step));
            return true;
        }
        // Reset restores everything the screen can change: angles and steps
        boolean reset = id == Gimbal.BUTTON_RESET;
        if (reset) {
            yawDrive.step = 0.0F;
            pitchDrive.step = 0.0F;
        }
        if (gimbal.press(id) | reset) {
            followGimbal();
            syncToClient();
        }
        return true;
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case YAW_X10 -> Math.round(gimbal.yaw() * 10.0F);
            case PITCH_X10 -> Math.round(gimbal.pitch() * 10.0F);
            case REFLECTIONS -> reflections;
            case YAW_STEP_X10 -> Math.round(yawDrive.step * 10.0F);
            case PITCH_STEP_X10 -> Math.round(pitchDrive.step * 10.0F);
            case YAW_SIGNAL -> yawDrive.signal;
            case PITCH_SIGNAL -> pitchDrive.signal;
            default -> 0;
        };
    }

    /** Beams bouncing off the mirror (averaged per 10 ticks), up to 15. */
    @Override
    public int comparatorSignal() {
        return Math.min(15, reflections);
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                line("angles", tenths(menuValue(YAW_X10)), tenths(menuValue(PITCH_X10))),
                redstoneLine(),
                line("reflections", reflections));
    }

    @Override
    public List<Component> storedContents() {
        return List.of(line("angles", tenths(menuValue(YAW_X10)), tenths(menuValue(PITCH_X10))), redstoneLine());
    }

    private Component redstoneLine() {
        return line("mirror_redstone", tenths(menuValue(YAW_STEP_X10)), tenths(menuValue(PITCH_STEP_X10)),
                yawDrive.signal, pitchDrive.signal);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gimbal.load(input);
        yawDrive.load(input, "yaw", gimbal.yaw());
        pitchDrive.load(input, "pitch", gimbal.pitch());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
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

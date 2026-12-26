package com.koudesuk.photonfluxion.blockentity;

import java.util.List;

import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Free yaw/pitch mirror ({@link MirrorHead}) that reflects beams; it counts those that bounce off it. */
public class MirrorBlockEntity extends MachineBlockEntity implements MirrorMachine {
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
    private static final int ACTIVE_TICKS = 10;

    private final MirrorHead head = new MirrorHead(this, this::syncToClient);
    private long lastReflect = Long.MIN_VALUE / 2;
    private int reflections;
    private int reflectionsThisWindow;

    public MirrorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MIRROR.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.MIRROR;
    }

    @Override
    public MirrorHead head() {
        return head;
    }

    /** Whether a step button can make its whole step: the result stays within {@link #MAX_STEP}. */
    public static boolean canStepRedstone(double current, double step) {
        return Math.abs(Gimbal.tenth(current + step)) <= MAX_STEP + 1.0E-4;
    }

    /** Called by emitters whose path bounces here. */
    public void onReflect(long time) {
        lastReflect = time;
        reflectionsThisWindow++;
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
        head.serverTick(level);
    }

    @Override
    public boolean handleMenuButton(int id) {
        head.press(id);
        return true;
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case YAW_X10 -> Math.round(yaw() * 10.0F);
            case PITCH_X10 -> Math.round(pitch() * 10.0F);
            case REFLECTIONS -> reflections;
            case YAW_STEP_X10 -> Math.round(yawStep() * 10.0F);
            case PITCH_STEP_X10 -> Math.round(pitchStep() * 10.0F);
            case YAW_SIGNAL -> head.yawSignal();
            case PITCH_SIGNAL -> head.pitchSignal();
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
                head.yawSignal(), head.pitchSignal());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        head.load(input);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        head.save(output);
    }
}

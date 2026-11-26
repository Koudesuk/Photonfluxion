package com.koudesuk.photonfluxion.blockentity;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.block.MirrorBlock;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.Mount;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Free yaw/pitch mirror. Its angles are local to its base: the reflective normal is
 * {@code mount(direction(yaw, pitch))}, where the mount is the face the base sits on (floor = identity).
 * The Blockbench model has the default 45° pitch baked in, so the renderer adds {@code pitch - 45}.
 */
public class MirrorBlockEntity extends MachineBlockEntity implements Aimable {
    public static final int STATUS = 0, YAW_X10 = 1, PITCH_X10 = 2, REFLECTIONS = 3;
    public static final float DEFAULT_PITCH = 45.0F;
    /** Free yaw, pitch ±90° relative to the base. */
    public static final Gimbal.Limits LIMITS = new Gimbal.Limits(0.0F, -90.0F, 90.0F, DEFAULT_PITCH);
    /** Pitch pivot [8,10,8] of the model, relative to the block center: the reflective plane passes through it. */
    private static final Vec3 PIVOT = new Vec3(0.0, 2.0 / 16.0, 0.0);
    private static final int ACTIVE_TICKS = 10;

    private final Gimbal gimbal = new Gimbal(LIMITS);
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
        gimbal.set(yaw, DEFAULT_PITCH);
        syncToClient();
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

    @Override
    public void setAngles(Angles angles) {
        if (gimbal.set(angles)) {
            syncToClient();
        }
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
        if (gimbal.press(id)) {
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
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                line("angles", tenths(menuValue(YAW_X10)), tenths(menuValue(PITCH_X10))),
                line("reflections", reflections));
    }

    @Override
    public List<Component> storedContents() {
        return List.of(line("angles", tenths(menuValue(YAW_X10)), tenths(menuValue(PITCH_X10))));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gimbal.load(input);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        gimbal.save(output);
    }
}

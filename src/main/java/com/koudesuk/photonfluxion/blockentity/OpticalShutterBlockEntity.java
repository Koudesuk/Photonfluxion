package com.koudesuk.photonfluxion.blockentity;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.koudesuk.photonfluxion.machine.IrisMotion;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An iris in a frame that turns freely about the middle of the block. Its angles are world angles: the {@link #axis} is
 * {@code direction(yaw, pitch)}, and which of its two ends points which way makes no difference.
 * <p>
 * The frame has a depth, so one rule covers a beam that comes in too tilted and one that comes in too far to the side:
 * it must be inside the opening at both ends of the frame.
 */
public class OpticalShutterBlockEntity extends MachineBlockEntity implements Aimable {
    public static final int STATUS = 0, YAW_X10 = 1, PITCH_X10 = 2, BEAMS = 3, ALIGNED_BEAMS = 4;
    public static final int BUTTON_ALIGN = Gimbal.FIRST_EXTRA_BUTTON;
    public static final Gimbal.Limits LIMITS = new Gimbal.Limits(0.0F, -90.0F, 90.0F, 0.0F);
    /** The opening of the model's iris, and half of the depth of the rails around it. */
    private static final double RADIUS = 4.0 / 16.0;
    private static final double HALF_DEPTH = 1.5 / 16.0;
    /** From the middle of the model to its sides, in pixels, before it is turned. */
    private static final List<Vec3> HALF_EDGES = List.of(new Vec3(8.0, 0.0, 0.0), new Vec3(0.0, 8.0, 0.0), new Vec3(0.0, 0.0, 2.5));

    private final Gimbal gimbal = new Gimbal(LIMITS);
    private final GimbalSpring spring = new GimbalSpring();
    private final IrisMotion iris = new IrisMotion();
    /** The beams that reach in here, as of the tick {@link #lookedAt}. */
    private List<BeamRay> beams = List.of();
    private long lookedAt = -1L;

    public OpticalShutterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OPTICAL_SHUTTER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.SHUTTER;
    }

    /** Client: the drawn angles, gliding after the real ones. */
    public GimbalSpring spring() {
        return spring;
    }

    /** Client: the drawn iris, opening and closing after the real one. */
    public IrisMotion iris() {
        return iris;
    }

    // ---- the opening ---------------------------------------------------------------------------------------------------

    private Vec3 axis() {
        return BeamMath.direction(gimbal.yaw(), gimbal.pitch());
    }

    private Vec3 middle() {
        return Vec3.atCenterOf(worldPosition);
    }

    /** Whether the open iris lets this beam through. */
    public boolean passes(BeamRay ray) {
        return crossing(ray, HALF_DEPTH) != null && crossing(ray, -HALF_DEPTH) != null;
    }

    /** Where a beam that does not get through ends: on the iris, or on the outside when it misses that. */
    public Vec3 stopPoint(BeamRay ray) {
        Vec3 iris = crossing(ray, 0.0);
        return iris != null ? iris : ray.entry(worldPosition);
    }

    /**
     * Where the beam goes through the opening {@code depth} along the axis, or null when it does not. A beam across the
     * axis never meets that plane: its point is infinitely far off or not a number, and neither is within the radius.
     */
    private @Nullable Vec3 crossing(BeamRay ray, double depth) {
        Vec3 axis = axis();
        Vec3 center = middle().add(axis.scale(depth));
        Vec3 point = ray.at(center.subtract(ray.from()).dot(axis) / ray.dir().dot(axis));
        return point.distanceTo(center) <= RADIUS ? point : null;
    }

    /** The box around the frame as it is turned, as far as it lies in this block. */
    public VoxelShape shape() {
        Vec3 half = Vec3.ZERO;
        for (Vec3 edge : HALF_EDGES) {
            Vec3 turned = BeamMath.rotateY(BeamMath.rotateX(edge, gimbal.pitch()), gimbal.yaw());
            half = half.add(Math.abs(turned.x), Math.abs(turned.y), Math.abs(turned.z));
        }
        double x = Math.min(half.x, 8.0);
        double y = Math.min(half.y, 8.0);
        double z = Math.min(half.z, 8.0);
        return Block.box(8.0 - x, 8.0 - y, 8.0 - z, 8.0 + x, 8.0 + y, 8.0 + z);
    }

    // ---- turning -------------------------------------------------------------------------------------------------------

    @Override
    public Gimbal gimbal() {
        return gimbal;
    }

    /** For whichever end of the axis is closer to {@code dir}, so the frame never turns more than it has to. */
    @Override
    public Angles anglesFor(Vec3 dir) {
        Vec3 end = dir.dot(axis()) < 0.0 ? dir.reverse() : dir;
        double yaw = end.x * end.x + end.z * end.z > 1.0E-6 ? BeamMath.yawOf(end) : gimbal.yaw();
        return new Angles(yaw, BeamMath.pitchOf(end));
    }

    @Override
    public void setAngles(Angles angles) {
        if (gimbal.set(angles)) {
            syncToClient();
        }
    }

    @Override
    public Vec3 aimPoint() {
        return middle();
    }

    public void aimAlong(Vec3 dir) {
        setAngles(anglesFor(dir));
    }

    /** Turns square to the beam that runs closest to the middle. Returns false when there is none. */
    public boolean align() {
        if (level == null) {
            return false;
        }
        Optional<BeamRay> closest = ActiveBeams.through(level, worldPosition).stream()
                .min(Comparator.comparingDouble(beam -> beam.distanceTo(middle())));
        closest.ifPresent(beam -> aimAlong(beam.dir()));
        return closest.isPresent();
    }

    @Override
    public boolean handleMenuButton(int id) {
        if (id == BUTTON_ALIGN) {
            return align();
        }
        if (gimbal.press(id)) {
            syncToClient();
        }
        return true;
    }

    // ---- working -------------------------------------------------------------------------------------------------------

    /** Opens and closes at once; the beams notice when they are next retraced, and check the opening themselves. */
    @Override
    public void serverTick(ServerLevel level) {
        updateActive(hasSignal(level));
    }

    /**
     * Only for whoever looks at the Shutter (menu, Detector, Jade, computers), so only then, and once a tick, are they
     * searched for among all the beams of the level.
     */
    private List<BeamRay> beams() {
        if (level instanceof ServerLevel && level.getGameTime() != lookedAt) {
            lookedAt = level.getGameTime();
            beams = ActiveBeams.through(level, worldPosition);
        }
        return beams;
    }

    @Override
    public MachineStatus status() {
        return getBlockState().getValue(MachineBlock.ACTIVE) ? openStatus() : MachineStatus.SHUTTER_CLOSED;
    }

    /** A beam within the radius only needs the frame turned to it; one further out needs the block moved. */
    private MachineStatus openStatus() {
        for (BeamRay beam : beams()) {
            if (!passes(beam)) {
                return beam.distanceTo(middle()) <= RADIUS ? MachineStatus.BEAM_TILTED : MachineStatus.BEAM_OFF_CENTER;
            }
        }
        return beams().isEmpty() ? MachineStatus.SHUTTER_OPEN : MachineStatus.BEAM_PASSING;
    }

    private int alignedBeams() {
        return (int) beams().stream().filter(this::passes).count();
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status().ordinal();
            case YAW_X10 -> Math.round(gimbal.yaw() * 10.0F);
            case PITCH_X10 -> Math.round(gimbal.pitch() * 10.0F);
            case BEAMS -> beams().size();
            case ALIGNED_BEAMS -> alignedBeams();
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status().component()),
                anglesLine(),
                line("aligned_beams", beams().size(), alignedBeams()));
    }

    @Override
    public List<Component> storedContents() {
        return List.of(anglesLine());
    }

    private Component anglesLine() {
        return line("angles", tenths(menuValue(YAW_X10)), tenths(menuValue(PITCH_X10)));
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

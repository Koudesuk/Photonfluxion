package com.koudesuk.photonfluxion.blockentity;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamNetwork;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.block.PhotonCondenserBlock;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.energy.EnergyBuffer;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.Mount;
import com.koudesuk.photonfluxion.machine.RedstoneMode;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;

/**
 * Merges every beam entering through any side but its output port into one condensed beam leaving the steerable
 * nozzle. The port can face any of the six directions. FE is optional: without it the beam has a short range,
 * while paying FE/t it reaches much further.
 */
public class PhotonCondenserBlockEntity extends BeamEmitterBlockEntity implements BeamReceiver, Aimable {
    public static final int STATUS = 0, INPUT = 1, INPUT_BEAMS = 2, OUTPUT = 3, ENERGY = 4, ENERGY_CAPACITY = 5,
            YAW_X10 = 6, PITCH_X10 = 7, REDSTONE = 8, RANGE = 9, BEAM_END = 10, POWERED = 11, ENERGY_USE = 12;
    public static final int BUTTON_REDSTONE = Gimbal.FIRST_EXTRA_BUTTON;
    private static final int WATCH_INTERVAL = 10;
    public static final float MAX_ANGLE = 30.0F;
    /** Nozzle: ±30° yaw and pitch around the front, pointing straight out by default. */
    public static final Gimbal.Limits LIMITS = new Gimbal.Limits(MAX_ANGLE, -MAX_ANGLE, MAX_ANGLE, 0.0F);

    /** Nozzle pivot [8,8,4.25] and lens front [8,8,1] of the Blockbench model, relative to the block center. */
    private static final Vec3 PIVOT = new Vec3(0.0, 0.0, (4.25 - 8.0) / 16.0);
    private static final double LENS_DISTANCE = (4.25 - 1.0) / 16.0;

    private final EnergyBuffer energy = new EnergyBuffer(
            PhotonConfig.CONDENSER_ENERGY_CAPACITY::getAsInt, PhotonConfig.CONDENSER_MAX_ENERGY_INPUT::getAsInt, () -> 0, this::touch);
    private final Gimbal nozzle = new Gimbal(LIMITS);
    private final GimbalSpring spring = new GimbalSpring();
    private RedstoneMode redstone = RedstoneMode.IGNORED;
    private long pendingFlux;
    private int pendingBeams;
    private long inputFlux;
    private int inputBeams;
    /** Whether there is enough FE for the long range, with or without light. */
    private boolean powered;
    private boolean enabled = true;
    /** {@link BeamNetwork#remote}: without any photons it looks this bright. */
    private long remote;

    public PhotonCondenserBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_CONDENSER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.CONDENSER;
    }

    @Override
    public BeamKind beamKind() {
        return BeamKind.CONDENSED;
    }

    public Direction facing() {
        return getBlockState().getValue(PhotonCondenserBlock.FACING);
    }

    public float yaw() {
        return nozzle.yaw();
    }

    public float pitch() {
        return nozzle.pitch();
    }

    /** Client: the drawn nozzle angles, gliding after the real ones. */
    public GimbalSpring spring() {
        return spring;
    }

    public @Nullable EnergyHandler energyFor(@Nullable Direction side) {
        return side == facing() ? null : energy;
    }

    /** Nozzle rotation center in world space; the beam leaves {@link #LENS_DISTANCE} further along its direction. */
    public Vec3 pivot() {
        return Vec3.atCenterOf(worldPosition).add(Mount.FRONT.toWorld(facing(), PIVOT));
    }

    @Override
    protected Vec3 beamOrigin() {
        return pivot().add(beamDirection().scale(LENS_DISTANCE));
    }

    /** Nozzle yaw/pitch are local to the output port, then turned by the facing (identical to the old math sideways). */
    @Override
    protected Vec3 beamDirection() {
        return Mount.FRONT.toWorld(facing(), BeamMath.direction(nozzle.yaw(), nozzle.pitch()));
    }

    @Override
    protected double beamRange() {
        return powered ? PhotonConfig.CONDENSER_POWERED_RANGE.getAsInt() : PhotonConfig.CONDENSER_UNPOWERED_RANGE.getAsInt();
    }

    @Override
    protected boolean relays() {
        return enabled;
    }

    @Override
    public long glow() {
        return emittedFlux() > 0L ? emittedFlux() : remote;
    }

    /** What is left of the {@code input} of one tick in the condensed beam. */
    public static long passedOn(long input) {
        return (long) Math.floor(Math.min(input, PhotonConfig.CONDENSER_MAX_INPUT.getAsInt()) * PhotonConfig.CONDENSER_EFFICIENCY.get());
    }

    @Override
    public void receiveBeam(BeamKind kind, long flux, Vec3 direction, BlockPos source) {
        pendingFlux = BeamMath.saturatedAdd(pendingFlux, flux);
        pendingBeams++;
    }

    @Override
    public void serverTick(ServerLevel level) {
        inputFlux = Math.min(pendingFlux, PhotonConfig.CONDENSER_MAX_INPUT.getAsInt());
        inputBeams = pendingBeams;
        pendingFlux = 0L;
        pendingBeams = 0;

        enabled = redstone.allows(hasSignal(level));
        long out = enabled ? passedOn(inputFlux) : 0L;
        int cost = PhotonConfig.CONDENSER_ENERGY_PER_TICK.getAsInt();
        boolean nowPowered = out > 0 ? energy.consume(cost) : energy.amount() >= cost;
        if (nowPowered != powered) {
            powered = nowPowered;
            invalidatePath();
        }
        boolean look = level.getGameTime() % WATCH_INTERVAL == 0;
        if (look || !enabled) {
            remote = enabled ? BeamNetwork.of(level).remote(worldPosition) : 0L;
        }
        fire(level, out);

        status = !enabled ? MachineStatus.REDSTONE_DISABLED
                : inputFlux == 0 ? remote > 0L ? MachineStatus.UPSTREAM_ASLEEP : MachineStatus.NO_INPUT
                : powered ? MachineStatus.FIRING_POWERED
                : MachineStatus.FIRING;
        if (look) {
            updateActive(glow() > 0L);
        }
    }

    @Override
    public Gimbal gimbal() {
        return nozzle;
    }

    /** {@code dir} is the wanted beam direction; straight along the port's local up axis keeps the current yaw. */
    @Override
    public Angles anglesFor(Vec3 dir) {
        Vec3 model = Mount.FRONT.toModel(facing(), dir);
        double yaw = model.x * model.x + model.z * model.z > 1.0E-6 ? BeamMath.yawOf(model) : nozzle.yaw();
        return new Angles(yaw, BeamMath.pitchOf(model));
    }

    @Override
    public void setAngles(Angles angles) {
        if (nozzle.set(angles)) {
            invalidatePath();
            syncToClient();
        }
    }

    @Override
    public Vec3 aimPoint() {
        return pivot();
    }

    @Override
    public boolean handleMenuButton(int id) {
        if (id == BUTTON_REDSTONE) {
            redstone = redstone.next();
            setChanged();
            return true;
        }
        // Reset restores everything the screen can change: angles and the redstone mode
        if (id == Gimbal.BUTTON_RESET && redstone != RedstoneMode.IGNORED) {
            redstone = RedstoneMode.IGNORED;
            setChanged();
        }
        if (nozzle.press(id)) {
            invalidatePath();
            syncToClient();
        }
        return true;
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case INPUT -> BeamMath.clampToInt(inputFlux);
            case INPUT_BEAMS -> inputBeams;
            case OUTPUT -> BeamMath.clampToInt(emittedFlux());
            case ENERGY -> energy.amount();
            case ENERGY_CAPACITY -> energy.capacity();
            case YAW_X10 -> Math.round(nozzle.yaw() * 10.0F);
            case PITCH_X10 -> Math.round(nozzle.pitch() * 10.0F);
            case REDSTONE -> redstone.ordinal();
            case RANGE -> (int) beamRange();
            case BEAM_END -> beamEndId();
            case POWERED -> powered ? 1 : 0;
            case ENERGY_USE -> PhotonConfig.CONDENSER_ENERGY_PER_TICK.getAsInt();
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                line("input", inputFlux, inputBeams),
                line("output", emittedFlux()),
                line("energy", energy.amount(), energy.capacity()),
                line(powered ? "range_powered" : "range_unpowered", (int) beamRange()),
                line("angles", tenths(menuValue(YAW_X10)), tenths(menuValue(PITCH_X10))),
                line("redstone", redstone.component()),
                beamDiagnostic());
    }

    @Override
    public List<Component> storedContents() {
        return List.of(
                line("energy", energy.amount(), energy.capacity()),
                line("angles", tenths(menuValue(YAW_X10)), tenths(menuValue(PITCH_X10))),
                line("redstone", redstone.component()));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        energy.load(input, "energy");
        nozzle.load(input);
        redstone = RedstoneMode.byId(input.getIntOr("redstone", 0));
        invalidatePath();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        energy.save(output, "energy");
        nozzle.save(output);
        output.putInt("redstone", redstone.ordinal());
    }
}

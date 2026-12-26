package com.koudesuk.photonfluxion.blockentity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.block.PhotonLiquefierBlock;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.energy.EnergyBuffer;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.PortConfig;
import com.koudesuk.photonfluxion.machine.SideConfig;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Turns photons into Liquid Photon or back, one tank for both. Liquefying takes the beams that hit its input faces and
 * uses FE; pipes, or the machine itself if told to, carry the liquid off through the output faces. Restoring feeds the
 * {@link PhotonReleaserBlockEntity}s attached to its output faces, which hold the photons: this machine only ever stores
 * liquid, so switching the mode moves nothing.
 * <p>
 * Each way keeps the configured share of the photons and rounds down, so no round trip ever gains any.
 */
public class PhotonLiquefierBlockEntity extends MachineBlockEntity implements BeamReceiver {
    public static final int STATUS = 0, RESTORING = 1, INPUT = 2, INPUT_BEAMS = 3, RATE = 4, LIQUID = 5, LIQUID_CAPACITY = 6,
            LIQUID_PHOTONS = 7, RELEASERS = 8, INPUT_PORTS = 9, OUTPUT_PORTS = 10, AUTO_OUTPUT = 11, ENERGY = 12, ENERGY_CAPACITY = 13,
            ENERGY_USE = 14;
    /** Menu buttons, after those of {@link PortConfig}. */
    public static final int BUTTON_LIQUEFY = 15, BUTTON_RESTORE = 16;

    /** Ticks between moves into the tanks next to it. */
    private static final int TRANSFER_INTERVAL = 10;
    /** Restoring goes in whole mB, so a slow Releaser leaves ticks without any: not idle until this many in a row. */
    private static final int IDLE_TICKS = 20;
    /** Clients hear about the level in these steps, a quarter of a pixel each. */
    private static final int FILL_STEPS = 36;
    /** Far below one photon: a share like 0.95 is not exact in binary, and must not cost a whole photon or mB. */
    static final double NOISE = 1.0E-6;

    private final LiquidPhotonTank tank = new LiquidPhotonTank(PhotonConfig.LIQUEFIER_TANK_CAPACITY::getAsInt, this::touch);
    private final PortConfig ports = new PortConfig();
    /** What a pipe sees on each side, by direction ordinal; the last one has no side. */
    private final List<Pipe> pipes = Stream.concat(Stream.of(Direction.values()).map(side -> new Pipe(tank, side)),
            Stream.of(new Pipe(tank, null))).toList();
    private final EnergyBuffer energy = new EnergyBuffer(
            PhotonConfig.LIQUEFIER_ENERGY_CAPACITY::getAsInt, PhotonConfig.LIQUEFIER_MAX_ENERGY_INPUT::getAsInt, () -> 0, this::touch);
    @SuppressWarnings("unchecked")
    private final @Nullable BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction>[] neighbours = new BlockCapabilityCache[6];

    private boolean restoring;
    /** Liquefied photons that do not make a whole mB yet. */
    private double remainder;
    private long pendingFlux;
    private int pendingBeams;
    private long inputFlux;
    private int inputBeams;
    /** Last tick's output: tenths of a mB while liquefying, photons while restoring. */
    private long rate;
    private int idleTicks = IDLE_TICKS;
    /** Releasers attached to an output face, counted while restoring. */
    private int releasers;
    /** The level clients know, in {@link #FILL_STEPS}. */
    private int shownFill;

    public PhotonLiquefierBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_LIQUEFIER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.LIQUEFIER;
    }

    public EnergyHandler energy() {
        return energy;
    }

    private SideConfig.Face face(Direction side) {
        return SideConfig.Face.of(getBlockState().getValue(PhotonLiquefierBlock.FACING), side);
    }

    /** Whether a beam entering through the world side {@code side} is taken in. */
    public boolean takesBeams(@Nullable Direction side) {
        return !restoring && side != null && ports.input(face(side));
    }

    /**
     * What a pipe on the world side {@code side} sees (null: no particular one): liquid comes out of the output faces
     * while liquefying and goes into the input faces while restoring. Nothing at all where the player closed both, nor at a
     * face that only takes beams now: a pipe that connects there would look right and never move anything. An output face
     * stays connected in either mode, because pipes forget that they were set to extract when they lose their connection.
     */
    public @Nullable ResourceHandler<FluidResource> pipesFor(@Nullable Direction side) {
        if (side == null) {
            return pipes.getLast();
        }
        return ports.output(face(side)) || restoring && ports.input(face(side)) ? pipes.get(side.ordinal()) : null;
    }

    /** Fills or empties the bucket (or other fluid container) in the hand: as a pipe would first, then the other way. */
    public boolean useContainer(Player player, InteractionHand hand) {
        return FluidUtil.interactWithFluidHandler(player, hand, worldPosition, pipes.getLast(), null)
                || FluidUtil.interactWithFluidHandler(player, hand, worldPosition, tank, null);
    }

    // ---- working -----------------------------------------------------------------------------------------------------

    @Override
    public void receiveBeam(BeamKind kind, long flux, Vec3 direction, BlockPos source) {
        pendingFlux = BeamMath.saturatedAdd(pendingFlux, flux);
        pendingBeams++;
    }

    @Override
    public void serverTick(ServerLevel level) {
        inputFlux = Math.min(pendingFlux, PhotonConfig.LIQUEFIER_MAX_RATE.getAsInt());
        inputBeams = pendingBeams;
        pendingFlux = 0L;
        pendingBeams = 0;
        rate = 0L;
        releasers = 0;
        status = restoring ? restore(level) : liquefy();
        if (level.getGameTime() % TRANSFER_INTERVAL == 0) {
            if (!restoring && ports.autoOutput()) {
                push(level);
            }
            updateActive(status == MachineStatus.LIQUEFYING || status == MachineStatus.RESTORING);
            showFill();
        }
    }

    /** How full the tank is, 0 to 1. */
    public float fill() {
        return Math.min(1.0F, (float) tank.amount() / tank.capacity());
    }

    /** Sends the tank to the clients, which draw the liquid in it, when its level looks different. */
    private void showFill() {
        int fill = Mth.ceil(fill() * FILL_STEPS);
        if (fill != shownFill) {
            shownFill = fill;
            syncToClient();
        }
    }

    private MachineStatus liquefy() {
        int space = tank.capacity() - tank.amount();
        if (inputFlux == 0L) {
            return MachineStatus.NO_INPUT;
        }
        if (space <= 0) {
            return MachineStatus.TANK_FULL;
        }
        if (!energy.consume(PhotonConfig.LIQUEFIER_ENERGY_PER_TICK.getAsInt())) {
            return MachineStatus.NO_ENERGY;
        }
        int perMillibucket = PhotonConfig.PHOTONS_PER_MILLIBUCKET.getAsInt();
        double kept = inputFlux * PhotonConfig.LIQUEFIER_EFFICIENCY.get();
        remainder += kept;
        int made = (int) ((remainder + NOISE) / perMillibucket);
        remainder = Math.max(0.0, remainder - (double) made * perMillibucket);
        tank.setAmount(tank.amount() + Math.min(made, space));
        rate = Math.round(kept * 10.0 / perMillibucket);
        return MachineStatus.LIQUEFYING;
    }

    /**
     * Shares the liquid evenly among the attached Releasers. The one with the least room is served first, so what does not
     * fit into it goes to the others, and an odd mB goes to the one that has the fewest photons.
     */
    private MachineStatus restore(ServerLevel level) {
        List<PhotonReleaserBlockEntity> attached = attached(level);
        attached.sort(Comparator.comparingInt(PhotonReleaserBlockEntity::room));
        releasers = attached.size();
        int maxRate = (int) (PhotonConfig.LIQUEFIER_MAX_RATE.getAsInt() / PhotonReleaserBlockEntity.photonsPerMillibucket());
        int left = Math.min(maxRate, tank.amount());
        int waiting = releasers;
        for (PhotonReleaserBlockEntity releaser : attached) {
            int used = Math.min(releaser.room(), left / waiting--);
            if (used > 0) {
                left -= used;
                tank.setAmount(tank.amount() - used);
                rate += releaser.restore(used);
            }
        }
        idleTicks = rate > 0 ? 0 : Math.min(IDLE_TICKS, idleTicks + 1);
        return releasers == 0 ? MachineStatus.NO_RELEASER
                : idleTicks < IDLE_TICKS ? MachineStatus.RESTORING
                : tank.amount() == 0 ? MachineStatus.NO_LIQUID
                : MachineStatus.RELEASERS_FULL;
    }

    private List<PhotonReleaserBlockEntity> attached(ServerLevel level) {
        List<PhotonReleaserBlockEntity> attached = new ArrayList<>();
        for (Direction side : Direction.values()) {
            PhotonReleaserBlockEntity releaser = releaser(level, side);
            if (releaser != null) {
                attached.add(releaser);
            }
        }
        return attached;
    }

    /** The Releaser whose input touches the world side {@code side}, if that is an output face. */
    private @Nullable PhotonReleaserBlockEntity releaser(ServerLevel level, Direction side) {
        BlockPos pos = worldPosition.relative(side);
        return ports.output(face(side)) && LoadedChunks.blockEntity(level, pos) instanceof PhotonReleaserBlockEntity releaser
                && releaser.inputSide() == side.getOpposite() ? releaser : null;
    }

    /** Into every tank, pipe, Releaser or restoring Liquefier at an output face that takes Liquid Photon. */
    private void push(ServerLevel level) {
        for (Direction side : Direction.values()) {
            if (!ports.output(face(side))) {
                continue;
            }
            BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> cache = neighbours[side.ordinal()];
            if (cache == null) {
                cache = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, level, worldPosition.relative(side), side.getOpposite());
                neighbours[side.ordinal()] = cache;
            }
            ResourceHandlerUtil.move(tank, cache.getCapability(), resource -> true, Integer.MAX_VALUE, null);
        }
    }

    // ---- menu, diagnostics -------------------------------------------------------------------------------------------

    /** Mode and ports; the tank and the energy stay as they are. */
    @Override
    public boolean handleMenuButton(int id) {
        boolean changed = switch (id) {
            case BUTTON_LIQUEFY -> switchMode(false);
            case BUTTON_RESTORE -> switchMode(true);
            default -> ports.press(id);
        };
        if (changed) {
            facesChanged();
        }
        return changed;
    }

    private boolean switchMode(boolean restore) {
        if (restoring == restore) {
            return false;
        }
        restoring = restore;
        idleTicks = IDLE_TICKS;
        return true;
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case RESTORING -> restoring ? 1 : 0;
            case INPUT -> BeamMath.clampToInt(inputFlux);
            case INPUT_BEAMS -> inputBeams;
            case RATE -> BeamMath.clampToInt(rate);
            case LIQUID -> tank.amount();
            case LIQUID_CAPACITY -> tank.capacity();
            case LIQUID_PHOTONS -> BeamMath.clampToInt((long) tank.amount() * PhotonConfig.PHOTONS_PER_MILLIBUCKET.getAsInt());
            case RELEASERS -> releasers;
            case INPUT_PORTS -> ports.inputMask();
            case OUTPUT_PORTS -> ports.outputMask();
            case AUTO_OUTPUT -> ports.autoOutput() ? 1 : 0;
            case ENERGY -> energy.amount();
            case ENERGY_CAPACITY -> energy.capacity();
            case ENERGY_USE -> PhotonConfig.LIQUEFIER_ENERGY_PER_TICK.getAsInt();
            default -> 0;
        };
    }

    /** The mode in words, for the GUI and the Detector. */
    public static Component modeComponent(boolean restoring) {
        return Component.translatable(restoring ? "photonfluxion.liquefier.restore" : "photonfluxion.liquefier.liquefy");
    }

    /** Tank fill, like a container. */
    @Override
    public int comparatorSignal() {
        return Mth.lerpDiscrete(fill(), 0, 15);
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                line("mode", modeComponent(restoring)),
                restoring ? line("releasers", releasers) : line("input", inputFlux, inputBeams),
                restoring ? line("restored", rate) : line("liquefied", tenths(BeamMath.clampToInt(rate))),
                line("liquid", tank.amount(), tank.capacity()),
                line("energy", energy.amount(), energy.capacity()));
    }

    @Override
    public List<Component> storedContents() {
        return List.of(
                line("mode", modeComponent(restoring)),
                line("liquid", tank.amount(), tank.capacity()),
                line("energy", energy.amount(), energy.capacity()));
    }

    // ---- saving ------------------------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        restoring = input.getBooleanOr("restoring", false);
        remainder = Math.max(0.0, input.getDoubleOr("remainder", 0.0));
        ports.load(input);
        energy.load(input, "energy");
        tank.deserialize(input.childOrEmpty("tank"));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("restoring", restoring);
        output.putDouble("remainder", remainder);
        ports.save(output);
        energy.save(output, "energy");
        tank.serialize(output.child("tank"));
    }

    /** The tank as a pipe on one side may use it, by the mode and the ports at that moment; what it holds stays visible. */
    private final class Pipe extends DelegatingResourceHandler<FluidResource> {
        private final @Nullable Direction side;

        Pipe(LiquidPhotonTank tank, @Nullable Direction side) {
            super(tank);
            this.side = side;
        }

        private boolean fills() {
            return restoring && (side == null || ports.input(face(side)));
        }

        private boolean drains() {
            return !restoring && (side == null || ports.output(face(side)));
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return fills() ? super.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return fills() ? super.insert(resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return drains() ? super.extract(index, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            return drains() ? super.extract(resource, amount, transaction) : 0;
        }
    }
}

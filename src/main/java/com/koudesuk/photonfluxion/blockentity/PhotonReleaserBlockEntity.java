package com.koudesuk.photonfluxion.blockentity;

import java.util.List;
import java.util.Objects;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.block.PhotonReleaserBlock;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.RedstoneMode;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Turns Liquid Photon back into photons and sends them off as a weak beam. The liquid comes in at the back only, from a
 * restoring {@link PhotonLiquefierBlockEntity} or from any pipe, and is worth the same either way. The photons are this
 * machine's own: like the Collector it keeps them until a receiver has accepted the beam, whatever happens behind it.
 * Redstone can switch the beam off; liquid still comes in then, as far as there is room.
 */
public class PhotonReleaserBlockEntity extends BeamEmitterBlockEntity {
    public static final int STATUS = 0, PHOTONS = 1, PHOTON_CAPACITY = 2, SETTING = 3, MAX_SETTING = 4, OUTPUT = 5, BEAM_END = 6,
            REDSTONE = 7;
    /** What the GUI buttons add to the output, by button id. */
    public static final int[] STEPS = {-1_000, -100, -10, 10, 100, 1_000};
    public static final int BUTTON_REDSTONE = STEPS.length;

    /** The most to send per tick, as chosen by the player; the config caps it, so a new one sends all it may. */
    private int setting = Integer.MAX_VALUE;
    private RedstoneMode redstone = RedstoneMode.IGNORED;
    /** Restored photons, with the fraction that whole mB can leave over. */
    private double photons;
    private final Input input = new Input();

    public PhotonReleaserBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_RELEASER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.RELEASER;
    }

    @Override
    public BeamKind beamKind() {
        return BeamKind.WEAK;
    }

    @Override
    protected Vec3 beamOrigin() {
        return Vec3.atCenterOf(worldPosition).add(beamDirection().scale(0.5));
    }

    @Override
    protected Vec3 beamDirection() {
        return getBlockState().getValue(PhotonReleaserBlock.FACING).getUnitVec3();
    }

    @Override
    protected double beamRange() {
        return PhotonConfig.RELEASER_BEAM_RANGE.getAsInt();
    }

    private int output() {
        return Math.min(setting, PhotonConfig.RELEASER_MAX_OUTPUT.getAsInt());
    }

    // ---- Liquid Photon coming in ---------------------------------------------------------------------------------------

    /** The world side opposite to the beam, the only one that takes Liquid Photon. */
    public Direction inputSide() {
        return getBlockState().getValue(PhotonReleaserBlock.FACING).getOpposite();
    }

    /** What pipes see at the {@link #inputSide}. */
    public ResourceHandler<FluidResource> input() {
        return input;
    }

    /** Photons that restoring 1 mB leaves. */
    static double photonsPerMillibucket() {
        return PhotonConfig.PHOTONS_PER_MILLIBUCKET.getAsInt() * PhotonConfig.LIQUEFIER_EFFICIENCY.get();
    }

    private long photons() {
        return (long) (photons + PhotonLiquefierBlockEntity.NOISE);
    }

    /** How many mB still fit once restored. */
    int room() {
        double space = PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt() - photons + PhotonLiquefierBlockEntity.NOISE;
        return Math.max(0, (int) (space / photonsPerMillibucket()));
    }

    /** Restores {@code millibuckets}, at most the {@link #room}; returns the photons they became. */
    long restore(int millibuckets) {
        double restored = millibuckets * photonsPerMillibucket();
        photons += restored;
        touch();
        return Math.round(restored);
    }

    // ---- working -----------------------------------------------------------------------------------------------------

    @Override
    public void serverTick(ServerLevel level) {
        boolean enabled = redstone.allows(hasSignal(level));
        long out = enabled ? Math.min(photons(), output()) : 0L;
        boolean received = fire(level, out);
        if (received) {
            photons = Math.max(0.0, photons - out);
            touch();
        }
        status = !enabled ? MachineStatus.REDSTONE_DISABLED
                : output() == 0 ? MachineStatus.IDLE
                : out == 0L ? MachineStatus.NO_PHOTONS
                : received ? MachineStatus.RELEASING
                : MachineStatus.NO_RECEIVER;
        if (level.getGameTime() % 10 == 0) {
            updateActive(received);
        }
    }

    @Override
    public boolean handleMenuButton(int id) {
        if (id == BUTTON_REDSTONE) {
            redstone = redstone.next();
            setChanged();
            return true;
        }
        if (id < 0 || id >= STEPS.length) {
            return false;
        }
        limitOutput((long) output() + STEPS[id]);
        return true;
    }

    /** Sets the most to send per tick, from nothing to what the config allows. */
    public void limitOutput(long limit) {
        setting = Math.clamp(limit, 0, PhotonConfig.RELEASER_MAX_OUTPUT.getAsInt());
        setChanged();
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case PHOTONS -> BeamMath.clampToInt(photons());
            case PHOTON_CAPACITY -> PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt();
            case SETTING -> output();
            case MAX_SETTING -> PhotonConfig.RELEASER_MAX_OUTPUT.getAsInt();
            case OUTPUT -> BeamMath.clampToInt(emittedFlux());
            case BEAM_END -> beamEndId();
            case REDSTONE -> redstone.ordinal();
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                line("buffer", photons(), PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt()),
                line("output_limit", output()),
                line("output", emittedFlux()),
                line("redstone", redstone.component()),
                beamDiagnostic());
    }

    @Override
    public List<Component> storedContents() {
        return List.of(
                line("buffer", photons(), PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt()),
                line("output_limit", output()),
                line("redstone", redstone.component()));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        setting = Math.max(0, input.getIntOr("output", Integer.MAX_VALUE));
        photons = Math.max(0.0, input.getDoubleOr("photons", 0.0));
        redstone = RedstoneMode.byId(input.getIntOr("redstone", 0));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("output", setting);
        output.putDouble("photons", photons);
        output.putInt("redstone", redstone.ordinal());
    }

    /**
     * The photon buffer as a tank of Liquid Photon: what goes in is restored on the spot, and nothing comes out again.
     * It shows the photons as the liquid they came from, so that a pipe works out the free space correctly.
     */
    private final class Input implements ResourceHandler<FluidResource> {
        private final SnapshotJournal<Double> journal = new SnapshotJournal<>() {
            @Override
            protected Double createSnapshot() {
                return photons;
            }

            @Override
            protected void revertToSnapshot(Double snapshot) {
                photons = snapshot;
            }

            @Override
            protected void onRootCommit(Double originalState) {
                touch();
            }
        };

        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            return getAmountAsLong(index) == 0L ? FluidResource.EMPTY : FluidResource.of(ModFluids.LIQUID_PHOTON.get());
        }

        @Override
        public long getAmountAsLong(int index) {
            Objects.checkIndex(index, size());
            return (long) ((photons + PhotonLiquefierBlockEntity.NOISE) / photonsPerMillibucket());
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            Objects.checkIndex(index, size());
            return resource.isEmpty() || isValid(index, resource)
                    ? (long) (PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt() / photonsPerMillibucket()) : 0L;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            Objects.checkIndex(index, size());
            return LiquidPhotonTank.isLiquidPhoton(resource);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, size());
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            int inserted = isValid(index, resource) ? Math.min(amount, room()) : 0;
            if (inserted > 0) {
                journal.updateSnapshots(transaction);
                photons += inserted * photonsPerMillibucket();
            }
            return inserted;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, size());
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return 0;
        }
    }
}

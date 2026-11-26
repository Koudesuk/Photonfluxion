package com.koudesuk.photonfluxion.blockentity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.energy.EnergyBuffer;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;

/**
 * Controller (center cell) of the 3x3x3 Collision Chamber. Collides condensed beams that reach its optical
 * receiver and generates FE, pushed out through the bottom connector.
 * <p>
 * All beams collide at once, each with every other one ({@link #collide}); the result does not depend on any
 * order, and never exceeds the photons that came in.
 */
public class CollisionChamberBlockEntity extends MachineBlockEntity implements BeamReceiver {
    public static final int STATUS = 0, CONDENSED_BEAMS = 1, WEAK_BEAMS = 2, INPUT = 3, COLLIDED = 4, GENERATED = 5,
            ENERGY = 6, ENERGY_CAPACITY = 7, MAX_OUTPUT = 8;

    private record Incoming(BeamKind kind, long flux, Vec3 direction, long source) {}

    /** One condensed beam of the last tick: where it came from, its flux, and how many of its photons collided. */
    public record BeamShare(BlockPos source, long flux, double collided) {}

    private final EnergyBuffer energy = new EnergyBuffer(
            PhotonConfig.CHAMBER_ENERGY_CAPACITY::getAsInt, () -> 0, PhotonConfig.CHAMBER_MAX_ENERGY_OUTPUT::getAsInt, this::setChanged);
    private List<Incoming> pending = new ArrayList<>();
    /** The condensed beams the last tick collided (read by the Photon Analyzer). */
    private List<Incoming> lastCondensed = List.of();
    private @Nullable BlockCapabilityCache<EnergyHandler, @Nullable Direction> connector;
    private int condensedBeams;
    private int weakBeams;
    private long inputFlux;
    private long collided;
    private int generated;

    public CollisionChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COLLISION_CHAMBER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.CHAMBER;
    }

    public EnergyHandler energy() {
        return energy;
    }

    @Override
    public void receiveBeam(BeamKind kind, long flux, Vec3 direction, BlockPos source) {
        pending.add(new Incoming(kind, flux, direction, source.asLong()));
    }

    @Override
    public void serverTick(ServerLevel level) {
        List<Incoming> beams = pending;
        pending = new ArrayList<>();
        List<Incoming> condensed = beams.stream()
                .filter(beam -> beam.kind() == BeamKind.CONDENSED)
                .sorted(Comparator.comparingLong(Incoming::source))
                .limit(beamLimit())
                .toList();
        condensedBeams = condensed.size();
        lastCondensed = condensed;
        weakBeams = (int) beams.stream().filter(beam -> beam.kind() == BeamKind.WEAK).count();
        inputFlux = condensed.stream().mapToLong(Incoming::flux).reduce(0L, BeamMath::saturatedAdd);
        collided = collide(condensed, PhotonConfig.CHAMBER_MIN_ALIGNMENT.get());

        double wanted = Math.min(PhotonConfig.CHAMBER_MAX_GENERATION.getAsInt(), collided * PhotonConfig.CHAMBER_FE_PER_PHOTON.get());
        generated = energy.add((int) wanted);
        pushEnergy(level);

        status = beams.isEmpty() ? MachineStatus.NO_BEAMS
                : condensedBeams == 0 ? MachineStatus.WEAK_BEAMS_ONLY
                : condensedBeams == 1 ? MachineStatus.NEED_TWO_BEAMS
                : collided == 0 ? MachineStatus.UNALIGNED
                : generated == 0 ? MachineStatus.OUTPUT_FULL
                : MachineStatus.GENERATING;
        if (level.getGameTime() % 10 == 0) {
            updateActive(generated > 0);
            reportGeneration(level);
        }
    }

    /** Feeds the owner's generation advancements (photonfluxion:chamber_generation); the owner must be online. */
    private void reportGeneration(ServerLevel level) {
        UUID owner = owner();
        ServerPlayer player = generated > 0 && owner != null ? level.getServer().getPlayerList().getPlayer(owner) : null;
        if (player != null) {
            ModTriggers.CHAMBER_GENERATION.get().trigger(player, generated);
        }
    }

    /** {@code maxBeams} 0 means no limit. */
    private static long beamLimit() {
        int max = PhotonConfig.CHAMBER_MAX_BEAMS.getAsInt();
        return max > 0 ? max : Long.MAX_VALUE;
    }

    /**
     * Every beam collides with all the others at once. The photons coming at beam {@code i} are
     * {@code sum over j of flux_j * alignment(i, j)}, over the beams aligned at least {@code minAlignment}; beam
     * {@code i} collides {@code min(flux_i, oncoming)}: no more than it carries, no more than what comes at it.
     */
    private static long collide(List<Incoming> beams, double minAlignment) {
        double collided = 0.0;
        for (double share : shares(beams, minAlignment)) {
            collided += share;
        }
        return (long) Math.floor(collided);
    }

    /** Photons each beam collides, in list order: {@code min(flux_i, oncoming_i)} as described at {@link #collide}. */
    private static double[] shares(List<Incoming> beams, double minAlignment) {
        double[] shares = new double[beams.size()];
        for (int i = 0; i < beams.size(); i++) {
            double oncoming = 0.0;
            for (int j = 0; j < beams.size(); j++) {
                double alignment = BeamMath.alignment(beams.get(i).direction(), beams.get(j).direction());
                if (j != i && alignment > 0.0 && alignment >= minAlignment) {
                    oncoming += beams.get(j).flux() * alignment;
                }
            }
            shares[i] = Math.min(beams.get(i).flux(), oncoming);
        }
        return shares;
    }

    /** What every condensed beam of the last tick contributed (Photon Analyzer). */
    public List<BeamShare> beamShares() {
        List<Incoming> beams = lastCondensed;
        double[] shares = shares(beams, PhotonConfig.CHAMBER_MIN_ALIGNMENT.get());
        List<BeamShare> result = new ArrayList<>(beams.size());
        for (int i = 0; i < beams.size(); i++) {
            Incoming beam = beams.get(i);
            result.add(new BeamShare(BlockPos.of(beam.source()), beam.flux(), shares[i]));
        }
        return result;
    }

    private void pushEnergy(ServerLevel level) {
        if (energy.amount() == 0) {
            return;
        }
        if (connector == null) {
            connector = BlockCapabilityCache.create(Capabilities.Energy.BLOCK, level, worldPosition.below(2), Direction.UP);
        }
        EnergyHandlerUtil.move(energy, connector.getCapability(), PhotonConfig.CHAMBER_MAX_ENERGY_OUTPUT.getAsInt(), null);
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case CONDENSED_BEAMS -> condensedBeams;
            case WEAK_BEAMS -> weakBeams;
            case INPUT -> BeamMath.clampToInt(inputFlux);
            case COLLIDED -> BeamMath.clampToInt(collided);
            case GENERATED -> generated;
            case ENERGY -> energy.amount();
            case ENERGY_CAPACITY -> energy.capacity();
            case MAX_OUTPUT -> PhotonConfig.CHAMBER_MAX_ENERGY_OUTPUT.getAsInt();
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                line("beams", condensedBeams, weakBeams),
                line("input", inputFlux, condensedBeams),
                line("collided", collided),
                line("generated", generated),
                line("energy", energy.amount(), energy.capacity()));
    }

    @Override
    public List<Component> storedContents() {
        return List.of(line("energy", energy.amount(), energy.capacity()));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        energy.load(input, "energy");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        energy.save(output, "energy");
    }
}

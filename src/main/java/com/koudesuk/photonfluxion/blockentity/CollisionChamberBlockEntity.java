package com.koudesuk.photonfluxion.blockentity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.energy.EnergyBuffer;
import com.koudesuk.photonfluxion.machine.ChamberArcs;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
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
 * <p>
 * Clients see its power as electric arcs ({@link ChamberArcs}): the server sends a quantized intensity level, only in
 * the update tag and only when it changes.
 */
public class CollisionChamberBlockEntity extends MachineBlockEntity implements BeamReceiver {
    public static final int STATUS = 0, CONDENSED_BEAMS = 1, WEAK_BEAMS = 2, INPUT = 3, COLLIDED = 4, GENERATED = 5,
            ENERGY = 6, ENERGY_CAPACITY = 7, MAX_OUTPUT = 8;

    private record Incoming(BeamKind kind, long flux, Vec3 direction, long source) {}

    /** One condensed beam of the last tick: where it came from, its flux, and how many of its photons collided. */
    public record BeamShare(BlockPos source, long flux, double collided) {}

    private final EnergyBuffer energy = new EnergyBuffer(
            PhotonConfig.CHAMBER_ENERGY_CAPACITY::getAsInt, () -> 0, PhotonConfig.CHAMBER_MAX_ENERGY_OUTPUT::getAsInt, this::setChanged);
    /**
     * The beams that reached the receiver since the last tick, one per source: an emitter fires once a tick, so a beam
     * arriving again replaces itself. A chamber that is loaded but not ticking (beyond simulation distance, or next to a
     * force-loaded chunk) therefore keeps one tick's worth, never a pile of every tick it missed.
     */
    private Long2ObjectMap<Incoming> pending = new Long2ObjectOpenHashMap<>();
    /** The condensed beams the last tick collided (read by the Photon Analyzer). */
    private List<Incoming> lastCondensed = List.of();
    private @Nullable BlockCapabilityCache<EnergyHandler, @Nullable Direction> connector;
    private int condensedBeams;
    private int weakBeams;
    private long inputFlux;
    private long collided;
    private int generated;
    /** {@link ChamberArcs#level}: computed on the server, synced to clients (never saved). */
    private int arcLevel;
    /** Client only: the arcs drawn around the receiver. */
    private final ChamberArcs arcs = new ChamberArcs();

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
        pending.put(source.asLong(), new Incoming(kind, flux, direction, source.asLong()));
    }

    @Override
    public void serverTick(ServerLevel level) {
        Collection<Incoming> beams = pending.values();
        pending = new Long2ObjectOpenHashMap<>();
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
            syncArcs();
        }
    }

    /** Tells watching clients the arc intensity when it changes (it is quantized, so this stays rare). */
    private void syncArcs() {
        int next = ChamberArcs.level(generated, arcReference());
        if (next != arcLevel) {
            arcLevel = next;
            syncToClient();
        }
    }

    /** The FE/t of one maxed Photon Condenser pair colliding head-on: arc intensity 1. */
    private static double arcReference() {
        return 2.0 * PhotonConfig.CONDENSER_MAX_INPUT.getAsInt() * PhotonConfig.CONDENSER_EFFICIENCY.get()
                * PhotonConfig.CHAMBER_FE_PER_PHOTON.get();
    }

    /** Client tick: the arcs follow the synced intensity, each new one with its own crackle. */
    public void clientTick(Level level) {
        ChamberArcs.Arc arc = arcs.tick(arcLevel);
        if (arc != null) {
            Vec3 at = Vec3.atLowerCornerOf(worldPosition).add(arc.points().get(arc.points().size() / 2));
            level.playLocalSound(at.x, at.y, at.z, (arc.outward() ? ModSounds.CHAMBER_BURST : ModSounds.CHAMBER_ZAP).get(),
                    SoundSource.BLOCKS, arc.volume(), arc.pitch(), false);
        }
    }

    public ChamberArcs arcs() {
        return arcs;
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

    /** The collision maths alone (game tests): photons collided by condensed beams of these fluxes and travel directions. */
    public static long collidedPhotons(long[] fluxes, Vec3[] directions, double minAlignment) {
        List<Incoming> beams = new ArrayList<>(fluxes.length);
        for (int i = 0; i < fluxes.length; i++) {
            beams.add(new Incoming(BeamKind.CONDENSED, fluxes[i], directions[i], i));
        }
        return collide(beams, minAlignment);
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

    /**
     * Collision efficiency: collided / incoming condensed photons. Generation is pushed out at once, so the FE buffer
     * would read ~0 and say nothing; this says how well the beams are aimed.
     */
    @Override
    public int comparatorSignal() {
        return inputFlux > 0 ? Mth.lerpDiscrete((float) ((double) collided / inputFlux), 0, 15) : 0;
    }

    /** Comparators may read any of the 27 cells. */
    @Override
    protected Iterable<BlockPos> comparatorCells() {
        return ChamberStructure.cells(worldPosition);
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
        arcLevel = input.getIntOr("arc_level", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("arc_level", arcLevel);
        return tag;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        energy.save(output, "energy");
    }
}

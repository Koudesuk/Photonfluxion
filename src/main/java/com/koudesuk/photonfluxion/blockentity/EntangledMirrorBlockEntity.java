package com.koudesuk.photonfluxion.blockentity;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.beam.EntangledPairs;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.item.EntangledCrystalItem;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * One of two mirrors joined by a pair of Entangled Photon Crystals: a beam that hits the front of one leaves the other
 * straight ahead of its front, in any dimension, and as far as the beam it came from would go. Both work both ways at once.
 * <p>
 * Neither loads the chunk of the other: a beam passes only while both of them run, and is stopped by the mirror otherwise.
 * Each takes one beam; several are too many and none of them passes (like at the Photon Activator). What passes loses a
 * little, like in a reflection, and nothing is stored: light that a mirror is sent and cannot use this tick is gone.
 */
public class EntangledMirrorBlockEntity extends BeamEmitterBlockEntity implements MirrorMachine, BeamReceiver, Clearable {
    /** Up to {@link MirrorBlockEntity#PITCH_SIGNAL} as on a Mirror, except for its count of reflections. */
    public static final int STATUS = MirrorBlockEntity.STATUS, PAIR = MirrorBlockEntity.REFLECTIONS, INPUT = 8, OUTPUT = 9,
            LINK = 10, LINK_X = 11, LINK_Y = 12, LINK_Z = 13;
    /** {@link #LINK}: where the other mirror is. */
    public static final int LINK_NONE = 0, LINK_HERE = 1, LINK_OTHER_DIMENSION = 2;
    private static final int ACTIVE_INTERVAL = 10;
    /** A mirror that has not run for more ticks than this is not loaded, or at the edge of the loaded chunks. */
    private static final int AWAKE_TICKS = 2;

    private final MirrorHead head = new MirrorHead(this, () -> {
        invalidatePath();
        syncToClient();
    });
    private ItemStack crystal = ItemStack.EMPTY;
    /** {@link MachineStatus#ENTANGLED} while beams can pass, else what is missing. */
    private MachineStatus link = MachineStatus.NO_CRYSTAL;
    private @Nullable GlobalPos other;
    private long lastTick = Long.MIN_VALUE / 2;

    /** The beams that hit the front since the last tick: how many, and the last one. */
    private int pendingBeams;
    private @Nullable BlockPos pendingSource;
    private BeamKind pendingKind = BeamKind.WEAK;
    private long pendingFlux;
    private long inputFlux;

    /** What the other mirror sent since the last tick, and what its latest beam is like. */
    private long arriving;
    private BeamKind exitKind = BeamKind.WEAK;
    private double exitRange = 1.0;

    public EntangledMirrorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENTANGLED_MIRROR.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.ENTANGLED_MIRROR;
    }

    @Override
    public MirrorHead head() {
        return head;
    }

    // ---- the beam that leaves here -----------------------------------------------------------------------------------------

    @Override
    public BeamKind beamKind() {
        return exitKind;
    }

    @Override
    protected Vec3 beamOrigin() {
        return planePoint();
    }

    @Override
    protected Vec3 beamDirection() {
        return normal();
    }

    @Override
    protected double beamRange() {
        return exitRange;
    }

    @Override
    protected boolean isExit() {
        return true;
    }

    // ---- the crystal ------------------------------------------------------------------------------------------------------

    public ItemStack crystal() {
        return crystal;
    }

    public void setCrystal(ItemStack stack) {
        forgetPair();
        crystal = stack;
        syncToClient();
    }

    private @Nullable UUID pair() {
        return EntangledCrystalItem.pairOf(crystal);
    }

    private void forgetPair() {
        UUID pair = pair();
        if (pair != null && level instanceof ServerLevel server) {
            EntangledPairs.of(server.getServer()).remove(pair, here(server));
        }
    }

    private GlobalPos here(ServerLevel level) {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    /** Broken: the crystal falls out. A wrench pick-up empties the mirror first, as the crystal goes with the item. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), crystal.copy());
        }
    }

    @Override
    public void clearContent() {
        setCrystal(ItemStack.EMPTY);
    }

    @Override
    protected void onGone(ServerLevel level) {
        super.onGone(level);
        forgetPair();
    }

    // ---- the other mirror ---------------------------------------------------------------------------------------------------

    /** Whether a beam that hits the front now would pass. */
    public boolean isLinked() {
        return link == MachineStatus.ENTANGLED;
    }

    /** Server: where the other mirror is right now, in any dimension; it may be asleep. Null without one, or with several. */
    public @Nullable GlobalPos twin() {
        UUID pair = pair();
        if (pair == null || !(level instanceof ServerLevel server)) {
            return null;
        }
        List<GlobalPos> others = others(server, pair);
        return others.size() == 1 ? others.getFirst() : null;
    }

    /** The other mirrors with a crystal of this pair; those that turn out to be gone are forgotten. */
    private List<GlobalPos> others(ServerLevel level, UUID pair) {
        EntangledPairs pairs = EntangledPairs.of(level.getServer());
        GlobalPos here = here(level);
        pairs.add(pair, here);
        List<GlobalPos> others = pairs.others(pair, here);
        for (GlobalPos at : List.copyOf(others)) {
            if (!mayHold(level.getServer(), at, pair)) {
                pairs.remove(pair, at);
                others.remove(at);
            }
        }
        return others;
    }

    /** The other mirror while beams can pass; updates {@link #link} and {@link #other}. */
    private @Nullable EntangledMirrorBlockEntity findTwin(ServerLevel level) {
        other = null;
        UUID pair = pair();
        if (pair == null) {
            link = MachineStatus.NO_CRYSTAL;
            return null;
        }
        List<GlobalPos> others = others(level, pair);
        if (others.size() != 1) {
            link = others.isEmpty() ? MachineStatus.NO_TWIN : MachineStatus.TOO_MANY_TWINS;
            return null;
        }
        other = others.getFirst();
        EntangledMirrorBlockEntity twin = loadedMirror(level.getServer(), other);
        boolean awake = twin != null && level.getGameTime() - twin.lastTick <= AWAKE_TICKS;
        link = awake ? MachineStatus.ENTANGLED : MachineStatus.TWIN_ASLEEP;
        return awake ? twin : null;
    }

    /** Whether there is a crystal of that pair at {@code pos}, or no telling because it is not loaded. */
    private static boolean mayHold(MinecraftServer server, GlobalPos pos, UUID pair) {
        ServerLevel level = server.getLevel(pos.dimension());
        if (level == null || LoadedChunks.at(level, pos.pos()) == null) {
            return true;
        }
        EntangledMirrorBlockEntity mirror = loadedMirror(server, pos);
        return mirror != null && pair.equals(mirror.pair());
    }

    private static @Nullable EntangledMirrorBlockEntity loadedMirror(MinecraftServer server, GlobalPos pos) {
        ServerLevel level = server.getLevel(pos.dimension());
        return level != null && LoadedChunks.blockEntity(level, pos.pos()) instanceof EntangledMirrorBlockEntity mirror ? mirror : null;
    }

    // ---- working ------------------------------------------------------------------------------------------------------------

    /** A second beam from the same machine takes the place of the first: it means that this mirror has missed a tick. */
    @Override
    public void receiveBeam(BeamKind kind, long flux, Vec3 direction, BlockPos source) {
        if (!source.equals(pendingSource)) {
            pendingBeams++;
        }
        pendingSource = source;
        pendingKind = kind;
        pendingFlux = flux;
    }

    /** What is left of a beam of {@code flux} on the other side. */
    public static long passedOn(long flux) {
        return (long) Math.floor(flux * (1.0 - PhotonConfig.ENTANGLED_MIRROR_LOSS.get()));
    }

    /** The other mirror sends light here, to be sent off on the next tick. It gets as far as a beam {@code from} there would. */
    private void arrive(BeamKind kind, long flux, @Nullable BeamEmitterBlockEntity from) {
        arriving = flux;
        exitKind = kind;
        if (from != null && from.emissionRange() != exitRange) {
            exitRange = from.emissionRange();
            invalidatePath();
        }
    }

    @Override
    public void serverTick(ServerLevel level) {
        lastTick = level.getGameTime();
        int beams = pendingBeams;
        BlockPos source = pendingSource;
        inputFlux = beams == 1 ? pendingFlux : 0L;
        pendingBeams = 0;
        pendingSource = null;

        EntangledMirrorBlockEntity twin = findTwin(level);
        if (twin != null && inputFlux > 0L) {
            twin.arrive(pendingKind, passedOn(inputFlux), emitterAt(level, source));
        }
        long out = arriving;
        arriving = 0L;
        fire(level, out);
        // light comes in here and leaves there, and the other way round
        if (twin != null && inputFlux > 0L && out > 0L) {
            credit(level, ModTriggers.ENTANGLED_BOTH_WAYS.get()::trigger);
        }

        boolean passing = twin != null && (inputFlux > 0L || out > 0L);
        status = twin == null ? link
                : beams > 1 ? MachineStatus.TOO_MANY_BEAMS
                : passing ? MachineStatus.BEAM_PASSING
                : MachineStatus.ENTANGLED;
        if (lastTick % ACTIVE_INTERVAL == 0) {
            updateActive(passing);
        }
        head.serverTick(level);
    }

    private static @Nullable BeamEmitterBlockEntity emitterAt(ServerLevel level, @Nullable BlockPos pos) {
        return pos != null && LoadedChunks.blockEntity(level, pos) instanceof BeamEmitterBlockEntity emitter ? emitter : null;
    }

    // ---- menu, diagnostics, saving --------------------------------------------------------------------------------------------

    @Override
    public boolean handleMenuButton(int id) {
        head.press(id);
        return true;
    }

    @Override
    public int menuValue(int index) {
        UUID pair = pair();
        return switch (index) {
            case STATUS -> status.ordinal();
            case MirrorBlockEntity.YAW_X10 -> Math.round(yaw() * 10.0F);
            case MirrorBlockEntity.PITCH_X10 -> Math.round(pitch() * 10.0F);
            case PAIR -> pair == null ? -1 : EntangledCrystalItem.code(pair);
            case MirrorBlockEntity.YAW_STEP_X10 -> Math.round(yawStep() * 10.0F);
            case MirrorBlockEntity.PITCH_STEP_X10 -> Math.round(pitchStep() * 10.0F);
            case MirrorBlockEntity.YAW_SIGNAL -> head.yawSignal();
            case MirrorBlockEntity.PITCH_SIGNAL -> head.pitchSignal();
            case INPUT -> BeamMath.clampToInt(inputFlux);
            case OUTPUT -> BeamMath.clampToInt(emittedFlux());
            case LINK -> other == null || level == null ? LINK_NONE : other.dimension().equals(level.dimension()) ? LINK_HERE : LINK_OTHER_DIMENSION;
            case LINK_X -> other == null ? 0 : other.pos().getX();
            case LINK_Y -> other == null ? 0 : other.pos().getY();
            case LINK_Z -> other == null ? 0 : other.pos().getZ();
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                crystalLine(),
                other == null ? line("entangled_none") : line("entangled_with", other.pos().toShortString(), other.dimension().identifier().toString()),
                line("entangled_flux", inputFlux, emittedFlux()),
                anglesLine(),
                redstoneLine(),
                beamDiagnostic());
    }

    @Override
    public List<Component> storedContents() {
        return List.of(crystalLine(), anglesLine(), redstoneLine());
    }

    private Component crystalLine() {
        return line("crystal", EntangledCrystalItem.label(crystal));
    }

    private Component anglesLine() {
        return line("angles", tenths(menuValue(MirrorBlockEntity.YAW_X10)), tenths(menuValue(MirrorBlockEntity.PITCH_X10)));
    }

    private Component redstoneLine() {
        return line("mirror_redstone", tenths(menuValue(MirrorBlockEntity.YAW_STEP_X10)), tenths(menuValue(MirrorBlockEntity.PITCH_STEP_X10)),
                head.yawSignal(), head.pitchSignal());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        head.load(input);
        crystal = input.read("crystal", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        invalidatePath();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        head.save(output);
        if (!crystal.isEmpty()) {
            output.store("crystal", ItemStack.CODEC, crystal);
        }
    }
}

package com.koudesuk.photonfluxion.blockentity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamTracer;
import com.koudesuk.photonfluxion.block.HardLightProjectorBlock;
import com.koudesuk.photonfluxion.compat.claims.ClaimProtection;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.energy.EnergyBuffer;
import com.koudesuk.photonfluxion.hardlight.HardLightCell;
import com.koudesuk.photonfluxion.hardlight.HardLightRoad;
import com.koudesuk.photonfluxion.machine.FaceMask;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.RedstoneMode;
import com.koudesuk.photonfluxion.machine.SideConfig.Face;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Lays a {@link HardLightRoad} where a beam from its front would go, round mirrors as well. There is no such beam: this
 * machine runs on FE and Liquid Photon alone, takes no photons and sends none. The road costs Liquid Photon by its length
 * and always the same FE.
 * <p>
 * The road is laid from this machine to its end, block by block, and taken up from its end again. It is made of blocks,
 * which only ever go where there is air. This machine keeps no record of them in the save: they ask by themselves whether
 * they are still wanted.
 */
public class HardLightProjectorBlockEntity extends MachineBlockEntity {
    public static final int STATUS = 0, ROAD_X10 = 1, ROAD_END = 2, LIQUID_USE_X100 = 3, LIQUID = 4, LIQUID_CAPACITY = 5,
            ENERGY_USE = 6, ENERGY = 7, ENERGY_CAPACITY = 8, REDSTONE = 9, LIQUID_FACES = 10, ENERGY_FACES = 11;
    /** Menu buttons; the last two are the first of the {@link FaceMask#BUTTONS} for the faces that take each. */
    public static final int BUTTON_REDSTONE = 0, BUTTON_LIQUID = 1, BUTTON_ENERGY = BUTTON_LIQUID + FaceMask.BUTTONS;

    /** Ticks between tries to fill the places where something was in the way. */
    private static final int REPAIR_INTERVAL = 10;
    /** It starts once it has enough for this many ticks, so that the road does not flicker when too little comes in. */
    private static final int START_TICKS = 20;

    /** The loaded ones of every level, for the Photon Detector. Server thread only. */
    private static final Map<Level, Set<HardLightProjectorBlockEntity>> LOADED = new WeakHashMap<>();

    private final LiquidPhotonTank tank = new LiquidPhotonTank(PhotonConfig.PROJECTOR_TANK_CAPACITY::getAsInt, this::touch);
    /** What pipes see: they fill the tank, but take nothing out of it. */
    private final ResourceHandler<FluidResource> pipe = new Pipe(tank);
    private final EnergyBuffer energy = new EnergyBuffer(
            PhotonConfig.PROJECTOR_ENERGY_CAPACITY::getAsInt, PhotonConfig.PROJECTOR_MAX_ENERGY_INPUT::getAsInt, () -> 0, this::touch);
    private final FaceMask liquidFaces = FaceMask.allBut(Face.FRONT);
    private final FaceMask energyFaces = FaceMask.allBut(Face.FRONT);
    private RedstoneMode redstone = RedstoneMode.IGNORED;
    /** Liquid taken out of the tank but not used up yet: less than 1 mB. */
    private double paid;
    /** The way a beam from the front would go; null until the first tick. */
    private @Nullable BeamPath path;
    /** Length of that way (blocks). */
    private double pathLength;
    private boolean pathDirty;
    /** The whole road, and the points of the path it goes along. */
    private HardLightRoad road = HardLightRoad.NONE;
    private List<Vec3> laidAlong = List.of();
    /** How far down the path the road is laid (blocks): this grows while projecting and shrinks otherwise. */
    private double reach;
    /** Blocks of the path that carry the road. */
    private double roadLength;

    public HardLightProjectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HARD_LIGHT_PROJECTOR.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.PROJECTOR;
    }

    private Direction facing() {
        return getBlockState().getValue(HardLightProjectorBlock.FACING);
    }

    /** What a pipe on the world side {@code side} sees (null: no particular one). */
    public @Nullable ResourceHandler<FluidResource> liquidFor(@Nullable Direction side) {
        return side == null || liquidFaces.has(Face.of(facing(), side)) ? pipe : null;
    }

    /** What a cable on the world side {@code side} sees (null: no particular one). */
    public @Nullable EnergyHandler energyFor(@Nullable Direction side) {
        return side == null || energyFaces.has(Face.of(facing(), side)) ? energy : null;
    }

    /** Fills or empties the bucket (or other fluid container) in the hand. */
    public boolean useContainer(Player player, InteractionHand hand) {
        return FluidUtil.interactWithFluidHandler(player, hand, worldPosition, tank, null);
    }

    // ---- shown by the Photon Detector --------------------------------------------------------------------------------

    /** The loaded projectors of that level. */
    public static Collection<HardLightProjectorBlockEntity> in(Level level) {
        return LOADED.getOrDefault(level, Set.of());
    }

    /** The way the road goes, or would go if this machine ran; null until the first tick. */
    public @Nullable BeamPath path() {
        return path;
    }

    /** Where that way starts: in the middle of the front. */
    public Vec3 roadOrigin() {
        return Vec3.atCenterOf(worldPosition).add(roadDirection().scale(0.5));
    }

    /** Always straight ahead. */
    public Vec3 roadDirection() {
        return facing().getUnitVec3();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            LOADED.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloaded();
    }

    @Override
    public void setRemoved() {
        unloaded();
        super.setRemoved();
    }

    private void unloaded() {
        if (level instanceof ServerLevel && LOADED.containsKey(level)) {
            LOADED.get(level).remove(this);
        }
    }

    // ---- working -----------------------------------------------------------------------------------------------------

    /**
     * A new facing (wrench, structure rotation) moves the road: trace its path again on the next tick. The old one stays until
     * then, because this is also called when the machine starts and stops, and the Photon Detector would lose the way.
     */
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        pathDirty = true;
    }

    private BeamPath trace(ServerLevel level) {
        if (path == null || pathDirty || isDue(level.getGameTime(), PhotonConfig.BEAM_RETRACE_INTERVAL.getAsInt())) {
            path = BeamTracer.trace(level, worldPosition, roadOrigin(), roadDirection(), PhotonConfig.PROJECTOR_RANGE.getAsInt());
            pathLength = path.length();
            pathDirty = false;
        }
        return path;
    }

    @Override
    public void serverTick(ServerLevel level) {
        BeamPath path = trace(level);
        double length = pathLength;
        status = work(hasSignal(level), length);
        boolean projecting = status == MachineStatus.PROJECTING;
        roadLength = projecting ? length : 0.0;
        boolean moved = projecting && follow(level, path);
        double before = reach;
        reach = projecting ? Math.min(road.end(), reach + pace()) : Math.max(0.0, reach - pace());
        if (moved || reach != before || projecting && level.getGameTime() % REPAIR_INTERVAL == 0) {
            road.parts().forEach((pos, part) -> update(level, pos, part));
        }
        if (level.getGameTime() % 10 == 0) {
            updateActive(projecting);
            if (projecting) {
                credit(level, ModTriggers.ROAD_PROJECTED.get()::trigger);
            }
        }
    }

    /** Uses up what a road along {@code length} blocks costs per tick, or nothing at all if it has to stop. */
    private MachineStatus work(boolean signal, double length) {
        int energyUse = PhotonConfig.PROJECTOR_ENERGY_PER_TICK.getAsInt();
        double liquidUse = liquidUse(length);
        if (!redstone.allows(signal)) {
            return MachineStatus.REDSTONE_DISABLED;
        }
        if (!suffices(energy.amount(), energyUse, energy.capacity())) {
            return MachineStatus.NO_ENERGY;
        }
        if (!suffices(tank.amount() + paid, liquidUse, tank.capacity())) {
            return MachineStatus.NO_LIQUID;
        }
        energy.consume(energyUse);
        useLiquid(liquidUse);
        return MachineStatus.PROJECTING;
    }

    /** Whether {@code amount} is enough to go on for a tick, or to start. */
    private boolean suffices(double amount, double use, int capacity) {
        double needed = status == MachineStatus.PROJECTING ? use : Math.max(use, Math.min(capacity, use * START_TICKS));
        return amount + PhotonLiquefierBlockEntity.NOISE >= needed;
    }

    /** mB per tick for a road along {@code length} blocks. */
    private static double liquidUse(double length) {
        return length * PhotonConfig.PROJECTOR_LIQUID_USE.get() / 20.0;
    }

    /** Takes whole mB out of the tank and uses them up bit by bit. */
    private void useLiquid(double millibuckets) {
        int needed = (int) Math.ceil(millibuckets - paid - PhotonLiquefierBlockEntity.NOISE);
        if (needed > 0) {
            tank.setAmount(tank.amount() - needed);
            paid += needed;
        }
        paid = Math.max(0.0, paid - millibuckets);
    }

    // ---- the road ----------------------------------------------------------------------------------------------------

    /** Whether there should be hard light at {@code pos} right now. */
    public boolean projects(BlockPos pos) {
        HardLightRoad.Part part = road.parts().get(pos);
        return part != null && isReached(part);
    }

    private boolean isReached(HardLightRoad.Part part) {
        return reach > 0.0 && part.start() <= reach;
    }

    /** Blocks per tick at which the road is laid and taken up, so that it is done, last fade included, in the time configured. */
    private double pace() {
        return Math.max(1.0, road.end()) / (PhotonConfig.PROJECTOR_LAY_TICKS.getAsInt() - HardLightBlockEntity.FADE_TICKS);
    }

    /** Has the road go the way the path goes now, and returns whether that is another one. What it leaves goes out on the spot. */
    private boolean follow(ServerLevel level, BeamPath path) {
        if (path.points().equals(laidAlong)) {
            return false;
        }
        HardLightRoad before = road;
        road = HardLightRoad.along(path, PhotonConfig.PROJECTOR_ROAD_WIDTH.getAsInt());
        laidAlong = path.points();
        reach = Math.min(road.end(), Math.max(reach, alreadyLaid(level)));
        before.parts().keySet().stream().filter(pos -> !road.parts().containsKey(pos)).forEach(pos -> goOut(level, pos, level.getGameTime()));
        return true;
    }

    /** How far down the road there is light of this machine already: a road that was saved with its world is not laid again. */
    private double alreadyLaid(ServerLevel level) {
        return road.parts().entrySet().stream()
                .filter(part -> laid(level, part.getKey()) instanceof HardLightBlockEntity hardLight && !hardLight.isGoingOut())
                .mapToDouble(part -> part.getValue().start()).max().orElse(0.0);
    }

    private void update(ServerLevel level, BlockPos pos, HardLightRoad.Part part) {
        if (isReached(part)) {
            place(level, pos, part.cell());
        } else {
            goOut(level, pos, level.getGameTime());
        }
    }

    /** This machine's hard light at {@code pos}, if there is any. */
    private @Nullable HardLightBlockEntity laid(ServerLevel level, BlockPos pos) {
        return LoadedChunks.blockEntity(level, pos) instanceof HardLightBlockEntity hardLight && hardLight.comesFrom(worldPosition)
                ? hardLight : null;
    }

    private void goOut(ServerLevel level, BlockPos pos, long start) {
        HardLightBlockEntity laid = laid(level, pos);
        if (laid != null) {
            laid.goOut(level, start);
        }
    }

    /** Only into air, or in place of hard light of its own; never into anybody, and only where the owner may build. */
    private void place(ServerLevel level, BlockPos pos, HardLightCell cell) {
        BlockState there = LoadedChunks.blockState(level, pos);
        if (there == null) {
            return;
        }
        HardLightBlockEntity laid = laid(level, pos);
        if (laid != null) {
            laid.stay(level);
        }
        boolean free = laid != null ? !cell.equals(laid.cell()) : there.isAir();
        if (!free || isOccupied(level, pos, cell) || !ClaimProtection.mayAffect(level, owner(), pos)) {
            return;
        }
        if (laid == null) {
            level.setBlockAndUpdate(pos, ModBlocks.HARD_LIGHT.get().defaultBlockState());
        }
        if (level.getBlockEntity(pos) instanceof HardLightBlockEntity hardLight) {
            hardLight.project(level, worldPosition, cell);
        }
    }

    private static boolean isOccupied(ServerLevel level, BlockPos pos, HardLightCell cell) {
        return !level.getEntities(null, new AABB(pos)).isEmpty() && !level.isUnobstructed(null, cell.shape().move(pos));
    }

    /** Its road is taken up as if it had been switched off, but by itself: every block is told when to go. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            long now = server.getGameTime();
            road.parts().forEach((at, part) -> goOut(server, at, now + Math.max(0L, Math.round((reach - part.start()) / pace()))));
        }
    }

    // ---- menu, diagnostics, saving -----------------------------------------------------------------------------------

    @Override
    public boolean handleMenuButton(int id) {
        if (id == BUTTON_REDSTONE) {
            redstone = redstone.next();
            setChanged();
            return true;
        }
        if (!liquidFaces.press(id - BUTTON_LIQUID) && !energyFaces.press(id - BUTTON_ENERGY)) {
            return false;
        }
        facesChanged();
        return true;
    }

    /** Why the road goes no further. Something that would take a beam is just as much in its way as any other block. */
    private static BeamEnd roadEnd(BeamPath path) {
        return path.end() == BeamEnd.RECEIVED ? BeamEnd.BLOCKED : path.end();
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case ROAD_X10 -> (int) Math.round(roadLength * 10.0);
            case ROAD_END -> path == null ? 0 : roadEnd(path).ordinal() + 1;
            case LIQUID_USE_X100 -> (int) Math.round(liquidUse(roadLength) * 100.0);
            case LIQUID -> tank.amount();
            case LIQUID_CAPACITY -> tank.capacity();
            case ENERGY_USE -> energyUse();
            case ENERGY -> energy.amount();
            case ENERGY_CAPACITY -> energy.capacity();
            case REDSTONE -> redstone.ordinal();
            case LIQUID_FACES -> liquidFaces.mask();
            case ENERGY_FACES -> energyFaces.mask();
            default -> 0;
        };
    }

    /** FE used per tick right now. */
    private int energyUse() {
        return status == MachineStatus.PROJECTING ? PhotonConfig.PROJECTOR_ENERGY_PER_TICK.getAsInt() : 0;
    }

    @Override
    public List<Component> diagnostics() {
        List<Component> lines = new ArrayList<>(List.of(
                line("status", status.component()),
                line("road", tenths(menuValue(ROAD_X10)), String.format(Locale.ROOT, "%.2f", liquidUse(roadLength)), energyUse()),
                line("liquid", tank.amount(), tank.capacity()),
                line("energy", energy.amount(), energy.capacity()),
                line("redstone", redstone.component())));
        if (path != null) {
            lines.add(line("road_end", roadEnd(path).component(), path.mirrors().size()));
        }
        return lines;
    }

    @Override
    public List<Component> storedContents() {
        return List.of(
                line("liquid", tank.amount(), tank.capacity()),
                line("energy", energy.amount(), energy.capacity()),
                line("redstone", redstone.component()));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tank.deserialize(input.childOrEmpty("tank"));
        paid = Math.max(0.0, input.getDoubleOr("paid", 0.0));
        energy.load(input, "energy");
        redstone = RedstoneMode.byId(input.getIntOr("redstone", 0));
        liquidFaces.load(input, "liquid_faces");
        energyFaces.load(input, "energy_faces");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.serialize(output.child("tank"));
        output.putDouble("paid", paid);
        energy.save(output, "energy");
        output.putInt("redstone", redstone.ordinal());
        liquidFaces.save(output, "liquid_faces");
        energyFaces.save(output, "energy_faces");
    }

    private static final class Pipe extends DelegatingResourceHandler<FluidResource> {
        Pipe(LiquidPhotonTank tank) {
            super(tank);
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    }
}

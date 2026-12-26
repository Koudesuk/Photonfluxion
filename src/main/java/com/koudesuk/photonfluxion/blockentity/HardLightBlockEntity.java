package com.koudesuk.photonfluxion.blockentity;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.hardlight.HardLightCell;
import com.koudesuk.photonfluxion.hardlight.HardLightQuad;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The part of a hard light road in one block and the projector it comes from. It fades in when it is laid and out before
 * it is gone. Now and then it makes sure that it is still projected and otherwise goes out, so no road is ever left behind.
 */
public class HardLightBlockEntity extends BlockEntity {
    /** Ticks a block takes to fade in or out. */
    public static final int FADE_TICKS = 8;
    private static final int CHECK_INTERVAL = 20;
    /** Checks in a row without its projector before it goes out: a world that just loaded needs a moment. */
    private static final int PATIENCE = 3;

    /** All loaded hard light of a level, and what of it is going out. */
    private record Lights(Set<HardLightBlockEntity> all, Set<HardLightBlockEntity> leaving) {}

    /**
     * A road is a hundred blocks and more that only have to check on their projector now and then. Being called for that every
     * tick would cost far more than all the rest, so they have no ticker, and {@link #onLevelTick} looks after them. Server
     * thread only.
     */
    private static final Map<Level, Lights> LIGHTS = new WeakHashMap<>();

    private @Nullable BlockPos projector;
    private @Nullable HardLightCell cell;
    private boolean goingOut;
    /** Game time at which it began to fade in or out; the way out may still lie ahead. */
    private long fadeStart;
    private int missed;
    /** Client: what to draw, worked out once for the hard light around it. */
    private @Nullable List<HardLightQuad> quads;
    private @Nullable HardLightCell[] around = new HardLightCell[4];
    /** Client: the tick in which it last looked around. */
    private long lookedAround = -1L;

    public HardLightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HARD_LIGHT.get(), pos, state);
    }

    public @Nullable HardLightCell cell() {
        return cell;
    }

    public VoxelShape shape() {
        return cell == null ? Shapes.empty() : cell.shape();
    }

    /** What is to be seen of its bricks now. */
    public List<HardLightQuad> quads(Level level) {
        long tick = level.getGameTime();
        if (quads != null && tick == lookedAround) {
            return quads;
        }
        lookedAround = tick;
        HardLightCell[] now = new HardLightCell[around.length];
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockEntity(worldPosition.relative(side)) instanceof HardLightBlockEntity next && next.hidesOthers(tick)) {
                now[side.get2DDataValue()] = next.cell;
            }
        }
        if (quads == null || !Arrays.equals(now, around)) {
            around = now;
            quads = cell == null ? List.of() : HardLightQuad.of(cell, now, worldPosition);
        }
        return quads;
    }

    /** Whether all of it is there during this whole tick; what is still fading hides nothing. */
    private boolean hidesOthers(long tick) {
        return goingOut ? tick < fadeStart : tick - fadeStart >= FADE_TICKS;
    }

    boolean comesFrom(BlockPos projector) {
        return projector.equals(this.projector);
    }

    boolean isGoingOut() {
        return goingOut;
    }

    /** How much of it is to be seen at this game time: 0 (nothing) to 1. */
    public float light(double time) {
        float done = (float) Math.clamp((time - fadeStart) / FADE_TICKS, 0.0, 1.0);
        return goingOut ? 1.0F - done : done;
    }

    void project(Level level, BlockPos projector, HardLightCell cell) {
        if (this.cell == null) {
            fadeStart = level.getGameTime();
        }
        this.projector = projector;
        this.cell = cell;
        send(level);
    }

    /** Fades out from game time {@code start} on, and is gone after that. */
    void goOut(Level level, long start) {
        if (!goingOut) {
            turn(level, true, start);
        }
    }

    /** Takes that back. */
    void stay(Level level) {
        if (goingOut) {
            turn(level, false, level.getGameTime());
        }
    }

    /** Fades the other way from {@code start} on, with as much light as it has by then. */
    private void turn(Level level, boolean out, long start) {
        int done = Math.clamp(start - fadeStart, 0, FADE_TICKS);
        goingOut = out;
        fadeStart = start - (FADE_TICKS - done);
        watch(level);
        send(level);
    }

    private void send(Level level) {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ---- looked after together -------------------------------------------------------------------------------------------

    public static void onLevelTick(LevelTickEvent.Post event) {
        // the client has its own thread and must not even look into the map
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) {
            return;
        }
        Lights lights = LIGHTS.get(level);
        if (lights == null) {
            return;
        }
        long now = level.getGameTime();
        // those that are gone leave the set
        for (HardLightBlockEntity hardLight : List.copyOf(lights.leaving())) {
            if (now - hardLight.fadeStart >= FADE_TICKS && hardLight.isTicking(level)) {
                level.removeBlock(hardLight.worldPosition, false);
            }
        }
        if (now % CHECK_INTERVAL == 0) {
            for (HardLightBlockEntity hardLight : lights.all()) {
                if (!hardLight.goingOut && hardLight.isTicking(level)) {
                    hardLight.check(level, now);
                }
            }
        }
    }

    /** Like for a ticker: nothing happens at the edge of the loaded chunks, where its projector may be missing. */
    private boolean isTicking(ServerLevel level) {
        return level.isPositionTickingWithEntitiesLoaded(ChunkPos.pack(worldPosition));
    }

    private void check(ServerLevel level, long now) {
        missed = isProjected(level) ? 0 : missed + 1;
        if (missed >= PATIENCE) {
            goOut(level, now);
        }
    }

    private boolean isProjected(ServerLevel level) {
        return projector != null && LoadedChunks.blockEntity(level, projector) instanceof HardLightProjectorBlockEntity machine
                && machine.projects(worldPosition);
    }

    /** Has {@link #onLevelTick} look after it, by what it is doing now. */
    private void watch(Level level) {
        Lights lights = LIGHTS.computeIfAbsent(level, l -> new Lights(new LinkedHashSet<>(), new LinkedHashSet<>()));
        lights.all().add(this);
        if (goingOut) {
            lights.leaving().add(this);
        } else {
            lights.leaving().remove(this);
        }
    }

    private void unwatch() {
        Lights lights = level instanceof ServerLevel ? LIGHTS.get(level) : null;
        if (lights != null) {
            lights.all().remove(this);
            lights.leaving().remove(this);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            watch(level);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unwatch();
    }

    @Override
    public void setRemoved() {
        unwatch();
        super.setRemoved();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        projector = input.read("projector", BlockPos.CODEC).orElse(null);
        cell = input.read("cell", HardLightCell.CODEC).orElse(null);
        goingOut = input.getBooleanOr("going_out", false);
        fadeStart = input.getLongOr("fade_start", 0L);
        quads = null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("projector", BlockPos.CODEC, projector);
        output.storeNullable("cell", HardLightCell.CODEC, cell);
        output.putBoolean("going_out", goingOut);
        output.putLong("fade_start", fadeStart);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}

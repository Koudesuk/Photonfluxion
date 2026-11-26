package com.koudesuk.photonfluxion.analyzer;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.RedstoneMode;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the Photon Analyzer can change on a machine: its block state (the facing a wrench turns), its angles and the
 * redstone mode. The screen works them out by pressing the machine's own buttons on its copy of the block entity, so
 * a preview behaves exactly like the machine; only Save puts them on the real machine.
 *
 * @param angles   null for machines that do not steer
 * @param redstone redstone mode ordinal, -1 for machines without one
 */
public record MachineSettings(BlockState state, @Nullable Angles angles, int redstone) {
    private static final StreamCodec<ByteBuf, BlockState> BLOCK_STATE = ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY);
    public static final StreamCodec<RegistryFriendlyByteBuf, MachineSettings> STREAM_CODEC =
            StreamCodec.ofMember(MachineSettings::write, MachineSettings::read);

    /** What the machine is set to now. */
    public static MachineSettings of(MachineBlockEntity machine) {
        Angles angles = machine instanceof Aimable aimable ? new Angles(aimable.gimbal().yaw(), aimable.gimbal().pitch()) : null;
        int redstone = machine instanceof PhotonCondenserBlockEntity ? machine.menuValue(PhotonCondenserBlockEntity.REDSTONE) : -1;
        return new MachineSettings(machine.getBlockState(), angles, redstone);
    }

    /** Whether these settings may go on a machine whose block is now {@code current}. */
    public boolean fits(BlockState current) {
        return state.getBlock() == current.getBlock() && state.hasProperty(MachineBlock.ACTIVE);
    }

    /** The block state to use, keeping the machine's own ACTIVE (working) look. */
    private BlockState stateFor(BlockState current) {
        return current.hasProperty(MachineBlock.ACTIVE) ? state.setValue(MachineBlock.ACTIVE, current.getValue(MachineBlock.ACTIVE)) : state;
    }

    /**
     * Puts the settings on a block entity directly, telling no one (no sync): on the screen's copy for the preview
     * ({@code withRedstone}), and for a moment on the real machine while the server traces the preview beams (only
     * what the beams depend on: facing and angles).
     *
     * @return how to put the block entity back as it was
     */
    public Runnable applyTo(MachineBlockEntity machine, boolean withRedstone) {
        BlockState oldState = machine.getBlockState();
        Aimable aimable = machine instanceof Aimable a ? a : null;
        Angles oldAngles = aimable == null ? null : new Angles(aimable.gimbal().yaw(), aimable.gimbal().pitch());
        int oldRedstone = withRedstone && machine instanceof PhotonCondenserBlockEntity ? machine.menuValue(PhotonCondenserBlockEntity.REDSTONE) : -1;
        if (fits(oldState)) {
            machine.setBlockState(stateFor(oldState));
        }
        if (aimable != null && angles != null) {
            aimable.gimbal().set(angles);
        }
        if (withRedstone) {
            setRedstone(machine, redstone);
        }
        return () -> {
            machine.setBlockState(oldState);
            if (aimable != null && oldAngles != null) {
                aimable.gimbal().set(oldAngles);
            }
            setRedstone(machine, oldRedstone);
        };
    }

    /** Save: puts the settings on the real machine at {@code pos}, the way its screen and a wrench would. */
    public void apply(ServerLevel level, BlockPos pos) {
        BlockState now = level.getBlockState(pos);
        if (!fits(now)) {
            return;
        }
        BlockState wanted = stateFor(now);
        if (wanted != now) {
            level.setBlock(pos, wanted, Block.UPDATE_ALL);
            // energy sides follow the facing, like after a wrench turn
            level.invalidateCapabilities(pos);
        }
        MachineBlockEntity machine = level.getBlockEntity(pos) instanceof MachineBlockEntity found ? found : null;
        if (angles != null && machine instanceof Aimable aimable) {
            aimable.setAngles(angles);
        }
        setRedstone(machine, redstone);
    }

    /** The redstone mode only cycles (its screen button): at most one full round. */
    private static void setRedstone(@Nullable MachineBlockEntity machine, int redstone) {
        if (redstone < 0 || !(machine instanceof PhotonCondenserBlockEntity condenser)) {
            return;
        }
        for (int i = 0; i < RedstoneMode.values().length && condenser.menuValue(PhotonCondenserBlockEntity.REDSTONE) != redstone; i++) {
            condenser.handleMenuButton(PhotonCondenserBlockEntity.BUTTON_REDSTONE);
        }
    }

    private void write(RegistryFriendlyByteBuf buf) {
        BLOCK_STATE.encode(buf, state);
        buf.writeBoolean(angles != null);
        if (angles != null) {
            buf.writeDouble(angles.yaw());
            buf.writeDouble(angles.pitch());
        }
        buf.writeVarInt(redstone);
    }

    private static MachineSettings read(RegistryFriendlyByteBuf buf) {
        BlockState state = BLOCK_STATE.decode(buf);
        Angles angles = buf.readBoolean() ? new Angles(buf.readDouble(), buf.readDouble()) : null;
        return new MachineSettings(state, angles, buf.readVarInt());
    }
}

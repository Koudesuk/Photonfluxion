package com.koudesuk.photonfluxion.block;

import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Storage block of Photonium. Glows (light 15, set in its properties) and, when enabled in the config, gives a
 * short redstone pulse every {@code pulseInterval} ticks: a weak signal on every side, like a redstone block,
 * switched by scheduled ticks the way vanilla's observer does it. The loop keeps running while the pulse is
 * disabled, so toggling the option takes effect without replacing the blocks.
 */
public class PhotoniumBlock extends Block {
    public static final MapCodec<PhotoniumBlock> CODEC = simpleCodec(PhotoniumBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final int PULSE_TICKS = 2;

    public PhotoniumBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected MapCodec<PhotoniumBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!state.is(oldState.getBlock()) && !level.isClientSide() && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, interval());
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, false), Block.UPDATE_ALL);
            level.scheduleTick(pos, this, interval() - PULSE_TICKS);
        } else if (PhotonConfig.PHOTONIUM_PULSE.getAsBoolean()) {
            level.setBlock(pos, state.setValue(POWERED, true), Block.UPDATE_ALL);
            level.scheduleTick(pos, this, PULSE_TICKS);
        } else {
            level.scheduleTick(pos, this, interval());
        }
    }

    private static int interval() {
        return PhotonConfig.PHOTONIUM_PULSE_INTERVAL.getAsInt();
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }
}

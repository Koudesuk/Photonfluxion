package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Photon Activator. {@link #FACING} is where its window (the model's north side) looks; it is placed facing the
 * player, like a furnace. Beams are only taken through the back face, and only square on: within
 * {@link #SQUARE_DEGREES}, half the finest step of a condenser or mirror, so in practice exactly perpendicular.
 * Every other beam stops at the block like at a wall, and its source keeps the photons.
 */
public class PhotonActivatorBlock extends DirectionalMachineBlock<PhotonActivatorBlockEntity> implements BeamInteractor {
    public static final MapCodec<PhotonActivatorBlock> CODEC = simpleCodec(PhotonActivatorBlock::new);
    public static final double SQUARE_DEGREES = 0.05;
    private static final double SQUARE_COS = Math.cos(Math.toRadians(SQUARE_DEGREES));

    public PhotonActivatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<PhotonActivatorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<PhotonActivatorBlockEntity> blockEntityType() {
        return ModBlockEntities.PHOTON_ACTIVATOR.get();
    }

    /** Ingredient fill, like a furnace or chest. */
    @Override
    protected boolean hasComparatorOutput() {
        return true;
    }

    /** The window faces the player. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** The client ticks too, for the turntable and the ingot's activation. */
    @Override
    public <E extends BlockEntity> @Nullable BlockEntityTicker<E> getTicker(Level level, BlockState state, BlockEntityType<E> type) {
        return level.isClientSide()
                ? createTickerHelper(type, blockEntityType(), (l, pos, s, activator) -> activator.clientTick())
                : super.getTicker(level, state, type);
    }

    /** A beam entering through the back face travels towards the window: along {@link #FACING}. */
    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        Direction facing = state.getValue(FACING);
        boolean square = ray.entryFace(pos) == facing.getOpposite() && ray.dir().dot(facing.getUnitVec3()) >= SQUARE_COS;
        return square ? BeamHit.receive(ray.entry(pos), pos) : BeamHit.block(ray.entry(pos), pos);
    }
}

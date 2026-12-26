package com.koudesuk.photonfluxion.block;

import java.util.Map;

import com.koudesuk.photonfluxion.blockentity.RiderControllerBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Picks where the Photon Rider beside it goes ({@link RiderControllerBlockEntity}). Its screen faces the player who places it. */
public class RiderControllerBlock extends DirectionalMachineBlock<RiderControllerBlockEntity> {
    public static final MapCodec<RiderControllerBlock> CODEC = simpleCodec(RiderControllerBlock::new);
    /** The model; built with the screen to the north. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.boxZ(14.0, 0.0, 3.0, 2.0, 14.0), // foot
            Block.boxZ(10.0, 3.0, 4.0, 2.0, 4.0), // rest below the screen
            Block.boxZ(10.0, 3.0, 6.0, 4.0, 14.0), // the slope of the screen, in four steps, and the back
            Block.boxZ(10.0, 6.0, 8.0, 6.0, 14.0),
            Block.boxZ(10.0, 8.0, 10.0, 8.0, 14.0),
            Block.boxZ(10.0, 10.0, 12.0, 10.0, 13.0),
            side(1.0), side(13.0)));

    public RiderControllerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<RiderControllerBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<RiderControllerBlockEntity> blockEntityType() {
        return ModBlockEntities.RIDER_CONTROLLER.get();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** One of the two walls beside the screen, two pixels wide, rising to the back in three steps. */
    private static VoxelShape side(double x) {
        return Shapes.or(
                Block.box(x, 3.0, 3.0, x + 2.0, 8.0, 6.0),
                Block.box(x, 3.0, 6.0, x + 2.0, 12.0, 10.0),
                Block.box(x, 3.0, 10.0, x + 2.0, 13.0, 13.0));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Buttons, levers and the like attach to the whole cell. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}

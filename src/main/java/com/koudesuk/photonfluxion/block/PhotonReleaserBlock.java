package com.koudesuk.photonfluxion.block;

import java.util.Map;

import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Turns Liquid Photon into a beam ({@link PhotonReleaserBlockEntity}): {@link #FACING} is where the beam goes, any of the
 * six directions; the liquid comes in at the opposite face.
 */
public class PhotonReleaserBlock extends MachineBlock<PhotonReleaserBlockEntity> {
    public static final MapCodec<PhotonReleaserBlock> CODEC = simpleCodec(PhotonReleaserBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** The model; built with the muzzle to the north. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateAll(Shapes.or(
            Block.boxZ(6.0, 15.0, 16.0), // inlet
            Block.boxZ(14.0, 9.0, 15.0), // body with a heatsink on each of its four sides, and its front plate
            Block.boxZ(16.0, 10.0, 10.0, 14.0),
            Block.boxZ(10.0, 16.0, 10.0, 14.0),
            Block.boxZ(12.0, 7.0, 9.0),
            Block.boxZ(4.0, 2.0, 7.0), // barrel and muzzle
            Block.boxZ(6.0, 0.0, 2.0),
            Block.box(2.0, 6.0, 3.0, 4.0, 10.0, 7.0), // the four accelerators around the barrel
            Block.box(12.0, 6.0, 3.0, 14.0, 10.0, 7.0),
            Block.box(6.0, 2.0, 3.0, 10.0, 4.0, 7.0),
            Block.box(6.0, 12.0, 3.0, 10.0, 14.0, 7.0)));

    public PhotonReleaserBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<PhotonReleaserBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<PhotonReleaserBlockEntity> blockEntityType() {
        return ModBlockEntities.PHOTON_RELEASER.get();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    /** The beam leaves away from the block it is placed on, so its input always touches that block. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }
}

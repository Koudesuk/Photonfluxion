package com.koudesuk.photonfluxion.block;

import java.util.Map;

import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PhotonCollectorBlock extends DirectionalMachineBlock<PhotonCollectorBlockEntity> {
    public static final MapCodec<PhotonCollectorBlock> CODEC = simpleCodec(PhotonCollectorBlock::new);
    /** The model, for players and beams alike; built with the output port to the north. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.column(8.0, 0.0, 1.0), // foot
            Block.column(14.0, 10.0, 1.0, 3.0), // plinth, two crossed slabs
            Block.column(10.0, 14.0, 1.0, 3.0),
            Block.column(8.0, 3.0, 4.5), // photon tank: base, glass, crown
            Block.column(6.0, 4.5, 13.75),
            Block.column(4.0, 13.75, 14.5),
            Block.column(15.0, 6.0, 11.5, 14.0), // the four petals, one slab per opposite pair
            Block.column(6.0, 15.0, 11.5, 14.0),
            Block.boxZ(5.0, 5.5, 10.5, 0.0, 1.25), // output port and its feed
            Block.boxZ(2.0, 7.0, 9.0, 1.25, 5.0)));
    /** What other blocks attach to. */
    private static final VoxelShape SUPPORT = Block.box(0.0, 0.0, 0.0, 16.0, 14.5, 16.0);

    public PhotonCollectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<PhotonCollectorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<PhotonCollectorBlockEntity> blockEntityType() {
        return ModBlockEntities.PHOTON_COLLECTOR.get();
    }

    /** Buffer fill: a full buffer means nothing is taking the beam. */
    @Override
    protected boolean hasComparatorOutput() {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Lanterns and the like hang below the whole cell as they always did; only players, mobs and beams follow the model. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SUPPORT;
    }
}

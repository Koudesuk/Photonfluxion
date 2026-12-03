package com.koudesuk.photonfluxion.block;

import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PhotonCollectorBlock extends DirectionalMachineBlock<PhotonCollectorBlockEntity> {
    public static final MapCodec<PhotonCollectorBlock> CODEC = simpleCodec(PhotonCollectorBlock::new);
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 14.5, 16.0);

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
        return SHAPE;
    }
}

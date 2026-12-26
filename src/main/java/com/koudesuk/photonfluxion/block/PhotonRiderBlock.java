package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Middle cell of a Photon Rider platform; it renders the whole 3x3x1 model and owns the parts around it. */
public class PhotonRiderBlock extends MachineBlock<PhotonRiderBlockEntity> implements BeamInteractor {
    public static final MapCodec<PhotonRiderBlock> CODEC = simpleCodec(PhotonRiderBlock::new);

    public PhotonRiderBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<PhotonRiderBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<PhotonRiderBlockEntity> blockEntityType() {
        return ModBlockEntities.PHOTON_RIDER.get();
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return RiderStructure.canPlace(context, context.getClickedPos()) ? defaultBlockState() : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            RiderStructure.placeParts(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        MultiblockPartBlock.removeParts(level, pos, RiderStructure.cells(pos));
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RiderStructure.outline(1, 1);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RiderStructure.collision(1, 1);
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        return RiderStructure.interact(level, pos, pos, ray);
    }
}

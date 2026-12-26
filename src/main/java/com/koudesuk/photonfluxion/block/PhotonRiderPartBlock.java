package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Invisible outer cell of a Photon Rider platform. */
public class PhotonRiderPartBlock extends MultiblockPartBlock {
    public static final MapCodec<PhotonRiderPartBlock> CODEC = simpleCodec(PhotonRiderPartBlock::new);
    public static final IntegerProperty PX = IntegerProperty.create("px", 0, 2);
    public static final IntegerProperty PZ = IntegerProperty.create("pz", 0, 2);

    public PhotonRiderPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PX, 0).setValue(PZ, 0));
    }

    @Override
    protected MapCodec<PhotonRiderPartBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PX, PZ);
    }

    @Override
    protected BlockPos controllerOf(BlockPos pos, BlockState state) {
        return pos.offset(1 - state.getValue(PX), 0, 1 - state.getValue(PZ));
    }

    @Override
    protected Block controller() {
        return ModBlocks.PHOTON_RIDER.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RiderStructure.outline(state.getValue(PX), state.getValue(PZ));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RiderStructure.collision(state.getValue(PX), state.getValue(PZ));
    }

    /** A signal to any cell counts for the whole platform. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        MachineBlock.neighbourChanged(level, controllerOf(pos, state));
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        return RiderStructure.interact(level, controllerOf(pos, state), pos, ray);
    }
}

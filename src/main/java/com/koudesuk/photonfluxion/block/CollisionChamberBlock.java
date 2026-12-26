package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Center cell of the chamber; it renders the whole 3x3x3 model and owns the parts around it. */
public class CollisionChamberBlock extends MachineBlock<CollisionChamberBlockEntity> implements BeamInteractor {
    public static final MapCodec<CollisionChamberBlock> CODEC = simpleCodec(CollisionChamberBlock::new);

    public CollisionChamberBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<CollisionChamberBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<CollisionChamberBlockEntity> blockEntityType() {
        return ModBlockEntities.COLLISION_CHAMBER.get();
    }

    /** Collision efficiency: the share of the incoming photons that collide. */
    @Override
    protected boolean hasComparatorOutput() {
        return true;
    }

    /** Clients tick the chamber too, for its arcs; the server ticks it like every machine. */
    @Override
    public <E extends BlockEntity> @Nullable BlockEntityTicker<E> getTicker(Level level, BlockState state, BlockEntityType<E> type) {
        return level.isClientSide()
                ? createTickerHelper(type, blockEntityType(), (l, pos, s, chamber) -> chamber.clientTick(l))
                : super.getTicker(level, state, type);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return ChamberStructure.canPlace(context, context.getClickedPos()) ? defaultBlockState() : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            ChamberStructure.placeParts(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        MultiblockPartBlock.removeParts(level, pos, ChamberStructure.cells(pos));
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ChamberStructure.outline(1, 1, 1);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ChamberStructure.collision(1, 1, 1);
    }

    /**
     * Torches, levers and the like attach to the cube's faces as they always did, wherever the model is; only
     * players, mobs and beams follow the model.
     */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    /**
     * A chamber cell can be a full block (the controller is, inside the receiver), which vanilla ambient occlusion
     * reads as a solid neighbour (shade 0.2) and would render the model almost black. Same fix as vanilla glass.
     */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        return ChamberStructure.interact(pos, pos, ray);
    }
}

package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Invisible filler cell of the chamber. Its outline is the whole model, but it is only solid where the model is. */
public class CollisionChamberPartBlock extends MultiblockPartBlock {
    public static final MapCodec<CollisionChamberPartBlock> CODEC = simpleCodec(CollisionChamberPartBlock::new);
    public static final IntegerProperty PX = IntegerProperty.create("px", 0, 2);
    public static final IntegerProperty PY = IntegerProperty.create("py", 0, 2);
    public static final IntegerProperty PZ = IntegerProperty.create("pz", 0, 2);

    public CollisionChamberPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PX, 1).setValue(PY, 0).setValue(PZ, 1));
    }

    @Override
    protected MapCodec<CollisionChamberPartBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PX, PY, PZ);
    }

    @Override
    protected BlockPos controllerOf(BlockPos pos, BlockState state) {
        return ChamberStructure.controllerOf(pos, state);
    }

    @Override
    protected Block controller() {
        return ModBlocks.COLLISION_CHAMBER.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ChamberStructure.outline(state.getValue(PX), state.getValue(PY), state.getValue(PZ));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ChamberStructure.collision(state.getValue(PX), state.getValue(PY), state.getValue(PZ));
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

    /** Comparators read the chamber from any of its cells. */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return MachineBlock.comparatorSignalAt(level, pos);
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        return ChamberStructure.interact(ChamberStructure.controllerOf(pos, state), pos, ray);
    }
}

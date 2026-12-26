package com.koudesuk.photonfluxion.block;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Spherical condenser: accepts beams from every side except its output port, the face carrying the nozzle.
 * {@link #FACING} is where the nozzle points, any of the six directions (the model's north side, turned by
 * {@link com.koudesuk.photonfluxion.machine.Mount#FRONT}). Saves from the horizontal-only version load unchanged:
 * the property keeps its name and every old value.
 * <p>
 * Only its shape follows the model, for players and mobs: beams are taken anywhere in the cell, and to redstone,
 * attached blocks and pathfinding it is the full block it always was.
 */
public class PhotonCondenserBlock extends MachineBlock<PhotonCondenserBlockEntity> implements BeamInteractor {
    public static final MapCodec<PhotonCondenserBlock> CODEC = simpleCodec(PhotonCondenserBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** The glass sphere, open to the north, and the room its nozzle turns in. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateAll(Shapes.or(
            Block.box(0.0, 5.0, 5.0, 16.0, 11.0, 11.0), // sphere: three long bars, three thick ones
            Block.column(6.0, 0.0, 16.0),
            Block.boxZ(6.0, 2.0, 16.0),
            Block.box(1.0, 3.0, 3.0, 15.0, 13.0, 13.0),
            Block.column(10.0, 1.0, 15.0),
            Block.boxZ(10.0, 2.0, 15.0),
            Block.boxZ(5.0, 1.0, 2.0))); // nozzle

    public PhotonCondenserBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<PhotonCondenserBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<PhotonCondenserBlockEntity> blockEntityType() {
        return ModBlockEntities.PHOTON_CONDENSER.get();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    /** The nozzle points where the player looks, up and down included (like an observer). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection());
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

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Ambient occlusion of a full block, so the machine and the blocks around it look as they did. */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 0.2F;
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        Direction face = ray.entryFace(pos);
        return face == null || face == state.getValue(FACING)
                ? BeamHit.block(ray.entry(pos), pos)
                : BeamHit.receive(ray.entry(pos), pos);
    }
}

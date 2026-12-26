package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.HardLightBlockEntity;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of a hard light road, put here and taken away again by a Hard Light Projector. It carries players and mobs but
 * cannot be aimed at, so nobody can mine it and whatever is built takes its place; beams pass.
 */
public class HardLightBlock extends BaseEntityBlock implements BeamInteractor {
    public static final MapCodec<HardLightBlock> CODEC = simpleCodec(HardLightBlock::new);
    public static final int LIGHT = 7;
    /** Like a hay bale: running down a steep road leaves the ground for a few blocks at a time, which must not hurt. */
    private static final float FALL_DAMAGE = 0.2F;

    public HardLightBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<HardLightBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HardLightBlockEntity(pos, state);
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        return null;
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        entity.causeFallDamage(fallDistance, FALL_DAMAGE, level.damageSources().fall());
    }

    /** Drawn by its block entity renderer. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof HardLightBlockEntity hardLight ? hardLight.shape() : Shapes.empty();
    }

    /** The camera looks through it. */
    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    /** Like a slab: mobs walk on it, not through it. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}

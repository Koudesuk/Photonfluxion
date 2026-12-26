package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An iris that redstone opens ({@link #ACTIVE} = open). A beam that enters this cell either runs clear through the open
 * iris, without loss, or stops here: nothing leaks past the frame.
 * <p>
 * Only its shape follows the frame as it is turned, for players and mobs; other blocks attach to the whole cell.
 */
public class OpticalShutterBlock extends MachineBlock<OpticalShutterBlockEntity> implements BeamInteractor {
    public static final MapCodec<OpticalShutterBlock> CODEC = simpleCodec(OpticalShutterBlock::new);

    public OpticalShutterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<OpticalShutterBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<OpticalShutterBlockEntity> blockEntityType() {
        return ModBlockEntities.OPTICAL_SHUTTER.get();
    }

    /**
     * Turns square to the beam it is placed in. Without one it faces the way the player looks, unless the Wrench that
     * picked it up saved its angles.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
        super.setPlacedBy(level, pos, state, by, itemStack);
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof OpticalShutterBlockEntity shutter) || shutter.align()) {
            return;
        }
        if (by != null && !itemStack.has(DataComponents.BLOCK_ENTITY_DATA)) {
            shutter.aimAlong(by.getDirection().getUnitVec3());
        }
    }

    /** The whole cell where there is no block entity to ask. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof OpticalShutterBlockEntity shutter ? shutter.shape() : Shapes.block();
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return direction != null;
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        if (!(level.getBlockEntity(pos) instanceof OpticalShutterBlockEntity shutter)) {
            return BeamHit.block(ray.entry(pos), pos);
        }
        return state.getValue(ACTIVE) && shutter.passes(ray) ? null : BeamHit.block(shutter.stopPoint(ray), pos);
    }
}

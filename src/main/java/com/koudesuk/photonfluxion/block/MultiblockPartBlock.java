package com.koudesuk.photonfluxion.block;

import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Invisible filler cell of a machine larger than one block. It forwards interaction to the controller, and removing it
 * (mining, explosion, commands) removes the whole machine, which drops one item. Its properties are its offset in the
 * machine, so it finds its controller without any block entity.
 */
public abstract class MultiblockPartBlock extends Block implements BeamInteractor {
    protected MultiblockPartBlock(Properties properties) {
        super(properties);
    }

    /** Where the controller of the part at {@code pos} is. */
    protected abstract BlockPos controllerOf(BlockPos pos, BlockState state);

    /** The block of that controller; its item places the whole machine. */
    protected abstract Block controller();

    /** Parts resolve to their controller, anything else to itself. */
    public static BlockPos resolve(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof MultiblockPartBlock part ? part.controllerOf(pos, state) : pos;
    }

    /** Whether a machine of these cells, which make up the box {@code room}, can be placed. */
    static boolean canPlace(BlockPlaceContext context, Iterable<BlockPos> cells, AABB room) {
        Level level = context.getLevel();
        for (BlockPos cell : cells) {
            if (!level.isInWorldBounds(cell) || !level.getBlockState(cell).canBeReplaced(context)) {
                return false;
            }
        }
        return level.isUnobstructed(null, Shapes.create(room));
    }

    /** Removes the parts belonging to {@code controller} without drops (the controller drops the item). */
    static void removeParts(Level level, BlockPos controller, Iterable<BlockPos> cells) {
        for (BlockPos cell : cells) {
            BlockState state = level.getBlockState(cell);
            if (state.getBlock() instanceof MultiblockPartBlock part && part.controllerOf(cell, state).equals(controller)) {
                level.removeBlock(cell, false);
            }
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    /** The camera of a rider looks past it like past the machine it belongs to; walls still stop it. */
    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return PhotonRideEntity.carries(context) ? Shapes.empty() : super.getVisualShape(state, level, pos, context);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return MachineBlock.itemUse(stack, level, pos, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return MachineBlock.openMachineMenu(level, pos, player);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // creative: take the whole machine down first so nothing drops
        if (!level.isClientSide() && player.isCreative()) {
            level.destroyBlock(controllerOf(pos, state), false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        BlockPos controller = controllerOf(pos, state);
        if (level.getBlockState(controller).is(controller())) {
            level.destroyBlock(controller, true);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(controller());
    }
}

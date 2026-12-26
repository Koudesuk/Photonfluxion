package com.koudesuk.photonfluxion.block;

import java.util.Map;

import com.koudesuk.photonfluxion.blockentity.HardLightProjectorBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lays a road of hard light ({@link HardLightProjectorBlockEntity}) from its front, which faces away from the player who
 * places it. Liquid Photon and FE go in through the other faces.
 */
public class HardLightProjectorBlock extends DirectionalMachineBlock<HardLightProjectorBlockEntity> {
    public static final MapCodec<HardLightProjectorBlock> CODEC = simpleCodec(HardLightProjectorBlock::new);
    /** The model; built with the lens to the north. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.boxZ(14.0, 0.0, 2.0, 2.0, 15.0), // foot and column
            Block.boxZ(8.0, 2.0, 5.0, 4.0, 11.0),
            Block.boxZ(16.0, 5.0, 16.0, 2.0, 16.0), // body
            Block.boxZ(14.0, 6.0, 14.0, 1.0, 2.0), // lens, set back in its frame
            Block.boxZ(16.0, 4.0, 6.0, 0.0, 2.0),
            Block.boxZ(16.0, 14.0, 16.0, 0.0, 2.0),
            Block.box(0.0, 6.0, 0.0, 1.0, 14.0, 2.0),
            Block.box(15.0, 6.0, 0.0, 16.0, 14.0, 2.0)));

    public HardLightProjectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<HardLightProjectorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<HardLightProjectorBlockEntity> blockEntityType() {
        return ModBlockEntities.HARD_LIGHT_PROJECTOR.get();
    }

    /**
     * Buckets and other fluid containers fill or empty the tank instead of opening the GUI. Only the server knows what
     * the tank holds, so the client just swings and leaves it to the server.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HardLightProjectorBlockEntity projector
                && projector.useContainer(player, hand)) {
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Buttons, levers and the like attach to the whole cell. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}

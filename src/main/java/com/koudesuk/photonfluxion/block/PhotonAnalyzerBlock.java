package com.koudesuk.photonfluxion.block;

import java.util.Map;

import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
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
 * Photon Analyzer: a one-block terminal showing one Collision Chamber and every machine feeding it. Placed with its
 * screen (the model's north side) facing the player. Using it opens the full-screen view once it is linked; the
 * link comes from the Photon Analyzer item ({@link com.koudesuk.photonfluxion.item.PhotonAnalyzerItem}).
 */
public class PhotonAnalyzerBlock extends DirectionalMachineBlock<PhotonAnalyzerBlockEntity> {
    public static final MapCodec<PhotonAnalyzerBlock> CODEC = simpleCodec(PhotonAnalyzerBlock::new);
    /** The model; built with the screen to the north. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1.0, 0.0, 1.0, 4.0, 1.0, 15.0), // runners and chassis
            Block.box(12.0, 0.0, 1.0, 15.0, 1.0, 15.0),
            Block.boxZ(16.0, 1.0, 3.0, 1.0, 16.0),
            Block.boxZ(14.0, 3.0, 4.0, 1.0, 8.0), // deck and keys
            Block.boxZ(12.0, 4.0, 5.0, 2.0, 6.0),
            Block.boxZ(14.0, 4.0, 6.0, 6.0, 8.0), // screen, between its two cheeks
            Block.boxZ(12.0, 6.0, 14.0, 5.0, 8.0),
            Block.box(1.0, 6.0, 4.0, 2.0, 14.0, 8.0),
            Block.box(14.0, 6.0, 4.0, 15.0, 14.0, 8.0),
            Block.boxZ(14.0, 3.0, 14.0, 8.0, 16.0), // housing behind it, cover and spine
            Block.boxZ(14.0, 14.0, 15.0, 4.0, 16.0),
            Block.boxZ(10.0, 15.0, 16.0, 7.0, 15.0)));

    public PhotonAnalyzerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<PhotonAnalyzerBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<PhotonAnalyzerBlockEntity> blockEntityType() {
        return ModBlockEntities.PHOTON_ANALYZER.get();
    }

    /** The screen faces the player. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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

    /** Without a linked chamber there is nothing to show: say how to link one instead. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PhotonAnalyzerBlockEntity analyzer) {
            if (analyzer.link() == null) {
                player.sendOverlayMessage(analyzer.statusMessage().copy().withStyle(ChatFormatting.YELLOW));
            } else {
                analyzer.openMenu(player);
            }
        }
        return InteractionResult.SUCCESS;
    }
}

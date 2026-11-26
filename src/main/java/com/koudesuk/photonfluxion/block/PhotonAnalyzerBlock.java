package com.koudesuk.photonfluxion.block;

import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Photon Analyzer: a one-block terminal showing one Collision Chamber and every machine feeding it. Placed with its
 * screen (the model's north side) facing the player. Using it opens the full-screen view once it is linked; the
 * link comes from the Photon Analyzer item ({@link com.koudesuk.photonfluxion.item.PhotonAnalyzerItem}).
 */
public class PhotonAnalyzerBlock extends DirectionalMachineBlock<PhotonAnalyzerBlockEntity> {
    public static final MapCodec<PhotonAnalyzerBlock> CODEC = simpleCodec(PhotonAnalyzerBlock::new);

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

package com.koudesuk.photonfluxion.item;

import java.util.function.Consumer;

import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * The Photon Analyzer as an item. Used on a Collision Chamber it links to it (the item glints); placed, the analyzer
 * keeps that link. A linked item used on a placed analyzer hands its link over. Sneak-use places it like any block,
 * even against a chamber; sneak-use in the air clears the link.
 */
public class PhotonAnalyzerItem extends BlockItem {
    public PhotonAnalyzerItem(Block block, Properties properties) {
        super(block, properties);
    }

    /**
     * Whether using {@code stack} on {@code pos} links (a chamber) or hands a link over (a placed analyzer), so the
     * machine there lets the item act instead of opening its screen.
     */
    public static boolean linksAt(ItemStack stack, Level level, BlockPos pos) {
        if (!(stack.getItem() instanceof PhotonAnalyzerItem)) {
            return false;
        }
        return MachineBlockEntity.at(level, pos) instanceof CollisionChamberBlockEntity
                || stack.has(ModDataComponents.CHAMBER_LINK) && level.getBlockEntity(pos) instanceof PhotonAnalyzerBlockEntity;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ModDataComponents.CHAMBER_LINK) || super.isFoil(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        if (player == null || player.isSecondaryUseActive() || !linksAt(stack, level, pos)) {
            return super.useOn(context);
        }
        if (!level.isClientSide()) {
            if (MachineBlockEntity.at(level, pos) instanceof CollisionChamberBlockEntity chamber) {
                stack.set(ModDataComponents.CHAMBER_LINK, GlobalPos.of(level.dimension(), chamber.getBlockPos()));
                player.sendOverlayMessage(Component.translatable("photonfluxion.analyzer.bound", chamber.getBlockPos().toShortString()));
            } else if (level.getBlockEntity(pos) instanceof PhotonAnalyzerBlockEntity analyzer) {
                GlobalPos chamber = stack.get(ModDataComponents.CHAMBER_LINK);
                if (chamber != null && chamber.dimension().equals(level.dimension())) {
                    analyzer.setLink(chamber);
                    player.sendOverlayMessage(Component.translatable("photonfluxion.analyzer.linked", chamber.pos().toShortString()));
                } else {
                    player.sendSystemMessage(Component.translatable("photonfluxion.analyzer.other_dimension").withStyle(ChatFormatting.RED));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Sneak-use in the air clears the link. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || !stack.has(ModDataComponents.CHAMBER_LINK)) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide()) {
            stack.remove(ModDataComponents.CHAMBER_LINK);
            player.sendOverlayMessage(Component.translatable("photonfluxion.analyzer.cleared"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, builder, flag);
        String key = "block.photonfluxion.photon_analyzer.tooltip.";
        GlobalPos chamber = stack.get(ModDataComponents.CHAMBER_LINK);
        if (chamber != null) {
            builder.accept(Component.translatable(key + "linked", chamber.pos().toShortString()).withStyle(ChatFormatting.AQUA));
            builder.accept(Component.translatable(key + "place").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.translatable(key + "clear").withStyle(ChatFormatting.GRAY));
            return;
        }
        builder.accept(Component.translatable(key + "link").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "view").withStyle(ChatFormatting.GRAY));
    }
}

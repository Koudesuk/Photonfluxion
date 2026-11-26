package com.koudesuk.photonfluxion.item;

import java.util.function.Consumer;

import com.koudesuk.photonfluxion.Photonfluxion;

import guideme.GuidesCommon;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Opens the in-game guide (GuideME, the system AE2 uses). Pages: assets/photonfluxion/guides/photonfluxion/guide. */
public class GuideBookItem extends Item {
    public static final Identifier GUIDE_ID = Photonfluxion.id("guide");

    public GuideBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            GuidesCommon.openGuide(player, GUIDE_ID);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.photonfluxion.guide_book.tooltip").withStyle(ChatFormatting.GRAY));
    }
}

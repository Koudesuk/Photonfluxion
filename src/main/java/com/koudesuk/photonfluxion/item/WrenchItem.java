package com.koudesuk.photonfluxion.item;

import java.util.function.Consumer;

import com.koudesuk.photonfluxion.block.CollisionChamberPartBlock;
import com.koudesuk.photonfluxion.block.MachineBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;

/**
 * Plain item: the behaviour lives in the machines ({@code WrenchActions}), keyed on the {@code c:tools/wrench}
 * tag, so any mod's wrench works on Photonfluxion machines and this one works wherever that tag is honoured.
 */
public class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    /** Either hand; while held, the light sources feeding nearby collectors are shown. */
    public static boolean isHeldBy(Player player) {
        return player.getMainHandItem().getItem() instanceof WrenchItem
                || player.getOffhandItem().getItem() instanceof WrenchItem;
    }

    /**
     * While sneaking, vanilla/NeoForge skip the block's use handler unless the held item lets it through, so
     * without this the sneak-use (pick up) never reached the machine. Only Photonfluxion machines are let
     * through, so sneak-using the wrench on other blocks behaves as before.
     */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        Block block = level.getBlockState(pos).getBlock();
        return block instanceof MachineBlock<?> || block instanceof CollisionChamberPartBlock;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.photonfluxion.wrench.tooltip.rotate").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.photonfluxion.wrench.tooltip.dismantle").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.photonfluxion.wrench.tooltip.sources").withStyle(ChatFormatting.GRAY));
    }
}

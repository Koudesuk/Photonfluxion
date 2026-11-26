package com.koudesuk.photonfluxion.item;

import java.util.function.Consumer;

import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Photon beams are invisible; while this is held the server streams nearby beam paths to the holder.
 * <p>
 * Unbound: use on a Mirror binds it (the detector glints); use on another machine prints its diagnostics;
 * sneak-use on a Condenser or Mirror aims it along the line of sight.<br>
 * Bound: use on a block picks the beam source, sneak-use picks the target and aims the mirror (and a Condenser
 * source); sneak-use in the air clears the binding.
 */
public class PhotonDetectorItem extends Item {
    public PhotonDetectorItem(Properties properties) {
        super(properties);
    }

    public static boolean isHeldBy(Player player) {
        return player.getMainHandItem().getItem() instanceof PhotonDetectorItem
                || player.getOffhandItem().getItem() instanceof PhotonDetectorItem;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ModDataComponents.MIRROR_LINK) || super.isFoil(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        MirrorLink link = stack.get(ModDataComponents.MIRROR_LINK);
        if (link != null) {
            if (!level.isClientSide()) {
                useBound(level, player, stack, link, context.getClickedPos());
            }
            return InteractionResult.SUCCESS;
        }
        MachineBlockEntity machine = MachineBlockEntity.at(level, context.getClickedPos());
        if (machine == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (player.isSecondaryUseActive() && machine instanceof Aimable aimable) {
                aimable.aimAlong(player.getLookAngle());
                player.sendOverlayMessage(Component.translatable("photonfluxion.message.aimed", machine.getDisplayName()));
            } else if (machine instanceof MirrorBlockEntity mirror) {
                stack.set(ModDataComponents.MIRROR_LINK, MirrorLink.of(GlobalPos.of(level.dimension(), mirror.getBlockPos())));
                player.sendOverlayMessage(Component.translatable("photonfluxion.detector.bound", mirror.getBlockPos().toShortString()));
            } else {
                player.sendSystemMessage(machine.getDisplayName().copy().withStyle(ChatFormatting.AQUA));
                machine.diagnostics().forEach(player::sendSystemMessage);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void useBound(Level level, Player player, ItemStack stack, MirrorLink link, BlockPos clicked) {
        if (!link.mirror().dimension().equals(level.dimension())) {
            refuse(player, Component.translatable("photonfluxion.detector.error.other_dimension"));
            return;
        }
        if (!(level.getBlockEntity(link.mirror().pos()) instanceof MirrorBlockEntity mirror)) {
            stack.remove(ModDataComponents.MIRROR_LINK);
            refuse(player, Component.translatable("photonfluxion.detector.error.mirror_missing"));
            return;
        }
        try {
            if (!player.isSecondaryUseActive()) {
                if (clicked.equals(mirror.getBlockPos())) {
                    throw new MirrorAimer.Refused("self");
                }
                MirrorAimer.checkSource(level, clicked);
                stack.set(ModDataComponents.MIRROR_LINK, link.withSource(clicked));
                player.sendOverlayMessage(Component.translatable("photonfluxion.detector.source_set", MirrorAimer.name(level, clicked)));
            } else if (link.source().isEmpty()) {
                throw new MirrorAimer.Refused("no_source");
            } else {
                player.sendOverlayMessage(MirrorAimer.aim(level, mirror, link.source().get(), clicked).copy().withStyle(ChatFormatting.AQUA));
            }
        } catch (MirrorAimer.Refused refused) {
            refuse(player, refused.reason());
        }
    }

    private static void refuse(Player player, Component reason) {
        player.sendSystemMessage(reason.copy().withStyle(ChatFormatting.RED));
    }

    /** Sneak-use in the air clears the binding. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || !stack.has(ModDataComponents.MIRROR_LINK)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            stack.remove(ModDataComponents.MIRROR_LINK);
            player.sendOverlayMessage(Component.translatable("photonfluxion.detector.cleared"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        String key = "item.photonfluxion.photon_detector.tooltip.";
        MirrorLink link = stack.get(ModDataComponents.MIRROR_LINK);
        if (link != null) {
            builder.accept(Component.translatable(key + "bound", link.mirror().pos().toShortString()).withStyle(ChatFormatting.AQUA));
            builder.accept(link.source()
                    .map(source -> Component.translatable(key + "source", source.toShortString()))
                    .orElseGet(() -> Component.translatable(key + "source_none")).withStyle(ChatFormatting.AQUA));
            builder.accept(Component.translatable(key + "bound_usage").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.translatable(key + "clear").withStyle(ChatFormatting.GRAY));
            return;
        }
        builder.accept(Component.translatable(key + "view").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "inspect").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "bind").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "aim").withStyle(ChatFormatting.GRAY));
    }
}

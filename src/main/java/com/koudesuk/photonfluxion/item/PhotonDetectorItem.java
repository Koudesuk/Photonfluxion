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
 * Unbound: use on a machine prints its diagnostics. Sneak-use on a machine that turns binds it (the detector glints), and use
 * on any block then points it there; when several beams hit a bound Mirror, use on the source of one of them comes first.<br>
 * A Mirror can also be bound with a plain use: then use picks the beam source, sneak-use the target, and a source that can
 * turn is turned as well.
 * <p>
 * Aiming clears the binding. When it is refused the binding stays; sneak-use in the air clears it.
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
        return stack.has(ModDataComponents.DETECTOR_LINK) || super.isFoil(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        DetectorLink link = stack.get(ModDataComponents.DETECTOR_LINK);
        MachineBlockEntity machine = MachineBlockEntity.at(level, context.getClickedPos());
        if (link == null && machine == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // the last step for a Mirror with a source is a sneak-use too; everywhere else it binds
        boolean binds = player.isSecondaryUseActive() && machine instanceof Aimable && (link == null || link.direct());
        if (binds || link == null && machine instanceof MirrorBlockEntity) {
            stack.set(ModDataComponents.DETECTOR_LINK, DetectorLink.of(GlobalPos.of(level.dimension(), machine.getBlockPos()), binds));
            player.sendOverlayMessage(bound(level, machine, binds));
        } else if (link != null) {
            useBound(level, player, stack, link, BeamAimer.Target.of(context));
        } else {
            player.sendSystemMessage(machine.getDisplayName().copy().withStyle(ChatFormatting.AQUA));
            machine.diagnostics().forEach(player::sendSystemMessage);
        }
        return InteractionResult.SUCCESS;
    }

    /** Says what comes next. */
    private static Component bound(Level level, MachineBlockEntity machine, boolean direct) {
        if (!direct) {
            return Component.translatable("photonfluxion.detector.bound", machine.getBlockPos().toShortString());
        }
        int beams = machine instanceof MirrorBlockEntity mirror ? BeamAimer.arriving(level, mirror).size() : 0;
        return beams > 1 ? Component.translatable("photonfluxion.detector.bound_several", beams)
                : Component.translatable("photonfluxion.detector.bound_direct", BeamAimer.name(level, machine.getBlockPos()));
    }

    private static void useBound(Level level, Player player, ItemStack stack, DetectorLink link, BeamAimer.Target target) {
        BlockPos clicked = target.pos();
        BlockPos pos = link.machine().pos();
        if (!link.machine().dimension().equals(level.dimension())) {
            refuse(player, Component.translatable("photonfluxion.detector.error.other_dimension"));
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof Aimable machine) || !link.direct() && !(machine instanceof MirrorBlockEntity)) {
            stack.remove(ModDataComponents.DETECTOR_LINK);
            refuse(player, Component.translatable("photonfluxion.detector.error.machine_missing"));
            return;
        }
        try {
            if (picksSource(level, player, link, machine, clicked)) {
                if (clicked.equals(pos)) {
                    throw new BeamAimer.Refused("self");
                }
                BeamAimer.checkSource(level, clicked);
                stack.set(ModDataComponents.DETECTOR_LINK, link.withSource(clicked));
                player.sendOverlayMessage(Component.translatable(link.direct() ? "photonfluxion.detector.source_set_direct"
                        : "photonfluxion.detector.source_set", BeamAimer.name(level, clicked)));
                return;
            }
            Component done = machine instanceof MirrorBlockEntity mirror && !link.direct() ? aimBetween(level, mirror, link, target)
                    : BeamAimer.point(level, machine, link.source(), target);
            stack.remove(ModDataComponents.DETECTOR_LINK);
            player.sendOverlayMessage(done.copy().withStyle(ChatFormatting.AQUA));
        } catch (BeamAimer.Refused refused) {
            refuse(player, refused.reason());
        }
    }

    /** Whether this use says where the beam comes from, and not where it is to go: no beam is to go back to its source. */
    private static boolean picksSource(Level level, Player player, DetectorLink link, Aimable machine, BlockPos clicked) {
        if (!link.direct()) {
            return !player.isSecondaryUseActive();
        }
        return machine instanceof MirrorBlockEntity mirror && BeamAimer.arriving(level, mirror).containsKey(clicked);
    }

    private static Component aimBetween(Level level, MirrorBlockEntity mirror, DetectorLink link, BeamAimer.Target target) throws BeamAimer.Refused {
        if (link.source().isEmpty()) {
            throw new BeamAimer.Refused("no_source");
        }
        return BeamAimer.aim(level, mirror, link.source().get(), target);
    }

    private static void refuse(Player player, Component reason) {
        player.sendSystemMessage(reason.copy().withStyle(ChatFormatting.RED));
    }

    /** Sneak-use in the air clears the binding. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || !stack.has(ModDataComponents.DETECTOR_LINK)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            stack.remove(ModDataComponents.DETECTOR_LINK);
            player.sendOverlayMessage(Component.translatable("photonfluxion.detector.cleared"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        String key = "item.photonfluxion.photon_detector.tooltip.";
        DetectorLink link = stack.get(ModDataComponents.DETECTOR_LINK);
        if (link != null) {
            builder.accept(Component.translatable(key + "bound", link.machine().pos().toShortString()).withStyle(ChatFormatting.AQUA));
            if (link.source().isPresent() || !link.direct()) {
                builder.accept(link.source()
                        .map(source -> Component.translatable(key + "source", source.toShortString()))
                        .orElseGet(() -> Component.translatable(key + "source_none")).withStyle(ChatFormatting.AQUA));
            }
            builder.accept(Component.translatable(key + (link.direct() ? "direct_usage" : "bound_usage")).withStyle(ChatFormatting.GRAY));
            builder.accept(Component.translatable(key + "clear").withStyle(ChatFormatting.GRAY));
            return;
        }
        builder.accept(Component.translatable(key + "view").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "inspect").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "bind").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "aim").withStyle(ChatFormatting.GRAY));
    }
}

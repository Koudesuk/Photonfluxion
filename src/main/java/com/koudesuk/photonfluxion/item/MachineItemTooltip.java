package com.koudesuk.photonfluxion.item;

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.config.PhotonConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

/**
 * Tooltip of a machine item that carries block entity data (picked up with a wrench, or a creative pick-block
 * with data): hold Shift to see what the machine keeps once placed again. The data is loaded into a throw-away
 * block entity, so the tooltip shows exactly what the machine's own load code reads, worded like the Detector.
 */
public final class MachineItemTooltip {
    public static void register(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, MachineItemTooltip::append);
    }

    private static void append(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, @Nullable Player player,
            TooltipFlag flag, Consumer<Component> builder) {
        if (!display.shows(DataComponents.BLOCK_ENTITY_DATA)) {
            return;
        }
        MachineBlockEntity machine = storedMachine(stack, context);
        // a machine that keeps nothing worth listing (the Photon Analyzer) gets no hint either
        List<Component> contents = machine == null ? List.of() : machine.storedContents();
        if (contents.isEmpty()) {
            return;
        }
        if (!flag.hasShiftDown() && !flag.shouldDisplayAllInformation()) {
            builder.accept(Component.translatable("photonfluxion.tooltip.hold_shift").withStyle(ChatFormatting.GRAY));
            return;
        }
        for (Component line : contents) {
            builder.accept(line.copy().withStyle(ChatFormatting.GRAY));
        }
    }

    /** The machine the stack would place, with its stored data loaded; null for anything else. */
    private static @Nullable MachineBlockEntity storedMachine(ItemStack stack, Item.TooltipContext context) {
        TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        HolderLookup.Provider registries = context.registries();
        // capacities come from the server config, which is only readable while a world is loaded
        if (data == null || registries == null || !PhotonConfig.SPEC.isLoaded()
                || !(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof MachineBlock<?>)) {
            return null;
        }
        BlockState state = item.getBlock().defaultBlockState();
        if (!data.type().isValid(state) || !(data.type().create(BlockPos.ZERO, state) instanceof MachineBlockEntity machine)) {
            return null;
        }
        machine.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, data.copyTagWithoutId()));
        return machine;
    }

    private MachineItemTooltip() {}
}

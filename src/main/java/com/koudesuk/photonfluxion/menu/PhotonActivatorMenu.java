package com.koudesuk.photonfluxion.menu;

import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModMenus;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/**
 * Photon Activator menu: 9 ingredient slots, 9 result slots (take only), the player inventory, the machine values
 * ({@link PackedIntData}, layout on {@link PhotonActivatorBlockEntity}) and the face buttons through the vanilla
 * {@code clickMenuButton} round trip.
 */
public class PhotonActivatorMenu extends AbstractContainerMenu {
    public static final int INGREDIENTS_X = 8, RESULTS_X = 98, SLOTS_Y = 26, INVENTORY_X = 8, INVENTORY_Y = 126;
    private static final int SLOT = 18;
    private static final int MACHINE_SLOTS = 2 * PhotonActivatorBlockEntity.SLOTS;
    private static final int INVENTORY_END = MACHINE_SLOTS + 36;

    private final BlockPos pos;
    private final PackedIntData data;
    private final @Nullable PhotonActivatorBlockEntity machine;

    /** Server side. */
    public PhotonActivatorMenu(int containerId, Inventory inventory, PhotonActivatorBlockEntity machine) {
        this(containerId, inventory, machine.getBlockPos(), machine.ingredients(), machine.results(),
                PackedIntData.server(MachineKind.ACTIVATOR.valueCount(), machine::menuValue), machine);
    }

    private PhotonActivatorMenu(int containerId, Inventory inventory, BlockPos pos, ItemStacksResourceHandler ingredients,
            ItemStacksResourceHandler results, PackedIntData data, @Nullable PhotonActivatorBlockEntity machine) {
        super(ModMenus.PHOTON_ACTIVATOR.get(), containerId);
        this.pos = pos;
        this.data = data;
        this.machine = machine;
        grid(ingredients, INGREDIENTS_X, PhotonActivatorMenu::isIngredient);
        grid(results, RESULTS_X, stack -> false);
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        addDataSlots(data);
    }

    /** Client side, from the open-menu payload written by {@code MachineBlockEntity#openMenu} (position, kind). */
    public static PhotonActivatorMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        buf.readVarInt();
        return new PhotonActivatorMenu(containerId, inventory, pos,
                new ItemStacksResourceHandler(PhotonActivatorBlockEntity.SLOTS), new ItemStacksResourceHandler(PhotonActivatorBlockEntity.SLOTS),
                PackedIntData.client(MachineKind.ACTIVATOR.valueCount()), null);
    }

    /** Plain Inactive Photonium Ingots, the only ones the activator takes. */
    private static boolean isIngredient(ItemStack stack) {
        return stack.is(ModItems.INACTIVE_PHOTONIUM_INGOT.get()) && stack.isComponentsPatchEmpty();
    }

    /**
     * A 3x3 grid. What may be placed is decided here, the same on both sides (the client's handlers are plain
     * copies that would take anything); results can only be taken.
     */
    private void grid(ItemStacksResourceHandler handler, int x, Predicate<ItemStack> accepts) {
        for (int i = 0; i < PhotonActivatorBlockEntity.SLOTS; i++) {
            addSlot(new ResourceHandlerSlot(handler, handler::set, i, x + i % 3 * SLOT, SLOTS_Y + i / 3 * SLOT) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return accepts.test(stack);
                }
            });
        }
    }

    public BlockPos pos() {
        return pos;
    }

    public int value(int index) {
        return data.value(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        return machine != null && machine.handleMenuButton(buttonId);
    }

    /** Shift-click: machine slots to the inventory; Inactive Photonium Ingots from the inventory to the ingredients. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack moved = stack.copy();
        boolean done;
        if (slotIndex < MACHINE_SLOTS) {
            done = moveItemStackTo(stack, MACHINE_SLOTS, INVENTORY_END, true);
        } else if (isIngredient(stack)) {
            done = moveItemStackTo(stack, 0, PhotonActivatorBlockEntity.SLOTS, false);
        } else if (slotIndex < INVENTORY_END - 9) {
            done = moveItemStackTo(stack, INVENTORY_END - 9, INVENTORY_END, false);
        } else {
            done = moveItemStackTo(stack, MACHINE_SLOTS, INVENTORY_END - 9, false);
        }
        if (!done) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == moved.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return moved;
    }

    @Override
    public boolean stillValid(Player player) {
        return machine == null || (!machine.isRemoved() && player.isWithinBlockInteractionRange(pos, 4.0));
    }
}

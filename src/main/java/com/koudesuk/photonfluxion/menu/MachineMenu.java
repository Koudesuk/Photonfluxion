package com.koudesuk.photonfluxion.menu;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.registry.ModMenus;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Slot-less status/control menu shared by all machines. Values are synced through data slots; buttons use the
 * vanilla {@code clickMenuButton} round trip, so no custom packets are needed.
 */
public class MachineMenu extends AbstractContainerMenu implements MenuValues {
    private final BlockPos pos;
    private final MachineKind kind;
    private final PackedIntData data;
    private final @Nullable MachineBlockEntity machine;

    /** Server side. */
    public MachineMenu(int containerId, MachineBlockEntity machine) {
        super(ModMenus.MACHINE.get(), containerId);
        this.pos = machine.getBlockPos();
        this.kind = machine.kind();
        this.machine = machine;
        this.data = PackedIntData.server(kind.valueCount(), machine::menuValue);
        addDataSlots(data);
    }

    private MachineMenu(int containerId, BlockPos pos, MachineKind kind) {
        super(ModMenus.MACHINE.get(), containerId);
        this.pos = pos;
        this.kind = kind;
        this.machine = null;
        this.data = PackedIntData.client(kind.valueCount());
        addDataSlots(data);
    }

    /** Client side, created from the open-menu payload written by {@link MachineBlockEntity#openMenu}. */
    public static MachineMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        MachineKind kind = MachineKind.values()[buf.readVarInt()];
        return new MachineMenu(containerId, pos, kind);
    }

    public MachineKind kind() {
        return kind;
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public int value(int index) {
        return data.value(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        return machine != null && machine.handleMenuButton(buttonId);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return machine == null || (!machine.isRemoved() && player.isWithinBlockInteractionRange(pos, 4.0));
    }
}

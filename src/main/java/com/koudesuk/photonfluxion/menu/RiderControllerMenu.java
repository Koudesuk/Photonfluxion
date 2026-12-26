package com.koudesuk.photonfluxion.menu;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.RiderControllerBlockEntity;
import com.koudesuk.photonfluxion.network.RiderOrderPayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.registry.ModMenus;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Photon Rider Controller menu: no slots, and the list of stations comes as a {@link RiderStationsPayload} whenever it changed. */
public class RiderControllerMenu extends AbstractContainerMenu {
    private static final int SYNC_INTERVAL = 10;

    private final BlockPos pos;
    private final @Nullable RiderControllerBlockEntity controller;
    private final @Nullable ServerPlayer player;
    private @Nullable RiderStationsPayload shown;
    private long nextSync;

    /** Server side. */
    public RiderControllerMenu(int containerId, Inventory inventory, RiderControllerBlockEntity controller) {
        super(ModMenus.RIDER_CONTROLLER.get(), containerId);
        this.pos = controller.getBlockPos();
        this.controller = controller;
        this.player = inventory.player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    private RiderControllerMenu(int containerId, BlockPos pos) {
        super(ModMenus.RIDER_CONTROLLER.get(), containerId);
        this.pos = pos;
        this.controller = null;
        this.player = null;
    }

    /** Client side, from the open-menu payload written by {@link MachineBlockEntity#openMenu} (position, kind). */
    public static RiderControllerMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        buf.readVarInt();
        return new RiderControllerMenu(containerId, pos);
    }

    /** Server: called every tick while the menu is open. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (controller == null || player == null || !(controller.getLevel() instanceof ServerLevel level) || level.getGameTime() < nextSync) {
            return;
        }
        nextSync = level.getGameTime() + SYNC_INTERVAL;
        RiderStationsPayload now = controller.stations(level, containerId);
        if (!now.equals(shown)) {
            shown = now;
            PacketDistributor.sendToPlayer(player, now);
        }
    }

    /** Server: what the player set or pressed. */
    public void order(RiderOrderPayload order) {
        if (controller == null || !(controller.getLevel() instanceof ServerLevel level)) {
            return;
        }
        controller.set(order.name(), order.destination().orElse(null));
        nextSync = 0L;
        if (order.depart()) {
            controller.depart(level);
        }
    }

    /** Server: the order the player gave the stations. The answer always goes out, also when it is the old order again. */
    public void arrange(List<BlockPos> stations) {
        if (controller != null && controller.getLevel() instanceof ServerLevel level) {
            controller.arrange(level, stations);
            shown = null;
            nextSync = 0L;
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return controller == null || (!controller.isRemoved() && player.isWithinBlockInteractionRange(pos, 4.0));
    }
}

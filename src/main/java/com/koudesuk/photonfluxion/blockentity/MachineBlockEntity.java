package com.koudesuk.photonfluxion.blockentity;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.menu.MachineMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Common machine plumbing: status code, menu values, diagnostics, ACTIVE blockstate and client sync.
 * All gameplay runs in {@link #serverTick}; clients only render and display.
 */
public abstract class MachineBlockEntity extends BlockEntity implements MenuProvider {
    protected MachineStatus status = MachineStatus.IDLE;
    /** Player who placed the machine; claim protection mods are asked on their behalf. Null in old saves. */
    private @Nullable UUID owner;
    /** Last comparator reading neighbours were told about (not saved: the first update after loading re-sends it). */
    private int lastComparatorSignal;

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract MachineKind kind();

    /** Value {@code index} of the menu layout declared by the machine (constants on each subclass). */
    public abstract int menuValue(int index);

    public abstract void serverTick(ServerLevel level);

    /** Lines printed by the Photon Detector. */
    public abstract List<Component> diagnostics();

    /** What a wrench pick-up keeps (settings, stored energy); listed on the item's Shift tooltip. */
    public abstract List<Component> storedContents();

    public boolean handleMenuButton(int id) {
        return false;
    }

    public MachineStatus status() {
        return status;
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    /** The machine at {@code pos}; chamber parts resolve to their controller. */
    public static @Nullable MachineBlockEntity at(Level level, BlockPos pos) {
        return level.getBlockEntity(ChamberStructure.resolve(level, pos)) instanceof MachineBlockEntity machine ? machine : null;
    }

    public void openMenu(Player player) {
        player.openMenu(this, buf -> {
            buf.writeBlockPos(worldPosition);
            buf.writeVarInt(kind().ordinal());
        });
    }

    /**
     * Switches the animated (operation) textures; callers throttle this to avoid chunk remesh spam. Comparators are
     * told about a changed reading on the same cadence.
     */
    protected final void updateActive(boolean active) {
        BlockState state = getBlockState();
        if (level != null && state.getValue(MachineBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        updateComparators();
    }

    /**
     * Comparator reading 0-15. Only machines whose block reports an analog output ({@link MachineBlock#hasComparatorOutput})
     * are ever asked; the others keep 0, so they never notify anything.
     */
    public int comparatorSignal() {
        return 0;
    }

    /** Every cell a comparator can read this machine from (the chamber answers from all 27). */
    protected Iterable<BlockPos> comparatorCells() {
        return List.of(worldPosition);
    }

    /** Notifies neighbouring comparators only when the reading actually changed. */
    private void updateComparators() {
        int signal = comparatorSignal();
        if (level == null || signal == lastComparatorSignal) {
            return;
        }
        lastComparatorSignal = signal;
        for (BlockPos cell : comparatorCells()) {
            level.updateNeighbourForOutputSignal(cell, level.getBlockState(cell).getBlock());
        }
    }

    /** Saves and pushes the block entity data to watching clients (used for renderer-visible angles). */
    protected final void syncToClient() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    protected static Component line(String key, Object... args) {
        return Component.translatable("photonfluxion.diag." + key, args);
    }

    protected static String tenths(int valueTimesTen) {
        return String.format(java.util.Locale.ROOT, "%.1f", valueTimesTen / 10.0);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MachineMenu(containerId, this);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}

package com.koudesuk.photonfluxion.menu;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.analyzer.AnalyzerNetwork;
import com.koudesuk.photonfluxion.analyzer.MachineSettings;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.registry.ModMenus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Slot-less menu behind the Photon Analyzer screen. While it is open the server sends the system snapshot every
 * {@code analyzerSyncInterval} ticks, and right after every change.
 * <p>
 * Adjusting a machine is a preview: the screen works the new settings out itself and sends them here, the view shows
 * the machine and the beams that way, and the world stays as it is. Only Save puts the settings on the machine;
 * Discard, turning to another tab or closing the screen drops them.
 */
public class PhotonAnalyzerMenu extends AbstractContainerMenu {
    /** Screen-side action id of the wrench turn, next to the machine's own button ids. */
    public static final int TURN = -1;
    public static final int PREVIEW = 0, SAVE = 1, DISCARD = 2;
    /** Ticks after a save before the next snapshot: beams retrace within the retrace interval (default 2). */
    private static final int SAVE_DELAY = 3;

    private final BlockPos pos;
    private final @Nullable PhotonAnalyzerBlockEntity analyzer;
    private final @Nullable ServerPlayer player;
    private Set<GlobalPos> machines = Set.of();
    /** The root of the tab the player looks at; null for the chamber's own. */
    private @Nullable GlobalPos tab;
    private AnalyzerNetwork.@Nullable Preview preview;
    private long nextSync;

    /** Server side. */
    public PhotonAnalyzerMenu(int containerId, Inventory inventory, PhotonAnalyzerBlockEntity analyzer) {
        super(ModMenus.PHOTON_ANALYZER.get(), containerId);
        this.pos = analyzer.getBlockPos();
        this.analyzer = analyzer;
        this.player = inventory.player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    private PhotonAnalyzerMenu(int containerId, BlockPos pos) {
        super(ModMenus.PHOTON_ANALYZER.get(), containerId);
        this.pos = pos;
        this.analyzer = null;
        this.player = null;
    }

    /** Client side, from the open-menu payload written by {@link MachineBlockEntity#openMenu} (position, kind). */
    public static PhotonAnalyzerMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        buf.readVarInt();
        return new PhotonAnalyzerMenu(containerId, pos);
    }

    public BlockPos pos() {
        return pos;
    }

    /** Server: sends the snapshot when it is due (called every tick while the menu is open). */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (analyzer == null || player == null || !(analyzer.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long time = level.getGameTime();
        if (time < nextSync) {
            return;
        }
        nextSync = time + PhotonConfig.ANALYZER_SYNC_INTERVAL.getAsInt();
        AnalyzerNetwork.Result result = AnalyzerNetwork.collect(level, player, containerId, analyzer, tab, preview);
        machines = result.machines();
        PacketDistributor.sendToPlayer(player, result.payload());
    }

    /** Server: shows the tab with that root from the next tick on; without such a tab, the chamber's. */
    public void open(GlobalPos root) {
        tab = root;
        preview = null;
        nextSync = 0L;
    }

    /** Server: one edit from the screen (see {@link com.koudesuk.photonfluxion.network.AnalyzerActionPayload}). */
    public void act(ServerPlayer actor, GlobalPos target, int op, MachineSettings settings) {
        if (analyzer == null || !(analyzer.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long time = level.getGameTime();
        if (op == DISCARD) {
            preview = null;
            nextSync = time;
            return;
        }
        BlockPos machinePos = target.pos();
        ServerLevel there = level.getServer().getLevel(target.dimension());
        if (there == null || !machines.contains(target) || !there.isLoaded(machinePos) || !AnalyzerNetwork.mayEdit(there, actor, machinePos)
                || !(there.getBlockEntity(machinePos) instanceof MachineBlockEntity machine) || !settings.fits(machine.getBlockState())) {
            return;
        }
        if (op == PREVIEW) {
            preview = new AnalyzerNetwork.Preview(target, settings);
            nextSync = time;
        } else if (op == SAVE) {
            settings.apply(there, machinePos);
            preview = null;
            nextSync = time + SAVE_DELAY;
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        preview = null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return analyzer == null || (!analyzer.isRemoved() && player.isWithinBlockInteractionRange(pos, 4.0));
    }
}

package com.koudesuk.photonfluxion.blockentity;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.menu.PhotonAnalyzerMenu;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Photon Analyzer terminal. Remembers the Collision Chamber it analyzes and samples that chamber's FE/t every tick,
 * so the screen can show how steady the generation is. It uses no energy; its screen animates while the chamber
 * is there. Everything else the view shows is collected when a player has it open ({@link PhotonAnalyzerMenu}).
 */
public class PhotonAnalyzerBlockEntity extends MachineBlockEntity {
    public static final int STATUS = 0, LINKED = 1;
    private static final String LINK_KEY = "chamber";
    private static final String MEMBERS_KEY = "members";

    private @Nullable GlobalPos link;
    /**
     * Every machine that has been part of the linked chamber's system. The view keeps showing them even when their
     * beam no longer reaches the system (so a machine turned the wrong way can be picked and turned back); a machine
     * is only forgotten when it is gone.
     */
    private final Set<BlockPos> members = new LinkedHashSet<>();
    /** FE/t of the chamber over the last stability window, a ring buffer. */
    private int[] samples = new int[0];
    private int sampleCount;
    private int sampleHead;

    public PhotonAnalyzerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_ANALYZER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.ANALYZER;
    }

    public @Nullable GlobalPos link() {
        return link;
    }

    public void setLink(GlobalPos chamber) {
        if (!chamber.equals(link)) {
            members.clear();
        }
        link = chamber;
        sampleCount = 0;
        sampleHead = 0;
        setChanged();
    }

    public Set<BlockPos> members() {
        return Collections.unmodifiableSet(members);
    }

    /** Remembers the machines found in the system (up to the analyzer's machine limit). */
    public void remember(Collection<BlockPos> machines) {
        int limit = PhotonConfig.ANALYZER_MAX_MACHINES.getAsInt();
        boolean changed = false;
        for (BlockPos pos : machines) {
            if (members.size() >= limit) {
                break;
            }
            changed |= members.add(pos.immutable());
        }
        if (changed) {
            setChanged();
        }
    }

    /** Forgets machines that are gone. */
    public void forget(Collection<BlockPos> gone) {
        if (members.removeAll(gone)) {
            setChanged();
        }
    }

    /** The linked chamber, when it is in this dimension, loaded and still there. */
    public @Nullable CollisionChamberBlockEntity chamber() {
        if (link == null || level == null || !link.dimension().equals(level.dimension()) || !level.isLoaded(link.pos())) {
            return null;
        }
        return level.getBlockEntity(link.pos()) instanceof CollisionChamberBlockEntity chamber ? chamber : null;
    }

    @Override
    public void serverTick(ServerLevel level) {
        CollisionChamberBlockEntity chamber = chamber();
        status = link == null ? MachineStatus.NOT_LINKED : chamber == null ? MachineStatus.CHAMBER_MISSING : MachineStatus.ANALYZING;
        if (chamber != null) {
            sample(chamber.menuValue(CollisionChamberBlockEntity.GENERATED));
        } else {
            sampleCount = 0;
        }
        if (level.getGameTime() % 10 == 0) {
            updateActive(status == MachineStatus.ANALYZING);
        }
    }

    private void sample(int generated) {
        int window = PhotonConfig.ANALYZER_STABILITY_WINDOW.getAsInt() * 20;
        if (samples.length != window) {
            samples = new int[window];
            sampleCount = 0;
            sampleHead = 0;
        }
        samples[sampleHead] = generated;
        sampleHead = (sampleHead + 1) % window;
        sampleCount = Math.min(sampleCount + 1, window);
    }

    /** Average FE/t over the window (0 without samples). */
    public double averageGeneration() {
        if (sampleCount == 0) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < sampleCount; i++) {
            sum += samples[i];
        }
        return sum / sampleCount;
    }

    /**
     * How steady the generation is, 0..1000: one minus the relative spread (standard deviation over the average) of
     * the FE/t samples. -1 while the window holds no generation at all.
     */
    public int stabilityPermille() {
        double mean = averageGeneration();
        if (mean <= 0.0) {
            return -1;
        }
        double variance = 0.0;
        for (int i = 0; i < sampleCount; i++) {
            double d = samples[i] - mean;
            variance += d * d;
        }
        double spread = Math.sqrt(variance / sampleCount) / mean;
        return (int) Math.round(Math.clamp(1.0 - spread, 0.0, 1.0) * 1000.0);
    }

    /** Why the analyzer cannot show anything, or that it is ready (overlay message on use). */
    public Component statusMessage() {
        if (link == null) {
            return Component.translatable("photonfluxion.analyzer.not_linked");
        }
        if (level != null && !link.dimension().equals(level.dimension())) {
            return Component.translatable("photonfluxion.analyzer.other_dimension");
        }
        return chamber() == null
                ? Component.translatable("photonfluxion.analyzer.chamber_missing", link.pos().toShortString())
                : Component.translatable("photonfluxion.analyzer.linked", link.pos().toShortString());
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case LINKED -> link != null ? 1 : 0;
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        int stability = stabilityPermille();
        return List.of(
                line("status", status.component()),
                linkLine(),
                line("analyzer_stability", stability < 0 ? "-" : String.format(Locale.ROOT, "%.1f%%", stability / 10.0)));
    }

    /** Nothing: the link travels as an item component, and the item's own tooltip shows it. */
    @Override
    public List<Component> storedContents() {
        return List.of();
    }

    private Component linkLine() {
        return link == null ? line("analyzer_link_none") : line("analyzer_link", link.pos().toShortString());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PhotonAnalyzerMenu(containerId, inventory, this);
    }

    // ---- the link travels as an item component (placement, wrench pick-up, pick-block) ------------------------

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        GlobalPos chamber = components.get(ModDataComponents.CHAMBER_LINK.get());
        if (chamber != null) {
            link = chamber;
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (link != null) {
            components.set(ModDataComponents.CHAMBER_LINK.get(), link);
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard(LINK_KEY);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        link = input.read(LINK_KEY, GlobalPos.CODEC).orElse(null);
        members.clear();
        input.read(MEMBERS_KEY, BlockPos.CODEC.listOf()).ifPresent(members::addAll);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(LINK_KEY, GlobalPos.CODEC, link);
        output.store(MEMBERS_KEY, BlockPos.CODEC.listOf(), List.copyOf(members));
    }
}

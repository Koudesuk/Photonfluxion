package com.koudesuk.photonfluxion.datagen;

import java.util.Set;

import com.koudesuk.photonfluxion.registry.ModBlocks;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;

/** Machines drop themselves; the parts of the larger ones have no loot table (the controller drops the item). */
public class ModBlockLootProvider extends BlockLootSubProvider {
    public ModBlockLootProvider(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        dropSelf(ModBlocks.PHOTON_COLLECTOR.get());
        dropSelf(ModBlocks.PHOTON_CONDENSER.get());
        dropSelf(ModBlocks.MIRROR.get());
        dropSelf(ModBlocks.ENTANGLED_MIRROR.get());
        dropSelf(ModBlocks.COLLISION_CHAMBER.get());
        dropSelf(ModBlocks.PHOTON_ACTIVATOR.get());
        dropSelf(ModBlocks.PHOTON_ANALYZER.get());
        dropSelf(ModBlocks.PHOTON_LIQUEFIER.get());
        dropSelf(ModBlocks.PHOTON_RELEASER.get());
        dropSelf(ModBlocks.OPTICAL_SHUTTER.get());
        dropSelf(ModBlocks.HARD_LIGHT_PROJECTOR.get());
        dropSelf(ModBlocks.PHOTON_RIDER.get());
        dropSelf(ModBlocks.RIDER_CONTROLLER.get());
        dropSelf(ModBlocks.PHOTONIUM_BLOCK.get());
        // unlike vanilla glass: no Silk Touch needed
        dropSelf(ModBlocks.OPTICAL_GLASS.get());
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().<Block>map(holder -> holder.get()).toList();
    }
}

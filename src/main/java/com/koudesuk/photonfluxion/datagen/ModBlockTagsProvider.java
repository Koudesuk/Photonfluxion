package com.koudesuk.photonfluxion.datagen;

import java.util.concurrent.CompletableFuture;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;

public class ModBlockTagsProvider extends BlockTagsProvider {
    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, Photonfluxion.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(
                ModBlocks.PHOTON_COLLECTOR.get(),
                ModBlocks.PHOTON_CONDENSER.get(),
                ModBlocks.MIRROR.get(),
                ModBlocks.ENTANGLED_MIRROR.get(),
                ModBlocks.COLLISION_CHAMBER.get(),
                ModBlocks.COLLISION_CHAMBER_PART.get(),
                ModBlocks.PHOTON_ACTIVATOR.get(),
                ModBlocks.PHOTON_ANALYZER.get(),
                ModBlocks.PHOTON_LIQUEFIER.get(),
                ModBlocks.PHOTON_RELEASER.get(),
                ModBlocks.OPTICAL_SHUTTER.get(),
                ModBlocks.HARD_LIGHT_PROJECTOR.get(),
                ModBlocks.PHOTON_RIDER.get(),
                ModBlocks.PHOTON_RIDER_PART.get(),
                ModBlocks.RIDER_CONTROLLER.get(),
                ModBlocks.PHOTONIUM_BLOCK.get());
        // Photonium Block: iron-block tier, beacon base, convention storage block
        tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.PHOTONIUM_BLOCK.get());
        tag(BlockTags.BEACON_BASE_BLOCKS).add(ModBlocks.PHOTONIUM_BLOCK.get());
        tag(ModTags.PHOTONIUM_STORAGE_BLOCKS).add(ModBlocks.PHOTONIUM_BLOCK.get());
        tag(Tags.Blocks.STORAGE_BLOCKS).addTag(ModTags.PHOTONIUM_STORAGE_BLOCKS);
        // beams pass through Optical Glass; modpacks / datapacks may add more. Optical Glass is deliberately in no
        // c:glass_blocks tag, so recipes taking "any glass" (ours included) never eat it
        tag(ModTags.BEAM_TRANSPARENT).add(ModBlocks.OPTICAL_GLASS.get());
        // Liquid Photon is made of photons, and hard light of Liquid Photon: gathering their glow would create them for free.
        // Modpacks / datapacks may add more
        tag(ModTags.LIGHT_SOURCE_BLACKLIST).add(ModBlocks.LIQUID_PHOTON.get(), ModBlocks.HARD_LIGHT.get());
    }
}

package com.koudesuk.photonfluxion.datagen;

import java.util.concurrent.CompletableFuture;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ItemTagsProvider;

/** Convention item tags: {@code c:tools/wrench} (our machines react to it) and the Photonium materials. */
public class ModItemTagsProvider extends ItemTagsProvider {
    public ModItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, Photonfluxion.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        tag(Tags.Items.TOOLS_WRENCH).add(ModItems.WRENCH.get());
        tag(ModTags.PHOTONIUM_INGOTS).add(ModItems.PHOTONIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(ModTags.PHOTONIUM_INGOTS);
        tag(ModTags.PHOTONIUM_STORAGE_BLOCK_ITEMS).add(ModItems.PHOTONIUM_BLOCK.get());
        tag(Tags.Items.STORAGE_BLOCKS).addTag(ModTags.PHOTONIUM_STORAGE_BLOCK_ITEMS);
    }
}

package com.koudesuk.photonfluxion.datagen;

import java.util.concurrent.CompletableFuture;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.registry.ModDamageTypes;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.KeyTagProvider;
import net.minecraft.world.damagesource.DamageType;

/**
 * Damage type tags. Extends {@link KeyTagProvider} directly: vanilla's DamageTypeTagsProvider would also
 * regenerate every vanilla tag into our output.
 */
public class ModDamageTypeTagsProvider extends KeyTagProvider<DamageType> {
    public ModDamageTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, Registries.DAMAGE_TYPE, lookupProvider, Photonfluxion.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        tag(ModTags.PHOTON_BEAM_DAMAGE).add(ModDamageTypes.PHOTON_BEAM);
    }
}

package com.koudesuk.photonfluxion.datagen;

import java.util.List;
import java.util.Set;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.registry.ModDamageTypes;

import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.advancements.AdvancementProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * {@code runData} (client data run): blockstates, models, sounds, loot, tags, recipes, advancements and the damage type.
 * Translations are NOT generated: they live in assets/photonfluxion/lang/<language>.json, one file per language.
 */
@EventBusSubscriber(modid = Photonfluxion.MODID, value = Dist.CLIENT)
public final class DataGenerators {
    @SubscribeEvent
    static void gather(GatherDataEvent.Client event) {
        // registered first so the providers below see the damage type in their lookup
        event.createDatapackRegistryObjects(new RegistrySetBuilder().add(Registries.DAMAGE_TYPE, ModDamageTypes::bootstrap));

        event.createProvider(ModModelProvider::new);
        event.createProvider(ModSoundsProvider::new);
        event.createProvider(ModBlockTagsProvider::new);
        event.createProvider(ModItemTagsProvider::new);
        event.createProvider(ModDamageTypeTagsProvider::new);
        event.createProvider((output, lookup) -> new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(ModBlockLootProvider::new, LootContextParamSets.BLOCK)), lookup));
        event.createProvider(ModRecipeProvider.Runner::new);
        event.createProvider((output, lookup) -> new AdvancementProvider(output, lookup, List.of(new ModAdvancements())));
    }

    private DataGenerators() {}
}

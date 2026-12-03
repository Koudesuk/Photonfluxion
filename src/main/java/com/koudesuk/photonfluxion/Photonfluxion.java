package com.koudesuk.photonfluxion;

import org.slf4j.Logger;

import com.koudesuk.photonfluxion.beam.BeamCrossings;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.gametest.PhotonGameTests;
import com.koudesuk.photonfluxion.item.MachineItemTooltip;
import com.koudesuk.photonfluxion.network.BeamSync;
import com.koudesuk.photonfluxion.network.LightLinkSync;
import com.koudesuk.photonfluxion.network.ModPayloads;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModCapabilities;
import com.koudesuk.photonfluxion.registry.ModCreativeTabs;
import com.koudesuk.photonfluxion.registry.ModDataComponents;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModMenus;
import com.koudesuk.photonfluxion.registry.ModRecipes;
import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.registry.ModTriggers;
import com.mojang.logging.LogUtils;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(Photonfluxion.MODID)
public class Photonfluxion {
    public static final String MODID = "photonfluxion";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Photonfluxion(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModTriggers.TRIGGERS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModRecipes.TYPES.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        PhotonGameTests.FUNCTIONS.register(modBus);

        modBus.addListener(ModCapabilities::register);
        modBus.addListener(ModPayloads::register);
        modBus.addListener(MachineItemTooltip::register);
        modBus.addListener(PhotonGameTests::registerTests);
        NeoForge.EVENT_BUS.addListener(BeamCrossings::onLevelTick);
        NeoForge.EVENT_BUS.addListener(BeamSync::onLevelTick);
        NeoForge.EVENT_BUS.addListener(LightLinkSync::onLevelTick);
        NeoForge.EVENT_BUS.addListener(ActivationRecipes::onDatapackSync);

        container.registerConfig(ModConfig.Type.SERVER, PhotonConfig.SPEC);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}

package com.koudesuk.photonfluxion;

import com.koudesuk.photonfluxion.client.BeamRenderer;
import com.koudesuk.photonfluxion.client.ChamberPlacementPreview;
import com.koudesuk.photonfluxion.client.ClientBeamCache;
import com.koudesuk.photonfluxion.client.LightLinkOverlay;
import com.koudesuk.photonfluxion.client.MachinePartModels;
import com.koudesuk.photonfluxion.client.analyzer.AnalyzerViewRenderer;
import com.koudesuk.photonfluxion.client.renderer.CollisionChamberRenderer;
import com.koudesuk.photonfluxion.client.renderer.MirrorRenderer;
import com.koudesuk.photonfluxion.client.renderer.PhotonActivatorRenderer;
import com.koudesuk.photonfluxion.client.renderer.PhotonCondenserRenderer;
import com.koudesuk.photonfluxion.client.screen.MachineScreen;
import com.koudesuk.photonfluxion.client.screen.PhotonActivatorScreen;
import com.koudesuk.photonfluxion.client.screen.PhotonAnalyzerScreen;
import com.koudesuk.photonfluxion.client.sound.MachineLoops;
import com.koudesuk.photonfluxion.compat.cloth.ClothConfigScreen;
import com.koudesuk.photonfluxion.item.GuideBookItem;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload;
import com.koudesuk.photonfluxion.network.LightLinksPayload;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModMenus;
import com.koudesuk.photonfluxion.registry.ModRecipes;

import guideme.Guide;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Photonfluxion.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Photonfluxion.MODID, value = Dist.CLIENT)
public class PhotonfluxionClient {
    public PhotonfluxionClient(ModContainer container) {
        // Mods screen > Photonfluxion > Config. Server values are editable here in singleplayer.
        // Cloth Config is optional: its screen when installed, the NeoForge one otherwise.
        if (ModList.get().isLoaded("cloth_config")) {
            container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> ClothConfigScreen.create(parent));
        } else {
            container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        }
        // in-game guide (GuideME); pages live in assets/photonfluxion/guides/photonfluxion/guide
        Guide.builder(GuideBookItem.GUIDE_ID).build();
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.MIRROR.get(), context -> new MirrorRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.PHOTON_CONDENSER.get(), context -> new PhotonCondenserRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.PHOTON_ACTIVATOR.get(), PhotonActivatorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COLLISION_CHAMBER.get(), context -> new CollisionChamberRenderer());
    }

    @SubscribeEvent
    static void registerStandaloneModels(ModelEvent.RegisterStandalone event) {
        MachinePartModels.register(event);
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.MACHINE.get(), MachineScreen::new);
        event.register(ModMenus.PHOTON_ACTIVATOR.get(), PhotonActivatorScreen::new);
        event.register(ModMenus.PHOTON_ANALYZER.get(), PhotonAnalyzerScreen::new);
    }

    /** The Photon Analyzer's 3D view is drawn into its own texture, like the entity of the inventory screen. */
    @SubscribeEvent
    static void registerPictureInPicture(RegisterPictureInPictureRenderersEvent event) {
        event.register(AnalyzerViewRenderer.State.class, AnalyzerViewRenderer::new);
    }

    @SubscribeEvent
    static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(BeamSnapshotPayload.TYPE, ClientBeamCache::handle);
        event.register(LightLinksPayload.TYPE, LightLinkOverlay::handle);
        event.register(AnalyzerSnapshotPayload.TYPE, PhotonAnalyzerScreen::handle);
    }

    /**
     * The Activator's recipes, sent by the server ({@code ActivationRecipes#onDatapackSync}). Highest priority so the
     * cache is filled before JEI builds its pages from it. Another mod's recipe sync without ours leaves it alone.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void recipesReceived(RecipesReceivedEvent event) {
        if (event.getRecipeTypes().contains(ModRecipes.PHOTON_ACTIVATION.get())) {
            ActivationRecipes.setClientRecipes(event.getRecipeMap().byType(ModRecipes.PHOTON_ACTIVATION.get()));
        }
    }

    @SubscribeEvent
    static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ActivationRecipes.setClientRecipes(java.util.List.of());
    }

    /** The running sounds of nearby working machines. */
    @SubscribeEvent
    static void clientTick(ClientTickEvent.Post event) {
        MachineLoops.tick();
    }

    @SubscribeEvent
    static void extractBeams(ExtractLevelRenderStateEvent event) {
        BeamRenderer.extract(event);
        LightLinkOverlay.emit(event);
        ChamberPlacementPreview.emit(event);
    }

    @SubscribeEvent
    static void submitBeams(SubmitCustomGeometryEvent event) {
        BeamRenderer.submit(event);
    }
}

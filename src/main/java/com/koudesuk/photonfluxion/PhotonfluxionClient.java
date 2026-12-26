package com.koudesuk.photonfluxion;

import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.client.BeamRenderer;
import com.koudesuk.photonfluxion.client.ClientBeamCache;
import com.koudesuk.photonfluxion.client.LightLinkOverlay;
import com.koudesuk.photonfluxion.client.MachinePartModels;
import com.koudesuk.photonfluxion.client.PlacementPreview;
import com.koudesuk.photonfluxion.client.RiderOrbs;
import com.koudesuk.photonfluxion.client.RiderView;
import com.koudesuk.photonfluxion.client.analyzer.AnalyzerViewRenderer;
import com.koudesuk.photonfluxion.client.renderer.CollisionChamberRenderer;
import com.koudesuk.photonfluxion.client.renderer.HardLightRenderer;
import com.koudesuk.photonfluxion.client.renderer.MirrorRenderer;
import com.koudesuk.photonfluxion.client.renderer.OpticalShutterRenderer;
import com.koudesuk.photonfluxion.client.renderer.PhotonActivatorRenderer;
import com.koudesuk.photonfluxion.client.renderer.PhotonCondenserRenderer;
import com.koudesuk.photonfluxion.client.renderer.PhotonLiquefierRenderer;
import com.koudesuk.photonfluxion.client.renderer.PhotonRiderRenderer;
import com.koudesuk.photonfluxion.client.screen.MachineScreen;
import com.koudesuk.photonfluxion.client.screen.PhotonActivatorScreen;
import com.koudesuk.photonfluxion.client.screen.PhotonAnalyzerScreen;
import com.koudesuk.photonfluxion.client.screen.PhotonLiquefierScreen;
import com.koudesuk.photonfluxion.client.screen.RiderControllerScreen;
import com.koudesuk.photonfluxion.client.sound.MachineLoops;
import com.koudesuk.photonfluxion.compat.cloth.ClothConfigScreen;
import com.koudesuk.photonfluxion.item.GuideBookItem;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.menu.MachineMenu;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload;
import com.koudesuk.photonfluxion.network.LightLinksPayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModEntities;
import com.koudesuk.photonfluxion.registry.ModFluids;
import com.koudesuk.photonfluxion.registry.ModMenus;
import com.koudesuk.photonfluxion.registry.ModRecipes;

import guideme.Guide;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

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
        event.registerBlockEntityRenderer(ModBlockEntities.MIRROR.get(), context -> new MirrorRenderer<MirrorBlockEntity>(
                MachinePartModels.MIRROR_YAW, MachinePartModels.MIRROR_PITCH, MachinePartModels.MIRROR_PITCH_IDLE));
        event.registerBlockEntityRenderer(ModBlockEntities.ENTANGLED_MIRROR.get(), context -> new MirrorRenderer<EntangledMirrorBlockEntity>(
                MachinePartModels.ENTANGLED_MIRROR_YAW, MachinePartModels.ENTANGLED_MIRROR_PITCH, MachinePartModels.ENTANGLED_MIRROR_PITCH_IDLE));
        event.registerBlockEntityRenderer(ModBlockEntities.OPTICAL_SHUTTER.get(), context -> new OpticalShutterRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.PHOTON_CONDENSER.get(), context -> new PhotonCondenserRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.PHOTON_ACTIVATOR.get(), PhotonActivatorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PHOTON_LIQUEFIER.get(), context -> new PhotonLiquefierRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.COLLISION_CHAMBER.get(), context -> new CollisionChamberRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.HARD_LIGHT.get(), context -> new HardLightRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.PHOTON_RIDER.get(), context -> new PhotonRiderRenderer());
        event.registerEntityRenderer(ModEntities.PHOTON_RIDE.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    static void registerStandaloneModels(ModelEvent.RegisterStandalone event) {
        MachinePartModels.register(event);
    }

    /** Liquid Photon's textures carry the colour themselves: a tint can only darken, and vanilla's grey water is too dark for light. */
    @SubscribeEvent
    static void registerFluidModels(RegisterFluidModelsEvent event) {
        event.register(new FluidModel.Unbaked(
                new Material(Photonfluxion.id("block/liquid_photon/liquid_photon_still")),
                new Material(Photonfluxion.id("block/liquid_photon/liquid_photon_flow")),
                null, null), ModFluids.LIQUID_PHOTON, ModFluids.FLOWING_LIQUID_PHOTON);
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.MACHINE.get(), PhotonfluxionClient::machineScreen);
        event.register(ModMenus.PHOTON_ACTIVATOR.get(), PhotonActivatorScreen::new);
        event.register(ModMenus.PHOTON_ANALYZER.get(), PhotonAnalyzerScreen::new);
        event.register(ModMenus.RIDER_CONTROLLER.get(), RiderControllerScreen::new);
    }

    /** The machines share one menu; the Liquefier, with its modes and faces, has a screen of its own for it. */
    private static AbstractContainerScreen<MachineMenu> machineScreen(MachineMenu menu, Inventory inventory, Component title) {
        return menu.kind() == MachineKind.LIQUEFIER ? new PhotonLiquefierScreen(menu, inventory, title) : new MachineScreen(menu, inventory, title);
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
        event.register(RiderStationsPayload.TYPE, RiderControllerScreen::handle);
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

    /** The running sounds of nearby working machines, and the perspective of a rider. */
    @SubscribeEvent
    static void clientTick(ClientTickEvent.Post event) {
        MachineLoops.tick();
        RiderView.tick();
    }

    // ---- riders on a beam (client.RiderView, client.RiderOrbs) ----

    @SubscribeEvent
    static void placeRiders(ViewportEvent.ComputeCameraAngles event) {
        RiderView.placeRiders(event);
    }

    @SubscribeEvent
    static void placeCamera(CalculateDetachedCameraDistanceEvent event) {
        RiderView.placeCamera(event);
    }

    @SubscribeEvent
    static void shrinkRiders(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                RiderOrbs.shrink(avatar, state);
            }
        });
    }

    /** Nothing is left of the body: a model of size 0 would only be a waste of time. */
    @SubscribeEvent
    static void hideRiders(RenderPlayerEvent.Pre<?> event) {
        if (event.getRenderState().scale <= 0.0F) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void coverRiders(RenderGuiEvent.Pre event) {
        RiderView.cover(event);
    }

    @SubscribeEvent
    static void blockHands(InputEvent.InteractionKeyMappingTriggered event) {
        RiderView.blockHands(event);
    }

    @SubscribeEvent
    static void extractBeams(ExtractLevelRenderStateEvent event) {
        RiderView.cameraPlaced(event.getCamera());
        RiderOrbs.extract(event);
        BeamRenderer.extract(event);
        LightLinkOverlay.emit(event);
        PlacementPreview.emit(event);
    }

    @SubscribeEvent
    static void submitBeams(SubmitCustomGeometryEvent event) {
        BeamRenderer.submit(event);
        RiderOrbs.submit(event);
    }
}

package com.koudesuk.photonfluxion.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/** Movable sub-models (split from the Blockbench exports by group) baked as standalone models for the BERs. */
public final class MachinePartModels {
    public record Part(Identifier model, StandaloneModelKey<BlockStateModelPart> key) {
        Part(String path) {
            this(Photonfluxion.id(path), new StandaloneModelKey<>(() -> Photonfluxion.MODID + ":" + path));
        }

        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords) {
            BlockStateModelPart part = get();
            if (part != null) {
                collector.submitMultiLayerBlockModel(poseStack, List.of(part), false, NO_TINTS, lightCoords, OverlayTexture.NO_OVERLAY, 0);
            }
        }

        private @Nullable BlockStateModelPart get() {
            return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
        }
    }

    private static final int[] NO_TINTS = new int[0];

    public static final Part MIRROR_YAW = new Part("block/mirror/yaw");
    public static final Part MIRROR_PITCH = new Part("block/mirror/pitch");
    public static final Part MIRROR_PITCH_IDLE = new Part("block/mirror/pitch_idle");
    public static final Part CONDENSER_NOZZLE_YAW = new Part("block/photon_condenser/nozzle_yaw");
    public static final Part CONDENSER_NOZZLE_PITCH = new Part("block/photon_condenser/nozzle_pitch");
    public static final Part CONDENSER_NOZZLE_PITCH_IDLE = new Part("block/photon_condenser/nozzle_pitch_idle");

    public static final Part ACTIVATOR_TURNTABLE = new Part("block/photon_activator/turntable");

    private static final List<Part> ALL = List.of(MIRROR_YAW, MIRROR_PITCH, MIRROR_PITCH_IDLE,
            CONDENSER_NOZZLE_YAW, CONDENSER_NOZZLE_PITCH, CONDENSER_NOZZLE_PITCH_IDLE, ACTIVATOR_TURNTABLE);

    public static void register(ModelEvent.RegisterStandalone event) {
        for (Part part : ALL) {
            event.register(part.key(), SimpleUnbakedStandaloneModel.simpleModelWrapper(part.model()));
        }
    }

    private MachinePartModels() {}
}

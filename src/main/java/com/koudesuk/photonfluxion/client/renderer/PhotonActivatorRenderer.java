package com.koudesuk.photonfluxion.client.renderer;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.client.BeamRenderer;
import com.koudesuk.photonfluxion.client.MachinePartModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;

/**
 * Draws what moves inside the Photon Activator (the cabinet is in the chunk mesh): the turntable, the ingot
 * standing on it and the four lamp lasers aimed at it. Like Oritech's machines, one animation cycle is one
 * operation: the ingot's activation follows the operation's progress (a range dispatch on custom model data,
 * see the inactive ingot's item definition), and starts over with the next batch.
 */
public class PhotonActivatorRenderer implements BlockEntityRenderer<PhotonActivatorBlockEntity, PhotonActivatorRenderer.State> {
    /** Bottom centers of the four lamp tips in the Blockbench model, in pixels. */
    private static final List<Vec3> LAMP_TIPS = List.of(
            px(4.5, 8.0, 4.5), px(11.5, 8.0, 4.5), px(5.5, 10.0, 11.5), px(10.5, 10.0, 11.5));
    /** The ingot stands on the turntable (top at y 5): its center, where the lasers meet. */
    private static final Vec3 INGOT = px(8.0, 7.0, 8.0);
    private static final float INGOT_SCALE = 0.4F;
    private static final int LASER_COLOR = 0x4AE8F2;
    private static final float LASER_RADIUS = 0.018F;

    private final ItemModelResolver itemModelResolver;

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        float spin;
        boolean working;
        float time;
        final ItemStackRenderState ingot = new ItemStackRenderState();
    }

    public PhotonActivatorRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    private static Vec3 px(double x, double y, double z) {
        return new Vec3(x / 16.0, y / 16.0, z / 16.0);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PhotonActivatorBlockEntity activator, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(activator, state, partialTicks, cameraPosition, breakProgress);
        state.facing = activator.facing();
        state.spin = activator.spin(partialTicks);
        state.working = activator.working();
        state.time = activator.getLevel() == null ? 0.0F : (activator.getLevel().getGameTime() % 24_000L) + partialTicks;
        if (activator.loaded()) {
            itemModelResolver.updateForTopItem(state.ingot, shown(activator.shown(), activator.activation(partialTicks)),
                    ItemDisplayContext.FIXED, activator.getLevel(), null, (int) activator.getBlockPos().asLong());
        } else {
            state.ingot.clear();
        }
    }

    /**
     * The item on the turntable with the activation as custom model data: the Inactive Photonium Ingot's item model
     * turns from plain (0) into a Photonium Ingot (1); items whose model ignores it simply change when the batch ends.
     */
    private static ItemStack shown(Item item, float activation) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(activation), List.of(), List.of(), List.of()));
        return stack;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // same turn as the blockstate gives the cabinet: north 0, east 90, south 180, west 270 (clockwise from above)
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-(state.facing.toYRot() + 180.0F)));
        poseStack.translate(-0.5F, 0.0F, -0.5F);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.spin));
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        MachinePartModels.ACTIVATOR_TURNTABLE.submit(poseStack, collector, state.lightCoords);
        if (!state.ingot.isEmpty()) {
            poseStack.translate(INGOT.x, INGOT.y, INGOT.z);
            poseStack.scale(INGOT_SCALE, INGOT_SCALE, INGOT_SCALE);
            // lit by the lasers while they shoot
            state.ingot.submit(poseStack, collector, state.working ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }
        poseStack.popPose();

        if (state.working) {
            float time = state.time;
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
                for (int i = 0; i < LAMP_TIPS.size(); i++) {
                    // each laser flickers on its own phase
                    int alpha = 0xA0 + (int) (0x40 * Mth.sin(time * 0.9F + i * 1.7F));
                    BeamRenderer.segment(pose, buffer, LAMP_TIPS.get(i), INGOT, LASER_RADIUS, alpha << 24 | LASER_COLOR);
                }
            });
        }
        poseStack.popPose();
    }
}

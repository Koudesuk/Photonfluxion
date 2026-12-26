package com.koudesuk.photonfluxion.client.renderer;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.PhotonLiquefierBlock;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.registry.ModFluids;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * The Liquid Photon in the tank, as high as it is full; the machine itself is in the chunk mesh. Only the two sides with a
 * pane and the surface can be seen. Drawn as a solid: what is translucent comes after the panes and would be hidden by them.
 */
public class PhotonLiquefierRenderer implements BlockEntityRenderer<PhotonLiquefierBlockEntity, PhotonLiquefierRenderer.State> {
    /** The inside of the tank in the Blockbench model, in pixels. */
    private static final float WEST = 3.0F, EAST = 13.0F, NORTH = 4.0F, SOUTH = 13.0F, BOTTOM = 4.0F, TOP = 13.0F;
    private static final int SURFACE_COLOR = 0xFFFFFFFF;
    /** Darker than the surface, as on any block, only less so: it glows. */
    private static final int SIDE_COLOR = 0xFFDCDCDC;

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        float fill;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PhotonLiquefierBlockEntity liquefier, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(liquefier, state, partialTicks, cameraPosition, breakProgress);
        state.facing = liquefier.getBlockState().getValue(PhotonLiquefierBlock.FACING);
        state.fill = liquefier.fill();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fill <= 0.0F) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getFluidStateModelSet()
                .get(ModFluids.LIQUID_PHOTON.get().defaultFluidState()).stillMaterial().sprite();
        float top = BOTTOM + (TOP - BOTTOM) * state.fill;
        poseStack.pushPose();
        // same turn as the blockstate gives the machine: north 0, east 90, south 180, west 270 (clockwise from above)
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-(state.facing.toYRot() + 180.0F)));
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, buffer) -> {
            // counterclockwise as seen from outside, with the texture where a block's own would be
            vertex(pose, buffer, sprite, WEST, top, NORTH, WEST, NORTH, SURFACE_COLOR);
            vertex(pose, buffer, sprite, WEST, top, SOUTH, WEST, SOUTH, SURFACE_COLOR);
            vertex(pose, buffer, sprite, EAST, top, SOUTH, EAST, SOUTH, SURFACE_COLOR);
            vertex(pose, buffer, sprite, EAST, top, NORTH, EAST, NORTH, SURFACE_COLOR);

            vertex(pose, buffer, sprite, WEST, top, NORTH, NORTH, 16.0F - top, SIDE_COLOR);
            vertex(pose, buffer, sprite, WEST, BOTTOM, NORTH, NORTH, 16.0F - BOTTOM, SIDE_COLOR);
            vertex(pose, buffer, sprite, WEST, BOTTOM, SOUTH, SOUTH, 16.0F - BOTTOM, SIDE_COLOR);
            vertex(pose, buffer, sprite, WEST, top, SOUTH, SOUTH, 16.0F - top, SIDE_COLOR);

            vertex(pose, buffer, sprite, EAST, top, SOUTH, 16.0F - SOUTH, 16.0F - top, SIDE_COLOR);
            vertex(pose, buffer, sprite, EAST, BOTTOM, SOUTH, 16.0F - SOUTH, 16.0F - BOTTOM, SIDE_COLOR);
            vertex(pose, buffer, sprite, EAST, BOTTOM, NORTH, 16.0F - NORTH, 16.0F - BOTTOM, SIDE_COLOR);
            vertex(pose, buffer, sprite, EAST, top, NORTH, 16.0F - NORTH, 16.0F - top, SIDE_COLOR);
        });
        poseStack.popPose();
    }

    /** Position and place in the texture, all in pixels. */
    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x, float y, float z,
            float u, float v, int color) {
        buffer.addVertex(pose, x / 16.0F, y / 16.0F, z / 16.0F)
                .setColor(color)
                .setUv(sprite.getU(u / 16.0F), sprite.getV(v / 16.0F))
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}

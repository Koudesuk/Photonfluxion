package com.koudesuk.photonfluxion.client.renderer;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.blockentity.HardLightBlockEntity;
import com.koudesuk.photonfluxion.client.BeamRenderer;
import com.koudesuk.photonfluxion.hardlight.HardLightQuad;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A block of a hard light road: bricks of light. Waves run over them from the projector to the end, as the pulses of a
 * condensed beam do and just as fast, without a seam, because every corner knows how far down the beam it is.
 */
public class HardLightRenderer implements BlockEntityRenderer<HardLightBlockEntity, HardLightRenderer.State> {
    /** One that writes depth: water is drawn later and would otherwise cover the road above it. */
    private static final RenderType ROAD = RenderTypes.entityTranslucent(Photonfluxion.id("textures/entity/hard_light_road.png"));
    /** Before the beams, which are drawn at 0 and shine on it. */
    private static final int ORDER = -1;
    /** A pale Liquid Photon, and what it brightens to where a wave comes by. */
    private static final int COLOR = 0xFFFFF7DA;
    private static final int WAVE_COLOR = 0xFFFFFFFF;
    private static final float OPACITY = 0.88F;
    private static final float WAVE_OPACITY = 0.98F;

    public static class State extends BlockEntityRenderState {
        List<HardLightQuad> quads = List.of();
        /** The camera, relative to the block. */
        Vec3 eye = Vec3.ZERO;
        /** How far the waves have run (blocks), counted anew at every wave. */
        float head;
        /** How far the block has faded in, 0 to 1. */
        float light;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(HardLightBlockEntity hardLight, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(hardLight, state, partialTicks, cameraPosition, breakProgress);
        Level level = hardLight.getLevel();
        double time = level == null ? 0.0 : (double) level.getGameTime() + partialTicks;
        state.light = hardLight.light(time);
        state.quads = level != null && state.light > 0.0F ? hardLight.quads(level) : List.of();
        state.eye = cameraPosition.subtract(Vec3.atLowerCornerOf(hardLight.getBlockPos()));
        state.head = (float) (Util.getNanos() * 1.0E-9 * BeamRenderer.PULSE_SPEED % BeamRenderer.PULSE_SPACING);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.quads.isEmpty()) {
            return;
        }
        collector.order(ORDER).submitCustomGeometry(poseStack, ROAD, (pose, buffer) -> {
            for (HardLightQuad quad : state.quads) {
                if (quad.facesTowards(state.eye)) {
                    draw(pose, buffer, quad, state.head, state.light);
                }
            }
        });
    }

    /** The waves are the light of the pulses of a condensed beam, on every corner of the bricks. */
    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, HardLightQuad quad, float head, float light) {
        float[] corners = quad.corners();
        float shade = shade(quad.side());
        for (int at = 0; at < corners.length; at += HardLightQuad.STRIDE) {
            float pulse = BeamRenderer.pulseLight(corners[at + 5], head);
            int color = ARGB.scaleRGB(ARGB.srgbLerp(pulse, COLOR, WAVE_COLOR), shade);
            buffer.addVertex(pose, corners[at], corners[at + 1], corners[at + 2])
                    .setColor(ARGB.color(light * Mth.lerp(pulse, OPACITY, WAVE_OPACITY), color))
                    .setUv(corners[at + 3], corners[at + 4])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT)
                    .setNormal(pose, 0.0F, 1.0F, 0.0F);
        }
    }

    /** Sides are darker than the top as on any block, only less so: it glows. */
    private static float shade(Direction side) {
        return switch (side) {
            case UP -> 1.0F;
            case NORTH, SOUTH -> 0.86F;
            case EAST, WEST -> 0.76F;
            case DOWN -> 0.62F;
        };
    }

    /** Seen from as far away as a beacon beam. */
    @Override
    public int getViewDistance() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16;
    }

    /** A brick in the lower half of the block reaches a little into the one below. */
    @Override
    public AABB getRenderBoundingBox(HardLightBlockEntity hardLight) {
        return new AABB(hardLight.getBlockPos()).expandTowards(0.0, -1.0 / 16.0, 0.0);
    }
}

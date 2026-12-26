package com.koudesuk.photonfluxion.client.renderer;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;
import com.koudesuk.photonfluxion.client.IrisBlades;
import com.koudesuk.photonfluxion.client.MachinePartModels;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the whole Shutter turned about the middle of the block; the chunk mesh has none of it. The model comes with an open
 * and with a shut iris, by its texture: the animated one is clear where the blades of the still one are. In between it is
 * drawn open, with {@link IrisBlades} in the opening.
 */
public class OpticalShutterRenderer implements BlockEntityRenderer<OpticalShutterBlockEntity, OpticalShutterRenderer.State> {
    public static class State extends BlockEntityRenderState {
        float yaw;
        float pitch;
        /** How far the iris is open, 0 to 1. */
        float openness;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(OpticalShutterBlockEntity shutter, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(shutter, state, partialTicks, cameraPosition, breakProgress);
        GimbalSpring spring = shutter.spring();
        // the angles are world angles: there is no facing to turn with
        spring.follow(shutter.gimbal(), Direction.UP, shutter.getLevel() != null, Util.getNanos());
        state.yaw = spring.yaw();
        state.pitch = spring.pitch();
        shutter.iris().follow(shutter.getBlockState().getValue(MachineBlock.ACTIVE), shutter.getLevel() != null, Util.getNanos());
        state.openness = shutter.iris().openness();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.pitch));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        MachinePartModels.Part shutter = state.openness > 0.0F ? MachinePartModels.SHUTTER_OPEN : MachinePartModels.SHUTTER_CLOSED;
        shutter.submit(poseStack, collector, state.lightCoords);
        if (state.openness > 0.0F && state.openness < 1.0F) {
            collector.submitCustomGeometry(poseStack, IrisBlades.renderType(),
                    (pose, buffer) -> IrisBlades.draw(pose, buffer, state.openness, state.lightCoords));
        }
        if (state.breakProgress != null) {
            shutter.submitBreaking(poseStack, collector, state.breakProgress.progress());
        }
        poseStack.popPose();
    }

    /** Turned on two axes at once, the corners of the frame reach a little out of the block. */
    @Override
    public AABB getRenderBoundingBox(OpticalShutterBlockEntity shutter) {
        return new AABB(shutter.getBlockPos()).inflate(0.25);
    }
}

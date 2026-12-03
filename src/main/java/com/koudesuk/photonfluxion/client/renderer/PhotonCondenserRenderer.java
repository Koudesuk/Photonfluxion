package com.koudesuk.photonfluxion.client.renderer;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.client.MachinePartModels;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.koudesuk.photonfluxion.machine.Mount;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the steerable nozzle (the body is in the chunk mesh). Same order as the beam math: the facing
 * ({@link Mount#FRONT}, the rotation the blockstate gives the body), then nozzle yaw about Y and nozzle pitch
 * about X, both through the pivot [8,8,4.25]. The lens only animates while the condenser fires.
 */
public class PhotonCondenserRenderer implements BlockEntityRenderer<PhotonCondenserBlockEntity, PhotonCondenserRenderer.State> {
    private static final float PIVOT_Z = 4.25F / 16.0F;

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        float yaw;
        float pitch;
        boolean active;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PhotonCondenserBlockEntity condenser, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(condenser, state, partialTicks, cameraPosition, breakProgress);
        state.facing = condenser.facing();
        // glides after the real angles in the world; the Photon Analyzer's level-less copies show them as they are
        GimbalSpring spring = condenser.spring();
        spring.follow(condenser.gimbal(), state.facing, condenser.getLevel() != null, Util.getNanos());
        state.yaw = spring.yaw();
        state.pitch = spring.pitch();
        state.active = condenser.getBlockState().getValue(MachineBlock.ACTIVE);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-Mount.FRONT.yRot(state.facing)));
        poseStack.mulPose(Axis.XP.rotationDegrees(-Mount.FRONT.xRot(state.facing)));
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        poseStack.translate(0.5F, 0.5F, PIVOT_Z);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
        poseStack.translate(-0.5F, -0.5F, -PIVOT_Z);
        MachinePartModels.CONDENSER_NOZZLE_YAW.submit(poseStack, collector, state.lightCoords);

        poseStack.translate(0.5F, 0.5F, PIVOT_Z);
        poseStack.mulPose(Axis.XP.rotationDegrees(state.pitch));
        poseStack.translate(-0.5F, -0.5F, -PIVOT_Z);
        (state.active ? MachinePartModels.CONDENSER_NOZZLE_PITCH : MachinePartModels.CONDENSER_NOZZLE_PITCH_IDLE)
                .submit(poseStack, collector, state.lightCoords);
        poseStack.popPose();
    }
}

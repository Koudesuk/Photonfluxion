package com.koudesuk.photonfluxion.client.renderer;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorMachine;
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
 * The static base comes from the chunk mesh; this draws the yaw turntable and the pitch frame.
 * Pivots from the model notes: yaw about Y through [8,*,8], pitch about X through [8,10,8]. Everything is first
 * turned by the mount (the face the base sits on), the same rotation the blockstate applies to the base.
 * The Entangled Mirror is drawn the same way, with {@code yaw}, {@code pitch} and {@code pitchIdle} parts of its own.
 */
public class MirrorRenderer<T extends MachineBlockEntity & MirrorMachine> implements BlockEntityRenderer<T, MirrorRenderer.State> {
    private final MachinePartModels.Part yaw;
    private final MachinePartModels.Part pitch;
    private final MachinePartModels.Part pitchIdle;

    public MirrorRenderer(MachinePartModels.Part yaw, MachinePartModels.Part pitch, MachinePartModels.Part pitchIdle) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.pitchIdle = pitchIdle;
    }

    public static class State extends BlockEntityRenderState {
        float yaw;
        float pitch;
        boolean active;
        Direction facing = Direction.UP;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T mirror, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(mirror, state, partialTicks, cameraPosition, breakProgress);
        state.facing = mirror.facing();
        // glides after the real angles in the world; the Photon Analyzer's level-less copies show them as they are
        GimbalSpring spring = mirror.spring();
        spring.follow(mirror.gimbal(), state.facing, mirror.getLevel() != null, Util.getNanos());
        state.yaw = spring.yaw();
        state.pitch = spring.pitch();
        state.active = mirror.getBlockState().getValue(MachineBlock.ACTIVE);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        if (state.facing != Direction.UP) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(-Mount.COLUMN.yRot(state.facing)));
            poseStack.mulPose(Axis.XP.rotationDegrees(-Mount.COLUMN.xRot(state.facing)));
            poseStack.translate(-0.5F, -0.5F, -0.5F);
        }
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        yaw.submit(poseStack, collector, state.lightCoords);

        // the model already contains the default 45° tilt
        poseStack.translate(0.5F, 10.0F / 16.0F, 0.5F);
        poseStack.mulPose(Axis.XP.rotationDegrees(state.pitch - MirrorBlockEntity.DEFAULT_PITCH));
        poseStack.translate(-0.5F, -10.0F / 16.0F, -0.5F);
        (state.active ? pitch : pitchIdle).submit(poseStack, collector, state.lightCoords);
        poseStack.popPose();
    }
}

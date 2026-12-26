package com.koudesuk.photonfluxion.client.renderer;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.client.BeamGlow;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The light rings of a Photon Rider that is joined to another one: they rise where the ride starts and sink where it ends
 * (the platform itself is the block's model). The Photon Analyzer's copies have no level, so they show none.
 */
public class PhotonRiderRenderer implements BlockEntityRenderer<PhotonRiderBlockEntity, PhotonRiderRenderer.State> {
    private static final int RINGS = 3;
    /** Ticks a ring takes from one end to the other. */
    private static final int PERIOD = 48;
    /** From the floor to the top of the beacons. */
    private static final double TRAVEL = 1.0 - RiderStructure.FLOOR;

    public static class State extends BlockEntityRenderState {
        boolean active;
        boolean rising;
        /** Where the first ring is on its way, 0 to 1. */
        float phase;
        /** The camera, relative to the middle cell. */
        Vec3 eye = Vec3.ZERO;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PhotonRiderBlockEntity rider, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(rider, state, partialTicks, cameraPosition, breakProgress);
        state.active = rider.getLevel() != null && rider.getBlockState().getValue(MachineBlock.ACTIVE);
        state.rising = rider.isDeparture();
        state.phase = state.active ? (rider.getLevel().getGameTime() % PERIOD + partialTicks) / PERIOD : 0.0F;
        state.eye = cameraPosition.subtract(Vec3.atLowerCornerOf(rider.getBlockPos()));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.active) {
            return;
        }
        BeamGlow.Viewer viewer = BeamGlow.cameraAt(state.eye);
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
            for (int i = 0; i < RINGS; i++) {
                float way = Mth.frac(state.phase + (float) i / RINGS);
                // fades in where it starts and out where it ends
                float light = Mth.sin(way * Mth.PI);
                BeamGlow.line(pose, buffer, viewer, ring(RiderStructure.FLOOR + TRAVEL * (state.rising ? way : 1.0F - way)),
                        new BeamGlow.Section(0.012F, 0.07F, BeamGlow.color(BeamGlow.CONDENSED_CORE, 0.7F * light),
                                BeamGlow.color(BeamGlow.CONDENSED_GLOW, 0.35F * light)));
            }
        });
    }

    /** From beacon to beacon, around everybody on the platform. */
    private static List<Vec3> ring(double y) {
        double near = 0.5 - RiderStructure.BEACONS;
        double far = 0.5 + RiderStructure.BEACONS;
        return List.of(new Vec3(near, y, near), new Vec3(far, y, near), new Vec3(far, y, far), new Vec3(near, y, far), new Vec3(near, y, near));
    }

    @Override
    public AABB getRenderBoundingBox(PhotonRiderBlockEntity rider) {
        return RiderStructure.room(rider.getBlockPos());
    }
}

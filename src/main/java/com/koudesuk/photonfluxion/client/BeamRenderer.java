package com.koudesuk.photonfluxion.client;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Draws detector-visible beams as two crossed glowing quads per segment. Data is copied into the level render
 * state during extraction and submitted as custom geometry, following the 26.1 extract/submit split.
 */
public final class BeamRenderer {
    private static final ContextKey<List<BeamSnapshotPayload.Beam>> BEAMS = new ContextKey<>(Photonfluxion.id("beams"));

    private static final int CONDENSED = 0x4AE8F2;
    private static final int WEAK = 0xC5FFFF;

    public static void extract(ExtractLevelRenderStateEvent event) {
        List<BeamSnapshotPayload.Beam> beams = ClientBeamCache.visible();
        if (!beams.isEmpty()) {
            event.getRenderState().setRenderData(BEAMS, beams);
        }
    }

    public static void submit(SubmitCustomGeometryEvent event) {
        List<BeamSnapshotPayload.Beam> beams = event.getLevelRenderState().getRenderData(BEAMS);
        if (beams == null || beams.isEmpty()) {
            return;
        }
        // camera-relative in double precision before narrowing to float (no jitter far from the origin)
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.lightning(), (pose, buffer) -> {
            for (BeamSnapshotPayload.Beam beam : beams) {
                int alpha = beam.active() ? 0xC0 : 0x40;
                int color = alpha << 24 | (beam.condensed() ? CONDENSED : WEAK);
                float radius = beam.condensed() ? 0.06F : 0.035F;
                List<Vec3> points = beam.points();
                for (int i = 0; i + 1 < points.size(); i++) {
                    segment(pose, buffer, points.get(i).subtract(camera), points.get(i + 1).subtract(camera), radius, color);
                }
            }
        });
    }

    /** Two crossed glowing quads from {@code a} to {@code b}; also draws the Photon Activator's lasers. */
    public static void segment(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, float radius, int color) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1.0E-8) {
            return;
        }
        dir = dir.normalize();
        Vec3 helper = Math.abs(dir.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 u = dir.cross(helper).normalize().scale(radius);
        Vec3 v = dir.cross(u).normalize().scale(radius);
        quad(pose, buffer, a, b, u, color);
        quad(pose, buffer, a, b, v, color);
    }

    /** Double-sided quad spanning the segment, offset by +-{@code side}. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 side, int color) {
        Vec3 a0 = a.subtract(side);
        Vec3 a1 = a.add(side);
        Vec3 b0 = b.subtract(side);
        Vec3 b1 = b.add(side);
        vertex(pose, buffer, a0, color);
        vertex(pose, buffer, a1, color);
        vertex(pose, buffer, b1, color);
        vertex(pose, buffer, b0, color);
        vertex(pose, buffer, b0, color);
        vertex(pose, buffer, b1, color);
        vertex(pose, buffer, a1, color);
        vertex(pose, buffer, a0, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 p, int color) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color);
    }

    private BeamRenderer() {}
}

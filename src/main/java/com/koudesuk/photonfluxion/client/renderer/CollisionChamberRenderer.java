package com.koudesuk.photonfluxion.client.renderer;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.client.BeamGlow;
import com.koudesuk.photonfluxion.machine.ChamberArcs;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The electric arcs of a working Collision Chamber (the model itself is the block's). Each arc strikes bright and
 * flickers out within a quarter second; their colour follows the chamber's power, from a deep blue-violet through
 * sky blue and white-cyan to white-hot with a violet fringe. With vanilla's "Hide Lightning Flashes" on, none are
 * drawn. The Photon Analyzer's copies have no level and never tick, so they show none either.
 */
public class CollisionChamberRenderer implements BlockEntityRenderer<CollisionChamberBlockEntity, CollisionChamberRenderer.State> {
    /** Glow and core colours at intensity 0, 0.5, 1 and 1.5. */
    private static final int[] GLOW = {0x4A2FE0, 0x33AAFF, 0x7FE6FF, 0xB98CFF};
    private static final int[] CORE = {0xA898FF, 0xD2F0FF, 0xF2FFFF, 0xFFFFFF};

    public static class State extends BlockEntityRenderState {
        List<ChamberArcs.Arc> arcs = List.of();
        double clock;
        double intensity;
        /** The camera, relative to the controller cell (what this renderer draws from). */
        Vec3 eye = Vec3.ZERO;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CollisionChamberBlockEntity chamber, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(chamber, state, partialTicks, cameraPosition, breakProgress);
        ChamberArcs arcs = chamber.arcs();
        boolean hidden = chamber.getLevel() == null || Minecraft.getInstance().options.hideLightningFlash().get();
        state.arcs = hidden ? List.of() : List.copyOf(arcs.arcs());
        state.clock = arcs.clock(partialTicks);
        state.intensity = arcs.intensity();
        state.eye = cameraPosition.subtract(Vec3.atLowerCornerOf(chamber.getBlockPos()));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.arcs.isEmpty()) {
            return;
        }
        float x = (float) (state.intensity / ChamberArcs.MAX_INTENSITY);
        int glow = stop(GLOW, x);
        int core = stop(CORE, x);
        BeamGlow.Viewer viewer = BeamGlow.cameraAt(state.eye);
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
            for (ChamberArcs.Arc arc : state.arcs) {
                arc(pose, buffer, viewer, arc, state.clock, core, glow);
            }
        });
    }

    /** Outward arcs reach past the 3x3x3 cube. */
    @Override
    public AABB getRenderBoundingBox(CollisionChamberBlockEntity chamber) {
        return new AABB(chamber.getBlockPos()).inflate(2.0);
    }

    private static void arc(PoseStack.Pose pose, VertexConsumer buffer, BeamGlow.Viewer viewer, ChamberArcs.Arc arc, double clock,
            int core, int glow) {
        double age = clock - arc.born();
        double life = age / arc.life();
        if (life < 0.0 || life >= 1.0) {
            return;
        }
        // strikes at full brightness, then fades out flickering from tick to tick
        float flicker = (float) (0.6 + 0.4 * BeamGlow.unit(BeamGlow.mix(arc.seed() + (long) age)));
        float light = (float) Math.pow(1.0 - life, 1.4) * (age < 1.0 ? 1.0F : flicker);
        BeamGlow.Section base = arc.outward()
                ? new BeamGlow.Section(0.012F, 0.05F, BeamGlow.color(core, 0.95F * light), BeamGlow.color(glow, 0.55F * light))
                : new BeamGlow.Section(0.009F, 0.035F, BeamGlow.color(core, 0.95F * light), BeamGlow.color(glow, 0.55F * light));
        path(pose, buffer, viewer, arc.points(), base, arc.outward());
        for (List<Vec3> branch : arc.branches()) {
            path(pose, buffer, viewer, branch, base.scaled(0.6F), true);
        }
    }

    private static void path(PoseStack.Pose pose, VertexConsumer buffer, BeamGlow.Viewer viewer, List<Vec3> points, BeamGlow.Section base,
            boolean tapered) {
        int segments = points.size() - 1;
        for (int i = 0; i < segments; i++) {
            BeamGlow.strip(pose, buffer, viewer, points.get(i), points.get(i + 1), along(base, i, segments, tapered),
                    along(base, i + 1, segments, tapered));
        }
    }

    /** Thinner and fainter towards the free end of an outward arc or branch; thinner at both ends of a crawling arc. */
    private static BeamGlow.Section along(BeamGlow.Section base, int i, int segments, boolean tapered) {
        double t = (double) i / segments;
        if (tapered) {
            return base.scaled((float) (1.0 - 0.65 * t)).dimmed((float) (1.0 - 0.5 * t));
        }
        return base.scaled((float) (0.45 + 0.55 * Math.sin(Math.PI * t)));
    }

    /** The colour {@code x} (0..1) of the way along evenly spaced stops. */
    private static int stop(int[] stops, float x) {
        float at = Mth.clamp(x, 0.0F, 1.0F) * (stops.length - 1);
        int i = Math.min((int) at, stops.length - 2);
        return ARGB.linearLerp(at - i, stops[i], stops[i + 1]);
    }
}

package com.koudesuk.photonfluxion.client.analyzer;

import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the Photon Analyzer view into its own texture (a vanilla picture-in-picture element, like the entity in the
 * inventory screen), which the screen then shows inside its viewport. The pose arrives centered on the texture and
 * scaled to GUI pixels; the camera turns it into scene coordinates.
 * <p>
 * The scene is always scaled the same on every axis: squeezing only the depth would bend the normals and leave the
 * blocks unlit (black). The texture's own projection only keeps a depth of 1000 either way, so this one sets an
 * orthographic projection deep enough for the whole scene at the current zoom.
 */
public class AnalyzerViewRenderer extends PictureInPictureRenderer<AnalyzerViewRenderer.State> {
    /** Extra depth beyond the scene, in texture pixels. */
    private static final float DEPTH_MARGIN = 1000.0F;

    public record State(AnalyzerScene scene, AnalyzerView.Camera camera, @Nullable BlockPos selectedMachine, int selectedBeam,
            int hoveredBeam, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea, ScreenRectangle bounds)
            implements PictureInPictureRenderState {
        @Override
        public float scale() {
            return 1.0F;
        }
    }

    private final Projection projection = new Projection();
    private final ProjectionMatrixBuffer projectionBuffer = new ProjectionMatrixBuffer("photonfluxion analyzer view");

    public AnalyzerViewRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @Override
    public Class<State> getRenderStateClass() {
        return State.class;
    }

    @Override
    protected void renderToTexture(State state, PoseStack poseStack) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
        AnalyzerView.Camera camera = state.camera();
        float guiScale = (float) minecraft.getWindow().getGuiScale();
        // same size as the texture (see PictureInPictureRenderer#prepare), with room for the whole scene's depth
        float depth = (float) (guiScale * camera.zoom() * camera.radius()) + DEPTH_MARGIN;
        projection.setupOrtho(-depth, depth, (state.x1() - state.x0()) * guiScale, (state.y1() - state.y0()) * guiScale, true);
        RenderSystem.setProjectionMatrix(projectionBuffer.getBuffer(projection), ProjectionType.ORTHOGRAPHIC);

        Vec3 center = camera.center();
        poseStack.translate(camera.panX(), camera.panY(), 0.0F);
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.scale(camera.zoom(), camera.zoom(), camera.zoom());
        poseStack.mulPose(Axis.XP.rotationDegrees(camera.pitch()));
        poseStack.mulPose(Axis.YP.rotationDegrees(camera.yaw()));
        poseStack.translate(-center.x, -center.y, -center.z);

        FeatureRenderDispatcher features = minecraft.gameRenderer.getFeatureRenderDispatcher();
        Vector3f axis = camera.rotation().conjugate().transform(new Vector3f(0.0F, 0.0F, 1.0F));
        state.scene().submit(poseStack, features.getSubmitNodeStorage(), camera.zoom(), new Vec3(axis.x, axis.y, axis.z),
                state.selectedMachine(), state.selectedBeam(), state.hoveredBeam());
        features.renderAllFeatures();
    }

    /** The pose starts at the center of the texture (the view's camera center), not at its bottom. */
    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "photonfluxion analyzer view";
    }

    @Override
    public void close() {
        super.close();
        projectionBuffer.close();
    }
}

package com.koudesuk.photonfluxion.client;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * The iris of an Optical Shutter on its way: eight blades that swing out of the opening together, each about a point in the
 * ring around it, as those of a camera do. Shut they would be the pinwheel of the Blockbench model, whose colours they
 * have; wide open they are all behind the ring. All lengths are pixels of the model, around its middle.
 */
public final class IrisBlades {
    /** The still iris of the model: the colours come from there. */
    private static final RenderType IRIS = RenderTypes.entityCutout(
            Photonfluxion.id("textures/block/optical_shutter/optical_shutter_operation_idle.png"));

    /** A pixel of that texture. */
    private record Texel(int x, int y) {}

    private static final Texel LIGHT = new Texel(4, 2);
    private static final Texel DARK = new Texel(4, 0);
    private static final Texel EDGE = new Texel(3, 3);

    private static final int BLADES = 8;
    private static final double STEP = Math.TAU / BLADES;
    /** Where the edge of the first blade faces while the iris is shut. */
    private static final double FIRST = Math.toRadians(80.0);
    /** How far out the blades are hinged, and how far they swing. */
    private static final double HINGE = 6.5;
    private static final double SWING = Math.toRadians(44.0);
    /** How far out the blades reach: behind the ring, but not through it. */
    private static final double REACH = 5.4;
    /** The dark edge around the opening; as long as that is small it is a dot this far across. */
    private static final double EDGE_WIDTH = 0.45;
    private static final double DOT = 1.0;
    /** Half the thickness of the blades and of their edge, which stands out a little. The ring is thicker. */
    private static final float BLADE_DEPTH = 0.3F;
    private static final float EDGE_DEPTH = 0.45F;

    /** One of the lines along the edges of the blades, by its unit normal. */
    private record Line(double x, double y) {
        static Line at(double angle) {
            return new Line(Math.cos(angle), Math.sin(angle));
        }

        /** The point {@code out} from the middle and {@code along} the line, anticlockwise. */
        Point at(double out, double along) {
            return new Point((float) (x * out - y * along), (float) (y * out + x * along));
        }
    }

    private record Point(float x, float y) {}

    public static RenderType renderType() {
        return IRIS;
    }

    /** {@code openness}: 0 is shut, 1 is open. Drawn in the space of the block model. */
    public static void draw(PoseStack.Pose pose, VertexConsumer buffer, float openness, int light) {
        double swung = SWING * openness;
        double opening = HINGE * Math.sin(swung);
        double edge = Math.max(DOT, opening + EDGE_WIDTH);
        double reach = Math.sqrt(REACH * REACH - opening * opening);
        double corner = Math.tan(STEP / 2.0);
        for (int blade = 0; blade < BLADES; blade++) {
            Line line = Line.at(FIRST + swung + blade * STEP);
            Line before = Line.at(FIRST + swung + (blade - 1) * STEP);
            Point tip = line.at(opening, -opening * corner);
            Point end = line.at(opening, reach);
            plates(pose, buffer, blade % 2 == 0 ? LIGHT : DARK, BLADE_DEPTH, light, tip, before.at(opening, reach), end, end);
            Point next = line.at(opening, opening * corner);
            plates(pose, buffer, EDGE, EDGE_DEPTH, light, tip, line.at(edge, -edge * corner), line.at(edge, edge * corner), next);
            // the inside of the edge, which faces the middle
            float x = (float) -line.x();
            float y = (float) -line.y();
            vertex(pose, buffer, EDGE, tip, -EDGE_DEPTH, light, x, y, 0.0F);
            vertex(pose, buffer, EDGE, tip, EDGE_DEPTH, light, x, y, 0.0F);
            vertex(pose, buffer, EDGE, next, EDGE_DEPTH, light, x, y, 0.0F);
            vertex(pose, buffer, EDGE, next, -EDGE_DEPTH, light, x, y, 0.0F);
        }
    }

    /** The same four corners, anticlockwise as seen from the south, on both sides of the iris. */
    private static void plates(PoseStack.Pose pose, VertexConsumer buffer, Texel color, float depth, int light, Point... corners) {
        for (int i = 0; i < 4; i++) {
            vertex(pose, buffer, color, corners[i], depth, light, 0.0F, 0.0F, 1.0F);
        }
        for (int i = 3; i >= 0; i--) {
            vertex(pose, buffer, color, corners[i], -depth, light, 0.0F, 0.0F, -1.0F);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Texel color, Point at, float z, int light,
            float nx, float ny, float nz) {
        buffer.addVertex(pose, 0.5F + at.x() / 16.0F, 0.5F + at.y() / 16.0F, 0.5F + z / 16.0F)
                .setColor(0xFFFFFFFF)
                .setUv((color.x() + 0.5F) / 16.0F, (color.y() + 0.5F) / 16.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    private IrisBlades() {}
}

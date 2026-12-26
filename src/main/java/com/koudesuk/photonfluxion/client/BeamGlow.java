package com.koudesuk.photonfluxion.client;

import java.util.List;

import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The glowing shapes of beams and their end markers, shared by the world (Photon Detector) and the Photon Analyzer.
 * Each shape is a flat strip turned to face the viewer: a bright core fading out into a soft glow. The render type
 * (lightning) adds light, so overlapping shapes only brighten, and it culls back faces.
 */
public final class BeamGlow {
    public static final int CONDENSED_CORE = 0xE6F6FF;
    public static final int CONDENSED_GLOW = 0x33AAFF;
    public static final int WEAK_CORE = 0xFFF6DA;
    public static final int WEAK_GLOW = 0xFFE49A;
    public static final int SPARK_HEAD = 0xFFFBEA;
    public static final int SPARK_TAIL = 0xFFDD70;
    public static final int WASTED_CORE = 0xFFC8C8;
    public static final int WASTED = 0xFF5A5A;
    public static final int CUT_CORE = 0xFFFFFF;
    public static final int CUT_RAYS = 0xB98CFF;
    /** Between a hard light road and Liquid Photon. */
    public static final int ROAD_CORE = 0xFFFAD2;
    public static final int ROAD_GLOW = 0xF7D22E;

    private static final int DISC_SIDES = 12;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);

    /** Where the viewer looks from. */
    public interface Viewer {
        /** The direction from the viewer to {@code at} (any length). */
        Vec3 look(Vec3 at);

        /** Whether faces are sent from both sides, because {@link #look} may point the wrong way round. */
        boolean twoSided();
    }

    /** The world camera, at the origin of camera-relative coordinates: only the faces it sees are sent. */
    public static final Viewer CAMERA = cameraAt(Vec3.ZERO);

    /** The world camera at {@code eye} in the coordinates drawn in (a block entity renderer draws from its block). */
    public static Viewer cameraAt(Vec3 eye) {
        return new Viewer() {
            @Override
            public Vec3 look(Vec3 at) {
                return at.subtract(eye);
            }

            @Override
            public boolean twoSided() {
                return false;
            }
        };
    }

    /** An orthographic view along {@code axis}, either way round. */
    public static Viewer along(Vec3 axis) {
        return new Viewer() {
            @Override
            public Vec3 look(Vec3 at) {
                return axis;
            }

            @Override
            public boolean twoSided() {
                return true;
            }
        };
    }

    /**
     * Cross-section of a glowing line: the radius of its core and of its glow (blocks), and their colours (ARGB; the
     * alpha is how much light they add). The glow fades out to nothing at its edge.
     */
    public record Section(float core, float glow, int coreColor, int glowColor) {
        public Section scaled(float factor) {
            return new Section(core * factor, glow * factor, coreColor, glowColor);
        }

        public Section dimmed(float light) {
            return new Section(core, glow, ARGB.multiplyAlpha(coreColor, light), ARGB.multiplyAlpha(glowColor, light));
        }

        public Section tinted(int rgb) {
            return new Section(core, glow, ARGB.color(ARGB.alpha(coreColor), rgb), ARGB.color(ARGB.alpha(glowColor), rgb));
        }

        /** Wider and brighter by a passing pulse of {@code pulse} 0..1. */
        public Section pulsed(float pulse) {
            if (pulse <= 0.0F) {
                return this;
            }
            return new Section(core * (1.0F + 0.6F * pulse), glow * (1.0F + 0.5F * pulse),
                    brighten(coreColor, pulse, 1.0F), brighten(glowColor, pulse, 0.75F));
        }

        private static int brighten(int color, float pulse, float most) {
            float alpha = ARGB.alpha(color) / 255.0F;
            return color(color, Mth.lerp(pulse, alpha, Math.max(alpha, most)));
        }
    }

    /**
     * The resting look of a beam. {@code strength} 0..1 (log scaled flux) brightens it; an inactive beam (carrying
     * nothing) is the dim calibration guide. A condensed beam's glow is about as wide as the Condenser's lens.
     */
    public static Section beam(boolean condensed, float strength, boolean active) {
        if (condensed) {
            float core = active ? Mth.lerp(strength, 0.55F, 0.82F) : 0.25F;
            float glow = active ? Mth.lerp(strength, 0.16F, 0.38F) : 0.08F;
            return new Section(0.022F, 0.08F, color(CONDENSED_CORE, core), color(CONDENSED_GLOW, glow));
        }
        float core = active ? Mth.lerp(strength, 0.32F, 0.56F) : 0.2F;
        float glow = active ? Mth.lerp(strength, 0.08F, 0.2F) : 0.05F;
        return new Section(0.016F, 0.05F, color(WEAK_CORE, core), color(WEAK_GLOW, glow));
    }

    /** The way of a hard light road: brighter while the road is there. */
    public static Section road(boolean laid) {
        return new Section(0.03F, 0.12F, color(ROAD_CORE, laid ? 0.7F : 0.45F), color(ROAD_GLOW, laid ? 0.34F : 0.22F));
    }

    /** {@code rgb} with {@code alpha} 0..1. */
    public static int color(int rgb, float alpha) {
        return ARGB.color(Mth.clamp(Math.round(alpha * 255.0F), 0, 255), rgb);
    }

    /** A unit vector across {@code dir} that the viewer sees face on (the strip lies in the plane of both). */
    public static Vec3 side(Vec3 dir, Vec3 look) {
        Vec3 side = dir.cross(look);
        return side.lengthSqr() > 1.0E-12 ? side.normalize() : across(dir);
    }

    /** Any unit vector square to {@code dir}. */
    public static Vec3 across(Vec3 dir) {
        return dir.cross(Math.abs(dir.y) > 0.9 ? EAST : UP).normalize();
    }

    /** A straight glowing line through {@code points}. */
    public static void line(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, List<Vec3> points, Section section) {
        for (int i = 0; i + 1 < points.size(); i++) {
            strip(pose, buffer, viewer, points.get(i), points.get(i + 1), section, section);
        }
    }

    /**
     * One piece of glowing line from {@code a} to {@code b}, its cross-section changing from {@code from} to
     * {@code to}: five lanes across (glow edge, core edge, centre, core edge, glow edge).
     */
    public static void strip(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, Vec3 a, Vec3 b, Section from, Section to) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1.0E-8) {
            return;
        }
        Vec3 look = viewer.look(a);
        Vec3 side = side(dir.normalize(), look);
        float[] offsetsA = {-from.glow(), -from.core(), 0.0F, from.core(), from.glow()};
        float[] offsetsB = {-to.glow(), -to.core(), 0.0F, to.core(), to.glow()};
        int[] colorsA = lanes(from);
        int[] colorsB = lanes(to);
        for (int i = 0; i < 4; i++) {
            quad(pose, buffer, viewer, look,
                    a.add(side.scale(offsetsA[i])), colorsA[i], a.add(side.scale(offsetsA[i + 1])), colorsA[i + 1],
                    b.add(side.scale(offsetsB[i + 1])), colorsB[i + 1], b.add(side.scale(offsetsB[i])), colorsB[i]);
        }
    }

    private static int[] lanes(Section section) {
        int edge = ARGB.color(0, section.glowColor());
        return new int[] {edge, section.glowColor(), section.coreColor(), section.glowColor(), edge};
    }

    /**
     * A short streak from {@code tail} to {@code head}, {@code width} wide at its head: {@code headColor} along its middle
     * fading out to {@code edgeColor} (with no alpha) at its sides and its tail. Three lanes: it is only a speck.
     */
    public static void streak(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, Vec3 tail, Vec3 head, float width, int headColor,
            int edgeColor) {
        Vec3 dir = head.subtract(tail);
        if (dir.lengthSqr() < 1.0E-8) {
            return;
        }
        Vec3 look = viewer.look(head);
        Vec3 side = side(dir.normalize(), look);
        Vec3 headSide = side.scale(width);
        Vec3 tailSide = side.scale(width * 0.6F);
        int edge = ARGB.color(0, edgeColor);
        quad(pose, buffer, viewer, look, tail.subtract(tailSide), edge, tail, edge, head, headColor, head.subtract(headSide), edge);
        quad(pose, buffer, viewer, look, tail, edge, tail.add(tailSide), edge, head.add(headSide), edge, head, headColor);
    }

    // ---- end markers ------------------------------------------------------------------------------------------

    /**
     * Where a beam ends, at {@code at}, arriving along unit {@code arriving}. Received: a small soft glow in the beam's
     * colours that slowly breathes; wasted (blocked, out of range, unloaded, too many reflections): a red cross;
     * annihilated by a crossing beam: a flickering white-violet star. {@code time} (seconds) animates them; a fixed
     * time keeps them still.
     */
    public static void marker(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, BeamEnd end, boolean condensed, Vec3 at,
            Vec3 arriving, double time, float size, float light) {
        Vec3 look = viewer.look(at);
        if (look.lengthSqr() < 1.0E-8) {
            return;
        }
        look = look.normalize();
        Vec3 e1 = across(look);
        Vec3 e2 = look.cross(e1).normalize();
        // just in front of the face the beam ends on (a crossing ends in mid air)
        Vec3 center = end == BeamEnd.CROSSED ? at : at.subtract(arriving.scale(0.08 * size));
        Shape shape = new Shape(pose, buffer, viewer, viewer.look(center), center, e1, e2);
        switch (end) {
            case RECEIVED -> received(shape, condensed, time, size, light);
            case CROSSED -> crossed(shape, time, size, light);
            default -> wasted(shape, size, light);
        }
    }

    /** Where a marker is drawn: its centre and the two axes of the plane facing the viewer there. */
    private record Shape(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, Vec3 look, Vec3 center, Vec3 e1, Vec3 e2) {
        Vec3 out(double angle) {
            return e1.scale(Math.cos(angle)).add(e2.scale(Math.sin(angle)));
        }
    }

    private static void received(Shape shape, boolean condensed, double time, float size, float light) {
        float radius = (condensed ? 0.1F : 0.07F) * size * (1.0F + 0.1F * Mth.sin(time * Mth.TWO_PI / 2.4));
        int core = condensed ? CONDENSED_CORE : WEAK_CORE;
        int glow = condensed ? CONDENSED_GLOW : WEAK_GLOW;
        disc(shape, radius, color(core, 0.6F * light), color(glow, 0.32F * light));
    }

    /** A ball of light around {@code at}: white in the middle, sky blue like a condensed beam to its rim. */
    public static void ball(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, Vec3 at, float radius, float light) {
        Vec3 look = viewer.look(at);
        if (look.lengthSqr() < 1.0E-8) {
            return;
        }
        Vec3 e1 = across(look.normalize());
        Shape shape = new Shape(pose, buffer, viewer, look, at, e1, look.cross(e1).normalize());
        disc(shape, radius, color(CONDENSED_GLOW, light), color(CONDENSED_GLOW, 0.7F * light));
        disc(shape, radius * 0.75F, color(0xFFFFFF, light), color(CONDENSED_CORE, 0.85F * light));
    }

    /** Where a hard light road ends: a glow like that of a beam that arrives, in the colour of the road. */
    public static void roadEnd(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, Vec3 at, Vec3 arriving, float light) {
        Vec3 look = viewer.look(at);
        if (look.lengthSqr() < 1.0E-8) {
            return;
        }
        Vec3 e1 = across(look.normalize());
        Vec3 center = at.subtract(arriving.scale(0.08));
        disc(new Shape(pose, buffer, viewer, viewer.look(center), center, e1, look.cross(e1).normalize()), 0.16F,
                color(ROAD_CORE, 0.8F * light), color(ROAD_GLOW, 0.45F * light));
    }

    private static void wasted(Shape shape, float size, float light) {
        disc(shape, 0.12F * size, color(WASTED, 0.3F * light), color(WASTED, 0.15F * light));
        for (int i = 0; i < 4; i++) {
            ray(shape, Math.PI / 4.0 + i * Math.PI / 2.0, 0.2F * size, 0.035F * size, WASTED_CORE, WASTED, 0.85F * light);
        }
    }

    private static void crossed(Shape shape, double time, float size, float light) {
        disc(shape, 0.11F * size, color(CUT_CORE, 0.85F * light), color(CUT_RAYS, 0.5F * light));
        long frame = (long) Math.floor(time * 12.0);
        double turn = Math.toRadians(time * 40.0);
        for (int i = 0; i < 6; i++) {
            float flicker = (float) unit(mix(frame * 6L + i));
            ray(shape, turn + i * Math.PI / 3.0, (0.14F + 0.18F * flicker) * size, 0.03F * size, CUT_CORE, CUT_RAYS, light);
        }
    }

    /** A ray from the centre out along {@code angle} in the plane facing the viewer, fading to its tip. */
    private static void ray(Shape shape, double angle, float length, float width, int core, int glow, float light) {
        Section base = new Section(width * 0.35F, width, color(core, 0.9F * light), color(glow, 0.6F * light));
        Section tip = new Section(width * 0.1F, width * 0.3F, ARGB.color(0, core), ARGB.color(0, glow));
        strip(shape.pose(), shape.buffer(), shape.viewer(), shape.center(), shape.center().add(shape.out(angle).scale(length)), base, tip);
    }

    /** A round glow facing the viewer: {@code centerColor} in the middle, {@code ringColor} at 40 %, nothing at the rim. */
    private static void disc(Shape shape, float radius, int centerColor, int ringColor) {
        int rim = ARGB.color(0, ringColor);
        Vec3 center = shape.center();
        Vec3 innerLast = center.add(shape.e1().scale(radius * 0.4F));
        Vec3 outerLast = center.add(shape.e1().scale(radius));
        for (int i = 1; i <= DISC_SIDES; i++) {
            Vec3 out = shape.out(i * Mth.TWO_PI / DISC_SIDES);
            Vec3 inner = center.add(out.scale(radius * 0.4F));
            Vec3 outer = center.add(out.scale(radius));
            // the inner quad is a triangle: its first two corners are both the centre
            quad(shape.pose(), shape.buffer(), shape.viewer(), shape.look(),
                    center, centerColor, center, centerColor, inner, ringColor, innerLast, ringColor);
            quad(shape.pose(), shape.buffer(), shape.viewer(), shape.look(),
                    innerLast, ringColor, inner, ringColor, outer, rim, outerLast, rim);
            innerLast = inner;
            outerLast = outer;
        }
    }

    /**
     * A quad, sent only with the winding the viewer sees as its front (anticlockwise: its normal points back at the
     * viewer, as for vanilla particles), or both ways round for a two-sided viewer.
     */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Viewer viewer, Vec3 look, Vec3 p0, int c0, Vec3 p1, int c1,
            Vec3 p2, int c2, Vec3 p3, int c3) {
        // the cross product of the diagonals is the quad's normal (also when two corners are the same point)
        boolean front = p2.subtract(p0).cross(p3.subtract(p1)).dot(look) < 0.0;
        if (front || viewer.twoSided()) {
            vertex(pose, buffer, p0, c0);
            vertex(pose, buffer, p1, c1);
            vertex(pose, buffer, p2, c2);
            vertex(pose, buffer, p3, c3);
        }
        if (!front || viewer.twoSided()) {
            vertex(pose, buffer, p3, c3);
            vertex(pose, buffer, p2, c2);
            vertex(pose, buffer, p1, c1);
            vertex(pose, buffer, p0, c0);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 p, int color) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color);
    }

    // ---- stateless randomness ---------------------------------------------------------------------------------

    /** SplitMix64 finaliser: a well spread hash of {@code z}. */
    public static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** A hash as a number in [0, 1). */
    public static double unit(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }

    /** A stable seed for a beam: where it starts. */
    public static long seed(Vec3 origin) {
        return mix(Double.doubleToLongBits(origin.x) * 31L + Double.doubleToLongBits(origin.y)) ^ mix(Double.doubleToLongBits(origin.z));
    }

    private BeamGlow() {}
}

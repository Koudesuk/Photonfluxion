package com.koudesuk.photonfluxion.client;

import java.util.Arrays;
import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload.Kind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Draws the beams a Photon Detector shows. Condensed beams are a near-white core in a sky blue glow with pulses
 * running along them; weak beams are a faint core with white-yellow sparks drifting along it like specks in a stream.
 * Stronger beams glow brighter and carry more sparks. Each path ends in a marker for how it ends (see
 * {@link BeamGlow#marker}). The way of a hard light road looks like a condensed beam in the colour of the road; its pulses
 * tell which way it goes before there is any road.
 * <p>
 * Nothing here keeps state between frames: a pulse or spark is worked out from the time and a hash of its beam, so the
 * picture stays the same when a new snapshot arrives. Data is copied into the level render state during extraction
 * and submitted as custom geometry, following the 26.1 extract/submit split.
 */
public final class BeamRenderer {
    private record Frame(List<BeamSnapshotPayload.Beam> beams, double time) {}

    private static final ContextKey<Frame> BEAMS = new ContextKey<>(Photonfluxion.id("beams"));

    /** Pulses of a condensed beam and waves of a hard light road: blocks per second, and blocks from one to the next. */
    public static final double PULSE_SPEED = 8.0;
    public static final double PULSE_SPACING = 4.0;
    /** A pulse's brightness by distance from its head (+ = ahead of it): a sharp front and a long fading tail. */
    private static final double[] PULSE_AT = {-1.8, -1.0, -0.4, 0.0, 0.25};
    private static final double[] PULSE_LIGHT = {0.0, 0.15, 0.45, 1.0, 0.0};

    private static final int MAX_SPARKS = 2048;
    private static final int MAX_SPARKS_PER_SEGMENT = 96;
    /** Sparks thin out past this distance (blocks) and are gone at {@link #SPARK_RANGE}. */
    private static final double SPARK_DETAIL = 24.0;
    private static final double SPARK_RANGE = 64.0;
    private static final double STREAK_SECONDS = 0.07;
    private static final float SPARK_WIDTH = 0.014F;
    /**
     * A weak beam's core is cut into pieces about this long near the camera. The render type sorts its quads by
     * distance, and long pieces would sort wrongly against the sparks around them and hide the ones behind.
     */
    private static final double SPARK_PIECE = 0.5;
    private static final float GUIDE_LIGHT = 0.35F;
    /** Pulses on the way of a road that is not there. */
    private static final float ROAD_GUIDE_PULSE = 0.6F;

    public static void extract(ExtractLevelRenderStateEvent event) {
        List<BeamSnapshotPayload.Beam> beams = ClientBeamCache.visible();
        if (!beams.isEmpty()) {
            event.getRenderState().setRenderData(BEAMS, new Frame(beams, Util.getNanos() * 1.0E-9));
        }
    }

    public static void submit(SubmitCustomGeometryEvent event) {
        Frame frame = event.getLevelRenderState().getRenderData(BEAMS);
        if (frame == null) {
            return;
        }
        // camera-relative in double precision before narrowing to float (no jitter far from the origin)
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.lightning(), (pose, buffer) -> {
            int sparks = MAX_SPARKS;
            for (BeamSnapshotPayload.Beam beam : frame.beams()) {
                sparks = beam(pose, buffer, beam, camera, frame.time(), sparks);
            }
        });
    }

    /** Draws one beam; returns how many sparks may still be drawn this frame. */
    private static int beam(PoseStack.Pose pose, VertexConsumer buffer, BeamSnapshotPayload.Beam beam, Vec3 camera, double time,
            int sparks) {
        List<Vec3> points = beam.points();
        if (points.size() < 2) {
            return sparks;
        }
        long seed = BeamGlow.seed(points.getFirst());
        float strength = beam.strength() / (float) BeamSnapshotPayload.FULL_STRENGTH;
        boolean road = beam.kind() == Kind.ROAD;
        boolean condensed = beam.kind() == Kind.CONDENSED;
        BeamGlow.Section rest = road ? BeamGlow.road(beam.active()) : BeamGlow.beam(condensed, strength, beam.active());
        float pulse = switch (beam.kind()) {
            case WEAK -> 0.0F;
            case CONDENSED -> beam.active() ? Mth.lerp(strength, 0.4F, 1.0F) : 0.0F;
            case ROAD -> beam.active() ? 1.0F : ROAD_GUIDE_PULSE;
        };
        boolean sparkling = beam.kind() == Kind.WEAK && beam.active();
        double head = BeamGlow.unit(seed) * PULSE_SPACING + time * PULSE_SPEED;

        double walked = 0.0;
        Vec3 arriving = Vec3.ZERO;
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i).subtract(camera);
            Vec3 b = points.get(i + 1).subtract(camera);
            double length = a.distanceTo(b);
            if (length < 1.0E-4) {
                continue;
            }
            arriving = b.subtract(a).scale(1.0 / length);
            double distance = distanceFromCamera(a, b);
            double piece = sparkling && distance < SPARK_RANGE ? Math.max(SPARK_PIECE, distance / 16.0) : Double.POSITIVE_INFINITY;
            leg(pose, buffer, a, arriving, length, piece, rest, pulse, walked, head);
            if (sparkling) {
                sparks = sparks(pose, buffer, a, arriving, length, distance, strength, BeamGlow.mix(seed + i), time, sparks);
            }
            walked += length;
        }
        Vec3 end = points.getLast().subtract(camera);
        if (road) {
            BeamGlow.roadEnd(pose, buffer, BeamGlow.CAMERA, end, arriving, beam.active() ? 1.0F : ROAD_GUIDE_PULSE);
        } else if (arriving.lengthSqr() > 0.0) {
            BeamGlow.marker(pose, buffer, BeamGlow.CAMERA, beam.end(), condensed, end, arriving, time, 1.0F,
                    beam.active() ? 1.0F : GUIDE_LIGHT);
        }
        return sparks;
    }

    /**
     * One straight leg, {@code walked} blocks along the path, cut wherever a pulse changes its brightness (pulses run
     * on across mirrors) and into pieces of at most {@code piece} blocks.
     */
    private static void leg(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 dir, double length, double piece,
            BeamGlow.Section rest, float pulse, double walked, double head) {
        int pieces = Double.isInfinite(piece) ? 1 : Math.max(1, (int) Math.ceil(length / piece));
        DoubleArrayList knots = new DoubleArrayList(pieces + 1);
        for (int i = 0; i <= pieces; i++) {
            knots.add(length * i / pieces);
        }
        if (pulse > 0.0F) {
            pulseKnots(walked, length, head, knots);
        }
        double[] cuts = knots.toDoubleArray();
        Arrays.sort(cuts);
        Vec3 from = a;
        BeamGlow.Section fromSection = rest.pulsed(pulse * pulseLight(walked, head));
        for (int i = 1; i < cuts.length; i++) {
            if (cuts[i] - cuts[i - 1] < 1.0E-4) {
                continue;
            }
            Vec3 to = a.add(dir.scale(cuts[i]));
            BeamGlow.Section toSection = rest.pulsed(pulse * pulseLight(walked + cuts[i], head));
            BeamGlow.strip(pose, buffer, BeamGlow.CAMERA, from, to, fromSection, toSection);
            from = to;
            fromSection = toSection;
        }
    }

    /** Adds the profile knots of every pulse that lie inside this leg, as distances from its start. */
    private static void pulseKnots(double walked, double length, double head, DoubleArrayList into) {
        long first = (long) Math.ceil((walked - PULSE_AT[PULSE_AT.length - 1] - head) / PULSE_SPACING);
        long last = (long) Math.floor((walked + length - PULSE_AT[0] - head) / PULSE_SPACING);
        for (long k = first; k <= last; k++) {
            double pulseHead = head + k * PULSE_SPACING - walked;
            for (double offset : PULSE_AT) {
                double knot = pulseHead + offset;
                if (knot > 0.0 && knot < length) {
                    into.add(knot);
                }
            }
        }
    }

    /** How much pulse light lies {@code along} blocks down the path: 0..1 (pulses are further apart than they are long). */
    public static float pulseLight(double along, double head) {
        // how far ahead of the last pulse head this point is; the next head is one spacing further on
        double ahead = (along - head) % PULSE_SPACING;
        if (ahead < 0.0) {
            ahead += PULSE_SPACING;
        }
        return (float) (profile(ahead) + profile(ahead - PULSE_SPACING));
    }

    private static double profile(double x) {
        if (x <= PULSE_AT[0] || x >= PULSE_AT[PULSE_AT.length - 1]) {
            return 0.0;
        }
        int i = 1;
        while (x > PULSE_AT[i]) {
            i++;
        }
        double t = (x - PULSE_AT[i - 1]) / (PULSE_AT[i] - PULSE_AT[i - 1]);
        return Mth.lerp(t, PULSE_LIGHT[i - 1], PULSE_LIGHT[i]);
    }

    // ---- sparks of weak beams ---------------------------------------------------------------------------------

    /**
     * The sparks of one leg: more for stronger beams, fewer with distance. Each spark slot lives one life after another;
     * every life starts somewhere else along the leg with its own speed, meander and brightness.
     */
    private static int sparks(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 dir, double length, double distance,
            float strength, long seed, double time, int left) {
        double detail = Mth.clamp((SPARK_RANGE - distance) / (SPARK_RANGE - SPARK_DETAIL), 0.0, 1.0);
        double wanted = Math.min(MAX_SPARKS_PER_SEGMENT, Mth.lerp(strength, 0.5, 3.0) * length * detail);
        int count = Math.min(left, (int) Math.ceil(wanted));
        if (count <= 0) {
            return left;
        }
        Vec3 e1 = BeamGlow.across(dir);
        Vec3 e2 = dir.cross(e1);
        for (int slot = 0; slot < count; slot++) {
            // the last slot fades in and out as the count changes with distance
            float fade = (float) Math.min(1.0, wanted - slot);
            spark(pose, buffer, a, dir, e1, e2, length, BeamGlow.mix(seed ^ slot * 0x9E3779B97F4A7C15L), time, fade);
        }
        return left - count;
    }

    private static void spark(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 dir, Vec3 e1, Vec3 e2, double length, long slot,
            double time, float fade) {
        double life = 0.7 + 0.8 * BeamGlow.unit(slot);
        double lives = time / life + BeamGlow.unit(BeamGlow.mix(slot + 1));
        long n = (long) Math.floor(lives);
        double age = (lives - n) * life;
        long h = BeamGlow.mix(slot + n * 0x632BE59BD9B4E019L);
        Drift drift = new Drift(BeamGlow.unit(h) * length, 1.2 + 2.6 * r(h, 1), 0.02 + 0.07 * r(h, 2),
                2.5 + 4.0 * r(h, 3), 2.5 + 4.0 * r(h, 4), Mth.TWO_PI * r(h, 5), Mth.TWO_PI * r(h, 6));
        double along = drift.along(age);
        double light = Math.sin(Math.PI * age / life) * (0.55 + 0.45 * r(h, 7)) * fade * Math.min(1.0, (length - along) / 0.4);
        if (light <= 0.01) {
            return;
        }
        Vec3 head = drift.at(a, dir, e1, e2, age);
        Vec3 tail = drift.at(a, dir, e1, e2, Math.max(0.0, age - STREAK_SECONDS));
        BeamGlow.streak(pose, buffer, BeamGlow.CAMERA, tail, head, SPARK_WIDTH, BeamGlow.color(BeamGlow.SPARK_HEAD, 0.9F * (float) light),
                BeamGlow.SPARK_TAIL);
    }

    private static double r(long hash, int index) {
        return BeamGlow.unit(BeamGlow.mix(hash + index));
    }

    /** One life of a spark: where it starts along the leg, how fast it flows, how it meanders around the axis. */
    private record Drift(double start, double speed, double sway, double rate1, double rate2, double phase1, double phase2) {
        double along(double age) {
            return start + speed * age;
        }

        Vec3 at(Vec3 a, Vec3 dir, Vec3 e1, Vec3 e2, double age) {
            return a.add(dir.scale(along(age)))
                    .add(e1.scale(sway * Math.sin(rate1 * age + phase1)))
                    .add(e2.scale(sway * Math.sin(rate2 * age + phase2)));
        }
    }

    /** Distance from the camera (the origin) to the segment from {@code a} to {@code b}. */
    private static double distanceFromCamera(Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = Mth.clamp(-a.dot(ab) / ab.lengthSqr(), 0.0, 1.0);
        return a.add(ab.scale(t)).length();
    }

    // ---- plain segments (Photon Activator lasers, Analyzer outlines) ----------------------------------------------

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

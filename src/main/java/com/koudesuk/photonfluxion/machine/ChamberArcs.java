package com.koudesuk.photonfluxion.machine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.ChamberStructure;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The electric arcs of a working Collision Chamber. The server sends the chamber's power as a quantized intensity
 * {@link #level}; each client eases towards it and strikes arcs at random (a Poisson process) at a rate that follows
 * it. Some arcs crawl over the receiver's surface, some discharge outward into the air: more of those, the more
 * power. Nothing here touches client classes; the client ticks it, plays each new arc's sound and its renderer draws
 * {@link #arcs()}.
 * <p>
 * Intensity {@code x = 1 + log10(P / ref) / 4}, clamped 0..1.5: 1 at {@code ref} FE/t (one maxed Photon Condenser
 * pair colliding head-on), a quarter more for each tenfold more power.
 */
public final class ChamberArcs {
    public static final double MAX_INTENSITY = 1.5;
    /** Sync steps per unit of intensity: a step is a power change of about 33 %, so updates stay rare. */
    private static final int STEPS = 32;
    public static final int MAX_LEVEL = 1 + (int) Math.round(MAX_INTENSITY * STEPS);
    private static final double TICK_SECONDS = 0.05;
    /** Share of the way to a new intensity covered every tick: about 95 % after one second. */
    private static final double EASE = 1.0 - Math.exp(-3.0 * TICK_SECONDS);
    private static final int MAX_ARCS = 8;
    /** Arcs per second above which each arc's sound gets quieter, so many arcs do not add up to a din. */
    private static final double QUIET_RATE = 0.93;

    /**
     * One arc: its path (points relative to the controller cell), the branches off it, whether it discharges outward
     * (else it crawls over the receiver), the tick it struck, how many ticks it lasts, and its sound's volume and pitch.
     */
    public record Arc(List<Vec3> points, List<List<Vec3>> branches, boolean outward, long born, int life, long seed, float volume,
            float pitch) {}

    private final List<Arc> arcs = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private double intensity;
    private boolean started;
    private long tick;

    // ---- the scale, shared by the server (sync level) and the client ------------------------------------------

    /** The sync level of {@code generated} FE/t: 0 = no arcs, 1..{@link #MAX_LEVEL} = intensity 0..1.5. */
    public static int level(double generated, double reference) {
        if (generated <= 0.0 || reference <= 0.0) {
            return 0;
        }
        double x = Mth.clamp(1.0 + Math.log10(generated / reference) / 4.0, 0.0, MAX_INTENSITY);
        return 1 + (int) Math.round(x * STEPS);
    }

    public static double intensity(int level) {
        return Math.max(0, level - 1) / (double) STEPS;
    }

    /** Arcs per second: 0.5 at intensity 0, 1.35 at 1, 2.22 at 1.5. */
    public static double rate(double intensity) {
        return 0.5 * Math.pow(2.22 / 0.5, intensity / MAX_INTENSITY);
    }

    /** Share of the arcs that discharge outward: 15 % at intensity 0, 35 % at 1.5. */
    public static double outwardShare(double intensity) {
        return Mth.lerp(intensity / MAX_INTENSITY, 0.15, 0.35);
    }

    /** Gain of each arc's sound at {@code rate} arcs per second: 1 up to 0.93/s, then sqrt(0.93 / rate) (-3.8 dB at 2.22/s). */
    public static double soundGain(double rate) {
        return Math.sqrt(Math.min(1.0, QUIET_RATE / rate));
    }

    // ---- client state ---------------------------------------------------------------------------------------------

    /**
     * One client tick at sync {@code level}: eases the intensity (jumping straight to it on the very first tick, so a
     * chamber coming into view does not spin up), lets finished arcs go and maybe strikes a new one, which it returns
     * (its sound is to be played) or null.
     */
    public @Nullable Arc tick(int level) {
        tick++;
        arcs.removeIf(arc -> tick - arc.born() >= arc.life());
        double target = intensity(level);
        intensity = started ? intensity + (target - intensity) * EASE : target;
        started = true;
        if (level <= 0 || arcs.size() >= MAX_ARCS || random.nextDouble() >= 1.0 - Math.exp(-rate(intensity) * TICK_SECONDS)) {
            return null;
        }
        Arc arc = strike(random.nextDouble() < outwardShare(intensity));
        arcs.add(arc);
        return arc;
    }

    public List<Arc> arcs() {
        return Collections.unmodifiableList(arcs);
    }

    /** The eased intensity, 0..1.5. */
    public double intensity() {
        return intensity;
    }

    /** The arc clock in ticks, {@code partialTick} into the current one. */
    public double clock(float partialTick) {
        return tick + partialTick;
    }

    /** A new arc; its sound is -12..-6 dB, quieter as arcs come faster, its pitch within 9 % either way. */
    private Arc strike(boolean outward) {
        List<List<Vec3>> branches = new ArrayList<>();
        List<Vec3> points = outward ? discharge(unit(), branches) : crawl(unit());
        float volume = (float) (Math.pow(10.0, (-12.0 + 6.0 * random.nextDouble()) / 20.0) * soundGain(rate(intensity)));
        float pitch = (float) (0.91 + 0.18 * random.nextDouble());
        return new Arc(List.copyOf(points), List.copyOf(branches), outward, tick, 4 + random.nextInt(3), random.nextLong(), volume,
                pitch);
    }

    /** Over the receiver, from one point of its surface to another 20-50 degrees away, jittering just above its faces. */
    private List<Vec3> crawl(Vec3 start) {
        // a random axis square to the start: any square one, turned about the start by a random angle
        Vec3 axis = turn(across(start), start, Mth.TWO_PI * random.nextDouble());
        double span = Math.toRadians(20.0 + 30.0 * random.nextDouble());
        int segments = 10 + random.nextInt(5);
        List<Vec3> points = new ArrayList<>(segments + 1);
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            Vec3 dir = turn(start, axis, span * t);
            if (i > 0 && i < segments) {
                dir = dir.add(gaussian(0.035)).normalize();
            }
            points.add(onSurface(dir, 0.02 + 0.04 * random.nextDouble()));
        }
        return points;
    }

    /** Outward from the receiver's surface into the air, wandering further off the further it gets, with a branch or two. */
    private List<Vec3> discharge(Vec3 start, List<List<Vec3>> branches) {
        Vec3 dir = start.add(gaussian(0.35)).normalize();
        if (dir.dot(start) < 0.3) {
            dir = start;
        }
        List<Vec3> points = wander(onSurface(start, 0.0), dir, 0.45 + 0.5 * random.nextDouble(), 8 + random.nextInt(3), 0.045);
        int count = random.nextInt(3);
        for (int i = 0; i < count; i++) {
            Vec3 from = points.get(2 + random.nextInt(points.size() - 4));
            branches.add(List.copyOf(wander(from, dir.add(gaussian(0.6)).normalize(), 0.15 + 0.2 * random.nextDouble(), 4, 0.03)));
        }
        return points;
    }

    /** A jagged line {@code length} long along {@code dir}: each step strays a little further sideways. */
    private List<Vec3> wander(Vec3 from, Vec3 dir, double length, int segments, double sway) {
        Vec3 e1 = across(dir);
        Vec3 e2 = dir.cross(e1);
        double off1 = 0.0;
        double off2 = 0.0;
        List<Vec3> points = new ArrayList<>(segments + 1);
        points.add(from);
        for (int i = 1; i <= segments; i++) {
            off1 += random.nextGaussian() * sway;
            off2 += random.nextGaussian() * sway;
            points.add(from.add(dir.scale(length * i / segments)).add(e1.scale(off1)).add(e2.scale(off2)));
        }
        return points;
    }

    /** The point {@code lift} blocks above the receiver's surface in direction {@code dir} from its center. */
    private static Vec3 onSurface(Vec3 dir, double lift) {
        return ChamberStructure.RECEIVER_OFFSET.add(dir.scale(ChamberStructure.receiverSurface(dir) + lift));
    }

    /** {@code v} turned by {@code angle} about {@code axis} (unit, square to {@code v}). */
    private static Vec3 turn(Vec3 v, Vec3 axis, double angle) {
        return v.scale(Math.cos(angle)).add(axis.cross(v).scale(Math.sin(angle)));
    }

    private static Vec3 across(Vec3 dir) {
        return dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
    }

    /** A random direction, every one as likely. */
    private Vec3 unit() {
        Vec3 v;
        do {
            v = gaussian(1.0);
        } while (v.lengthSqr() < 1.0E-6);
        return v.normalize();
    }

    private Vec3 gaussian(double scale) {
        return new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(scale);
    }
}

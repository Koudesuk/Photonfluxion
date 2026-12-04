package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.compat.claims.ClaimProtection;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Condensed beams that touch outside a Collision Chamber annihilate each other, at any angle: both end where they
 * meet, nothing downstream receives them, and the meeting point throws sparks that burn living things nearby.
 * <p>
 * Resolved once per tick, after every emitter has fired, from the full traced paths; each emitter applies its cut
 * when it fires on the next tick. A beam ends at the first point where it meets a beam that really reaches that
 * point, so a beam already cut upstream cuts nothing further on. Only meetings inside a block that handles beams do
 * not count (mirror, condenser, and the whole chamber, where colliding is the point): several beams may share a
 * mirror or a receiver, but beams that touch before they get in annihilate like any others.
 * <p>
 * A meeting also counts only where the owners of both beams may act (FTB Chunks, Open Parties and Claims), so nobody
 * can cut the beams inside someone else's claim with a beam of their own; nor in a chunk that is not loaded.
 */
public final class BeamCrossings {
    /** Condensed beams are drawn 0.06 thick, so two of them visibly touch when their axes come this close. */
    private static final double TOUCH = 0.12;
    private static final int SPARK_INTERVAL = 2;
    /** Ticks between two crackles of the steady annihilation sound. */
    private static final int CRACKLE_INTERVAL = 10;

    /** One straight leg of a beam; {@code offset} is the path length before it. */
    private record Leg(Vec3 from, Vec3 dir, double length, double offset) {
        Vec3 at(double s) {
            return from.add(dir.scale(s));
        }
    }

    /** The legs of one path, the box around them grown by {@link #TOUCH}, and the owner of the beam. */
    private record Shape(List<Leg> legs, AABB bounds, @Nullable UUID owner) {}

    private record Beam(BeamEmitterBlockEntity emitter, Shape shape) {}

    /** Beams {@code a} and {@code b} touch at {@code point}, {@code atA} and {@code atB} along their paths. */
    private record Meeting(int a, int b, double atA, double atB, Vec3 point) {}

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Beam> beams = new ArrayList<>();
        for (BeamEmitterBlockEntity emitter : ActiveBeams.in(level)) {
            BeamPath traced = emitter.tracedPath();
            boolean live = traced != null && emitter.beamKind() == BeamKind.CONDENSED && emitter.emittedFlux() > 0;
            if (live && PhotonConfig.BEAM_CROSSING_ENABLED.getAsBoolean()) {
                beams.add(beam(emitter, traced));
            } else {
                emitter.cutBeamAt(Double.POSITIVE_INFINITY);
            }
        }
        List<Meeting> meetings = meetings(level, beams.stream().map(Beam::shape).toList());
        double[] cut = resolve(beams.size(), meetings);
        for (int i = 0; i < beams.size(); i++) {
            beams.get(i).emitter().cutBeamAt(cut[i]);
        }
        for (Meeting m : meetings) {
            if (cut[m.a()] == m.atA() && cut[m.b()] == m.atB()) {
                sparks(level, m.point(), beams.get(m.a()).emitter(), beams.get(m.b()).emitter());
            }
        }
    }

    /**
     * Where each of these full condensed paths would end when they all shine at once, by the very rules the live
     * beams follow every tick (infinity = not cut); {@code owners} holds the owner of each path. Nothing happens in
     * the world: the Photon Analyzer previews with it.
     */
    public static double[] cuts(ServerLevel level, List<BeamPath> paths, List<@Nullable UUID> owners) {
        if (!PhotonConfig.BEAM_CROSSING_ENABLED.getAsBoolean()) {
            double[] none = new double[paths.size()];
            Arrays.fill(none, Double.POSITIVE_INFINITY);
            return none;
        }
        List<Shape> shapes = new ArrayList<>(paths.size());
        for (int i = 0; i < paths.size(); i++) {
            shapes.add(shape(paths.get(i), owners.get(i)));
        }
        return resolve(paths.size(), meetings(level, shapes));
    }

    private static Beam beam(BeamEmitterBlockEntity emitter, BeamPath path) {
        return new Beam(emitter, shape(path, emitter.owner()));
    }

    private static Shape shape(BeamPath path, @Nullable UUID owner) {
        List<Vec3> points = path.points();
        List<Leg> legs = new ArrayList<>();
        AABB bounds = new AABB(points.getFirst(), points.getFirst());
        double offset = 0.0;
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            double length = a.distanceTo(b);
            legs.add(new Leg(a, b.subtract(a).normalize(), length, offset));
            bounds = bounds.minmax(new AABB(a, b));
            offset += length;
        }
        return new Shape(legs, bounds.inflate(TOUCH), owner);
    }

    /**
     * Every meeting of every pair of beams. Sweep and prune: with the beams sorted by the west edge of their box, the
     * pairs worth testing for {@code a} are the ones that start before its box ends, so beams of far apart bases (a
     * whole server's in one level) are never compared at all.
     */
    private static List<Meeting> meetings(ServerLevel level, List<Shape> beams) {
        int[] order = IntStream.range(0, beams.size()).boxed()
                .sorted(Comparator.comparingDouble(i -> beams.get(i).bounds().minX))
                .mapToInt(Integer::intValue)
                .toArray();
        List<Meeting> meetings = new ArrayList<>();
        for (int i = 0; i < order.length; i++) {
            AABB box = beams.get(order[i]).bounds();
            for (int j = i + 1; j < order.length && beams.get(order[j]).bounds().minX <= box.maxX; j++) {
                if (box.intersects(beams.get(order[j]).bounds())) {
                    meet(level, order[i], order[j], beams, meetings);
                }
            }
        }
        return meetings;
    }

    /** Adds the meetings of beams {@code a} and {@code b}: every pair of their legs that comes within {@link #TOUCH}. */
    private static void meet(ServerLevel level, int a, int b, List<Shape> beams, List<Meeting> meetings) {
        Shape sa = beams.get(a);
        Shape sb = beams.get(b);
        for (Leg la : sa.legs()) {
            for (Leg lb : sb.legs()) {
                double[] st = approach(la, lb);
                if (st == null) {
                    continue;
                }
                Vec3 point = la.at(st[0]).add(lb.at(st[1])).scale(0.5);
                if (counts(level, BlockPos.containing(point), sa.owner(), sb.owner())) {
                    meetings.add(new Meeting(a, b, la.offset() + st[0], lb.offset() + st[1], point));
                }
            }
        }
    }

    /**
     * Whether two beams annihilate where they touch in {@code cell}: not inside a block that handles beams, not in a
     * chunk that is not loaded (a path may be a few ticks old), and only where both owners may act.
     */
    private static boolean counts(ServerLevel level, BlockPos cell, @Nullable UUID ownerA, @Nullable UUID ownerB) {
        return level.isLoaded(cell)
                && !(level.getBlockState(cell).getBlock() instanceof BeamInteractor)
                && ClaimProtection.mayAffect(level, ownerA, cell)
                && ClaimProtection.mayAffect(level, ownerB, cell);
    }

    /**
     * Closest approach of two legs, as distances {s, t} along each, or null when they stay farther apart than
     * {@link #TOUCH}. Parallel legs that overlap meet where both beams arrive soonest: the start of the overlap when
     * they run the same way, the point where the two beam fronts would meet when they run head-on.
     */
    private static double @Nullable [] approach(Leg a, Leg b) {
        Vec3 r = a.from().subtract(b.from());
        double k = a.dir().dot(b.dir());
        double c = a.dir().dot(r);
        double f = b.dir().dot(r);
        double s;
        double t;
        if (1.0 - k * k > 1.0E-9) {
            s = Mth.clamp((k * f - c) / (1.0 - k * k), 0.0, a.length());
            t = k * s + f;
            if (t < 0.0) {
                t = 0.0;
                s = Mth.clamp(-c, 0.0, a.length());
            } else if (t > b.length()) {
                t = b.length();
                s = Mth.clamp(k * b.length() - c, 0.0, a.length());
            }
        } else {
            // along a, b sits at t = f + k * s with k = +-1: keep the stretch where both legs exist
            double lo = Math.max(0.0, k > 0.0 ? -f : f - b.length());
            double hi = Math.min(a.length(), k > 0.0 ? b.length() - f : f);
            if (lo > hi) {
                return null;
            }
            s = k > 0.0 ? lo : Mth.clamp((b.offset() + f - a.offset()) / 2.0, lo, hi);
            t = Mth.clamp(f + k * s, 0.0, b.length());
        }
        return a.at(s).distanceToSqr(b.at(t)) <= TOUCH * TOUCH ? new double[] {s, t} : null;
    }

    /**
     * Where each beam ends (infinity = it is not cut): at its first meeting with a beam that reaches that point.
     * Repeated until nothing changes, since a cut can free the beams it no longer reaches.
     */
    private static double[] resolve(int n, List<Meeting> meetings) {
        double[] cut = new double[n];
        Arrays.fill(cut, Double.POSITIVE_INFINITY);
        for (int round = 0; round <= n; round++) {
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                double first = Double.POSITIVE_INFINITY;
                for (Meeting m : meetings) {
                    if (m.a() == i && m.atB() <= cut[m.b()]) {
                        first = Math.min(first, m.atA());
                    } else if (m.b() == i && m.atA() <= cut[m.a()]) {
                        first = Math.min(first, m.atB());
                    }
                }
                changed |= first != cut[i];
                cut[i] = first;
            }
            if (!changed) {
                break;
            }
        }
        return cut;
    }

    private static void sparks(ServerLevel level, Vec3 p, BeamEmitterBlockEntity a, BeamEmitterBlockEntity b) {
        long time = level.getGameTime();
        if (time % SPARK_INTERVAL == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 6, 0.2, 0.2, 0.2, 0.15);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.05);
        }
        if (time % CRACKLE_INTERVAL == 0) {
            level.playSound(null, p.x, p.y, p.z, ModSounds.BEAM_CROSSING.get(), SoundSource.BLOCKS, 0.6F,
                    0.8F + 0.4F * level.getRandom().nextFloat());
        }
        if (time % PhotonConfig.BEAM_CROSSING_INTERVAL.getAsInt() == 0) {
            level.playSound(null, p.x, p.y, p.z, ModSounds.BEAM_CROSSING_BURST.get(), SoundSource.BLOCKS, 0.2F, 1.8F);
            if (BeamDamage.appliesTo(BeamKind.CONDENSED)) {
                BeamDamage.burst(level, p, PhotonConfig.BEAM_CROSSING_RADIUS.get(), a.owner(), b.owner());
            }
            reportCrossing(level, a.owner());
            reportCrossing(level, b.owner());
        }
    }

    /** Feeds the hidden advancement photonfluxion:main/dont_cross_the_streams; the beam's owner must be online. */
    private static void reportCrossing(ServerLevel level, @Nullable UUID owner) {
        ServerPlayer player = owner != null ? level.getServer().getPlayerList().getPlayer(owner) : null;
        if (player != null) {
            ModTriggers.BEAMS_CROSSED.get().trigger(player);
        }
    }

    private BeamCrossings() {}
}

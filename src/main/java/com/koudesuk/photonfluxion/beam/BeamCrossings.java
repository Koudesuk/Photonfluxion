package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.compat.claims.ClaimProtection;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.item.EntangledCrystalItem;
import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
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

    /** The legs of one path and the box around them, grown by {@link #TOUCH}. */
    private record Shape(List<Leg> legs, AABB bounds) {}

    /** Beams {@code a} and {@code b} touch at {@code point}, {@code atA} and {@code atB} along their paths. */
    private record Meeting(int a, int b, double atA, double atB, Vec3 point) {}

    /** Where the beams of a level touch. An emitter keeps its path until it is another one, so this is good while all are the same. */
    private record Scene(List<BeamPath> paths, List<Meeting> touches) {
        static final Scene EMPTY = new Scene(List.of(), List.of());

        boolean shows(List<BeamPath> now) {
            if (now.size() != paths.size()) {
                return false;
            }
            for (int i = 0; i < now.size(); i++) {
                if (now.get(i) != paths.get(i)) {
                    return false;
                }
            }
            return true;
        }
    }

    private static final Map<Level, Scene> SCENES = new WeakHashMap<>();

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<BeamEmitterBlockEntity> beams = new ArrayList<>();
        List<BeamPath> paths = new ArrayList<>();
        for (BeamEmitterBlockEntity emitter : ActiveBeams.in(level)) {
            BeamPath traced = emitter.tracedPath();
            boolean live = traced != null && emitter.beamKind() == BeamKind.CONDENSED && emitter.emittedFlux() > 0;
            if (live && PhotonConfig.BEAM_CROSSING_ENABLED.getAsBoolean()) {
                beams.add(emitter);
                paths.add(traced);
            } else {
                emitter.cutBeamAt(Double.POSITIVE_INFINITY);
            }
        }
        List<Meeting> meetings = meetings(level, touches(level, paths), beams.stream().map(BeamEmitterBlockEntity::owner).toList());
        double[] cut = resolve(beams.size(), meetings);
        for (int i = 0; i < beams.size(); i++) {
            beams.get(i).cutBeamAt(cut[i]);
        }
        for (Meeting m : meetings) {
            if (cut[m.a()] == m.atA() && cut[m.b()] == m.atB()) {
                sparks(level, m.point(), beams.get(m.a()), beams.get(m.b()));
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
        return resolve(paths.size(), meetings(level, touches(paths), owners));
    }

    /** The same as the last time for as long as no beam comes, goes or takes another way. */
    private static List<Meeting> touches(ServerLevel level, List<BeamPath> paths) {
        Scene scene = SCENES.getOrDefault(level, Scene.EMPTY);
        if (!scene.shows(paths)) {
            scene = new Scene(paths, touches(paths));
            SCENES.put(level, scene);
        }
        return scene.touches();
    }

    private static Shape shape(BeamPath path) {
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
        return new Shape(legs, bounds.inflate(TOUCH));
    }

    /** The touches that count, for beams of these owners. */
    private static List<Meeting> meetings(ServerLevel level, List<Meeting> touches, List<@Nullable UUID> owners) {
        List<Meeting> meetings = new ArrayList<>(touches);
        meetings.removeIf(m -> !counts(level, BlockPos.containing(m.point()), owners.get(m.a()), owners.get(m.b())));
        return meetings;
    }

    /**
     * Every place where two of these paths touch. Sweep and prune: with the beams sorted by the west edge of their box, the
     * pairs worth testing for {@code a} are the ones that start before its box ends, so beams of far apart bases (a
     * whole server's in one level) are never compared at all.
     */
    private static List<Meeting> touches(List<BeamPath> paths) {
        List<Shape> beams = paths.stream().map(BeamCrossings::shape).toList();
        int[] order = IntStream.range(0, beams.size()).boxed()
                .sorted(Comparator.comparingDouble(i -> beams.get(i).bounds().minX))
                .mapToInt(Integer::intValue)
                .toArray();
        List<Meeting> touches = new ArrayList<>();
        for (int i = 0; i < order.length; i++) {
            AABB box = beams.get(order[i]).bounds();
            for (int j = i + 1; j < order.length && beams.get(order[j]).bounds().minX <= box.maxX; j++) {
                if (box.intersects(beams.get(order[j]).bounds())) {
                    touch(order[i], order[j], beams, touches);
                }
            }
        }
        return touches;
    }

    /** Adds where beams {@code a} and {@code b} touch: every pair of their legs that comes within {@link #TOUCH}. */
    private static void touch(int a, int b, List<Shape> beams, List<Meeting> touches) {
        for (Leg la : beams.get(a).legs()) {
            for (Leg lb : beams.get(b).legs()) {
                double[] st = approach(la, lb);
                if (st != null) {
                    touches.add(new Meeting(a, b, la.offset() + st[0], lb.offset() + st[1], la.at(st[0]).add(lb.at(st[1])).scale(0.5)));
                }
            }
        }
    }

    /**
     * Whether two beams annihilate where they touch in {@code cell}: not inside a block that handles beams, not in a
     * chunk that is not loaded (a path may be a few ticks old), and only where both owners may act.
     */
    private static boolean counts(ServerLevel level, BlockPos cell, @Nullable UUID ownerA, @Nullable UUID ownerB) {
        BlockState state = LoadedChunks.blockState(level, cell);
        return state != null && !(state.getBlock() instanceof BeamInteractor)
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
     * Repeated until nothing changes, since a cut can free the beams it no longer reaches. Only beams that meet another
     * one are looked at, each with its own meetings.
     */
    private static double[] resolve(int n, List<Meeting> meetings) {
        double[] cut = new double[n];
        Arrays.fill(cut, Double.POSITIVE_INFINITY);
        Map<Integer, List<Meeting>> met = new TreeMap<>();
        for (Meeting m : meetings) {
            met.computeIfAbsent(m.a(), beam -> new ArrayList<>()).add(m);
            met.computeIfAbsent(m.b(), beam -> new ArrayList<>()).add(m);
        }
        boolean changed = true;
        for (int round = 0; changed && round <= n; round++) {
            changed = false;
            for (Map.Entry<Integer, List<Meeting>> beam : met.entrySet()) {
                int i = beam.getKey();
                double first = firstCut(i, beam.getValue(), cut);
                changed |= first != cut[i];
                cut[i] = first;
            }
        }
        return cut;
    }

    /** Where beam {@code i} first meets one that gets that far, all of them ending at {@code cut}. */
    private static double firstCut(int i, List<Meeting> meetings, double[] cut) {
        double first = Double.POSITIVE_INFINITY;
        for (Meeting m : meetings) {
            if (m.a() == i && m.atB() <= cut[m.b()]) {
                first = Math.min(first, m.atA());
            } else if (m.b() == i && m.atA() <= cut[m.a()]) {
                first = Math.min(first, m.atB());
            }
        }
        return first;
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
            EntangledCrystalItem.entangle(level, p);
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

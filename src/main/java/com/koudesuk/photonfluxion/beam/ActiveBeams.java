package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side index of loaded beam emitters per level: for detector snapshots and for blocks that watch the beams passing
 * through them. Server thread only.
 */
public final class ActiveBeams {
    private static final Map<Level, Set<BeamEmitterBlockEntity>> EMITTERS = new WeakHashMap<>();
    /** Legs may start or end right on the face of a cell; this far past their ends they are inside it. */
    private static final double OVERLAP = 1.0E-3;

    /** A leg of a beam, and the machine or mirror it comes from. */
    public record Leg(BlockPos from, BeamRay ray) {}

    public static void add(Level level, BeamEmitterBlockEntity emitter) {
        EMITTERS.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(emitter);
    }

    public static void remove(Level level, BeamEmitterBlockEntity emitter) {
        Set<BeamEmitterBlockEntity> set = EMITTERS.get(level);
        if (set != null) {
            set.remove(emitter);
        }
    }

    public static Collection<BeamEmitterBlockEntity> in(Level level) {
        return EMITTERS.getOrDefault(level, Collections.emptySet());
    }

    /** The shining beams that reach into the cell at {@code pos}. */
    public static List<BeamRay> through(Level level, BlockPos pos) {
        return into(level, pos).stream().map(Leg::ray).toList();
    }

    /** The legs of the shining beams that reach into the cell at {@code pos}, but none that a mirror there sends off. */
    public static List<Leg> into(Level level, BlockPos pos) {
        List<Leg> into = new ArrayList<>();
        for (BeamEmitterBlockEntity emitter : in(level)) {
            BeamPath path = emitter.path();
            if (path != null && emitter.glow() != 0L) {
                into.addAll(into(emitter.getBlockPos(), path, pos));
            }
        }
        return into;
    }

    /** The same for a single path, shining or not, that starts at the machine at {@code source}. A leg that ends there counts. */
    public static List<Leg> into(BlockPos source, BeamPath path, BlockPos pos) {
        AABB cell = new AABB(pos);
        if (!path.mayReach(cell.inflate(OVERLAP))) {
            return List.of();
        }
        List<Leg> into = new ArrayList<>();
        BlockPos from = source;
        List<BeamRay> legs = path.legs();
        for (int i = 0; i < legs.size(); i++) {
            BeamRay leg = legs.get(i);
            Vec3 overlap = leg.dir().scale(OVERLAP);
            if (!from.equals(pos) && cell.clip(leg.from().subtract(overlap), leg.to().add(overlap)).isPresent()) {
                into.add(new Leg(from, leg));
            }
            from = i < path.mirrors().size() ? path.mirrors().get(i) : from;
        }
        return into;
    }

    private ActiveBeams() {}
}

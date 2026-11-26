package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A traced beam: polyline {@code points} (origin, one point per mirror, end point).
 * {@code target} is the receiver for {@link BeamEnd#RECEIVED}, otherwise the blocking cell (may be null).
 */
public record BeamPath(List<Vec3> points, BeamEnd end, @Nullable BlockPos target, Vec3 finalDirection, List<BlockPos> mirrors) {
    /** Direction of the segment that arrives at mirror {@code index}. */
    public Vec3 incomingAtMirror(int index) {
        return points.get(index + 1).subtract(points.get(index)).normalize();
    }

    /**
     * This path ending {@code distance} along its length, annihilated there by a crossing beam: the mirrors past
     * that point are dropped and nothing is received. Itself when the cut lies beyond its end (or is infinite).
     */
    public BeamPath cutAt(double distance) {
        double walked = 0.0;
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 from = points.get(i);
            Vec3 leg = points.get(i + 1).subtract(from);
            double length = leg.length();
            if (distance < walked + length) {
                Vec3 dir = leg.normalize();
                List<Vec3> kept = new ArrayList<>(points.subList(0, i + 1));
                kept.add(from.add(dir.scale(Math.max(0.0, distance - walked))));
                return new BeamPath(kept, BeamEnd.CROSSED, null, dir, List.copyOf(mirrors.subList(0, i)));
            }
            walked += length;
        }
        return this;
    }
}

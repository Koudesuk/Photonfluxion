package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A traced beam: polyline {@code points} (origin, one point per mirror, end point).
 * {@code target} is the receiver for {@link BeamEnd#RECEIVED}, otherwise the blocking cell (may be null).
 */
public record BeamPath(List<Vec3> points, BeamEnd end, @Nullable BlockPos target, Vec3 finalDirection, List<BlockPos> mirrors) {
    public static final Codec<BeamPath> CODEC = RecordCodecBuilder.create(path -> path.group(
            Vec3.CODEC.listOf(2, Integer.MAX_VALUE).fieldOf("points").forGetter(BeamPath::points),
            BeamEnd.CODEC.fieldOf("end").forGetter(BeamPath::end),
            BlockPos.CODEC.optionalFieldOf("target").forGetter(p -> Optional.ofNullable(p.target())),
            Vec3.CODEC.fieldOf("direction").forGetter(BeamPath::finalDirection),
            BlockPos.CODEC.listOf().optionalFieldOf("mirrors", List.of()).forGetter(BeamPath::mirrors)).apply(path,
                    (points, end, target, direction, mirrors) -> new BeamPath(points, end, target.orElse(null), direction, mirrors)));
    /** The end of a leg lies on the face of what stops it; this far on it is inside. */
    private static final double PAST_FACE = 1.0E-3;
    /** Points and directions this close (squared) are the same. */
    private static final double SAME = 1.0E-12;

    /** The straight legs, in order: from the origin or a mirror to the next mirror or the end. */
    public List<BeamRay> legs() {
        List<BeamRay> legs = new ArrayList<>();
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 from = points.get(i);
            Vec3 to = points.get(i + 1);
            legs.add(new BeamRay(from, to, to.subtract(from).normalize()));
        }
        return legs;
    }

    /** Length of all legs together. */
    public double length() {
        double length = 0.0;
        for (int i = 0; i + 1 < points.size(); i++) {
            length += points.get(i).distanceTo(points.get(i + 1));
        }
        return length;
    }

    /** Whether a leg may reach into {@code box}: a quick look at the boxes around the legs, for whoever has many paths to ask. */
    boolean mayReach(AABB box) {
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            if (Math.min(a.x, b.x) <= box.maxX && Math.max(a.x, b.x) >= box.minX
                    && Math.min(a.y, b.y) <= box.maxY && Math.max(a.y, b.y) >= box.minY
                    && Math.min(a.z, b.z) <= box.maxZ && Math.max(a.z, b.z) >= box.minZ) {
                return true;
            }
        }
        return false;
    }

    /** Direction of that leg; past the last one, the direction the beam would go on in. */
    private Vec3 direction(int leg) {
        return leg + 1 < points.size() ? points.get(leg + 1).subtract(points.get(leg)).normalize() : finalDirection;
    }

    /**
     * What a beam that goes the way of this older path does in {@code cell}, which is not loaded: the same as then. Nobody
     * knows about a {@code ray} that is not that {@code leg} of the path, or that goes on past its end.
     */
    @Nullable BeamHit recall(int leg, BeamRay ray, BlockPos cell) {
        Vec3 entry = ray.entry(cell);
        if (leg + 1 >= points.size() || points.get(leg).distanceToSqr(ray.from()) > SAME || direction(leg).distanceToSqr(ray.dir()) > SAME) {
            return BeamHit.unloaded(entry, cell);
        }
        Vec3 stop = points.get(leg + 1);
        if (leg < mirrors.size() && cell.equals(mirrors.get(leg))) {
            return BeamHit.reflect(stop, cell, direction(leg + 1).subtract(ray.dir()).normalize());
        }
        if (leg == mirrors.size() && target != null && cell.equals(BlockPos.containing(stop.add(ray.dir().scale(PAST_FACE))))) {
            return switch (end) {
                case RECEIVED -> BeamHit.receive(stop, target);
                case BLOCKED -> BeamHit.block(stop, target);
                default -> BeamHit.unloaded(entry, cell);
            };
        }
        return ray.from().distanceToSqr(entry) < ray.from().distanceToSqr(stop) ? null : BeamHit.unloaded(entry, cell);
    }

    /**
     * This path ending {@code distance} along its length, annihilated there by a crossing beam: the mirrors past
     * that point are dropped and nothing is received. Itself when the cut lies beyond its end (or is infinite).
     */
    public BeamPath cutAt(double distance) {
        if (distance == Double.POSITIVE_INFINITY) {
            return this;
        }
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

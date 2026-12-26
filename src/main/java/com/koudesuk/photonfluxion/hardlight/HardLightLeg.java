package com.koudesuk.photonfluxion.hardlight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One straight piece of a hard light road: the leg of the beam it follows, from {@code from} along unit {@code dir} for
 * {@code length} blocks, {@code walked} blocks down the beam. Everything about the road there follows from it: how high
 * each brick is and when the wave of light comes by.
 */
public record HardLightLeg(Vec3 from, Vec3 dir, double length, double walked) {
    /** Width of a tread, the smallest brick: 4x4 of them make a block. */
    public static final double TREAD = 0.25;
    /** A beam steeper than about 80 degrees carries no road: nobody could stand on it. */
    private static final double MIN_FLAT = 0.17;
    /** The road lies just below the beam. */
    private static final double BELOW_BEAM = 1.0 / 16.0;
    /** Every step is as high as a slab, and so is every brick (sixteenths of a block): players walk up without jumping. */
    static final int STEP = 8;
    /** Where the steps are inside a block: a road along a beam through the middle of a block fills the lower half of it. */
    private static final int LEVEL = 7;
    /** Blocks up per block along that can still be climbed in rows: one step for each of the smallest bricks. */
    private static final double STEEPEST_ROWS = 2.0;
    static final double EPSILON = 1.0E-6;

    public static final Codec<HardLightLeg> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Vec3.CODEC.fieldOf("from").forGetter(HardLightLeg::from),
            Vec3.CODEC.fieldOf("dir").forGetter(HardLightLeg::dir),
            Codec.DOUBLE.fieldOf("length").forGetter(HardLightLeg::length),
            Codec.DOUBLE.fieldOf("walked").forGetter(HardLightLeg::walked)).apply(instance, HardLightLeg::new));

    boolean carriesRoad() {
        return dir.horizontalDistance() >= MIN_FLAT;
    }

    /** How far along the leg, in either direction beyond its ends too, the beam comes closest to this spot seen from above. */
    double along(double x, double z) {
        return ((x - from.x) * dir.x + (z - from.z) * dir.z) / dir.horizontalDistanceSqr();
    }

    private double onLeg(double along) {
        return Mth.clamp(along, 0.0, length);
    }

    /** How far down the whole beam this spot is. */
    double travelled(double x, double z) {
        return walked + onLeg(along(x, z));
    }

    /** How far beside the beam this spot is, seen from above: negative on one side, positive on the other. */
    double beside(double x, double z) {
        return ((x - from.x) * dir.z - (z - from.z) * dir.x) / dir.horizontalDistance();
    }

    /** Distance to the leg, seen from above. */
    double distance(double x, double z) {
        double nearest = onLeg(along(x, z));
        return Math.hypot(x - from.x - dir.x * nearest, z - from.z - dir.z * nearest);
    }

    /** How much of a step along the beam goes along the axis of the world that is closest to it, seen from above. */
    private double mainAxis() {
        return Math.max(Math.abs(dir.x), Math.abs(dir.z));
    }

    /** Rows of bricks run along this axis of the world: across the one that is closest to the beam. */
    Direction.Axis rows() {
        return Math.abs(dir.x) >= Math.abs(dir.z) - EPSILON ? Direction.Axis.Z : Direction.Axis.X;
    }

    /**
     * How many treads of a row are drawn as one: 4, 2 or 1, which always fit into a block. The wave of light is only worked
     * out at the corners, so from one end of them to the other it must not get further than a tread is wide.
     */
    int treadsDrawnAsOne() {
        double wave = Math.abs(dir.get(rows())) / dir.horizontalDistanceSqr();
        int treads = HardLightCell.SIDE;
        while (treads > 1 && treads * wave > 1.0 + EPSILON) {
            treads /= 2;
        }
        return treads;
    }

    /**
     * Whether the road climbs along that axis alone, whatever the angle of the beam to it: every step is then one straight row,
     * as in stairs somebody built. Where that is too steep it climbs along the beam, which is as gentle as it gets.
     */
    private boolean climbsInRows() {
        return Math.abs(dir.y) <= STEEPEST_ROWS * mainAxis() + EPSILON;
    }

    /** By how many blocks the road rises or falls at most from one block to the next. */
    double slope() {
        return Math.abs(dir.y) * (climbsInRows() ? 1.0 / mainAxis() : mainAxis() / dir.horizontalDistanceSqr());
    }

    /** Width of the bricks this leg is built of: whole blocks, or halves or quarters where those would skip a step. */
    double brick() {
        double brick = 1.0;
        while (brick > TREAD && brick * slope() * 16.0 > STEP + EPSILON) {
            brick /= 2.0;
        }
        return brick;
    }

    /** The middle of the brick that this coordinate is in; bricks lie on the grid of the world. */
    private static double middle(double coordinate, double brick) {
        return (Math.floor(coordinate / brick) + 0.5) * brick;
    }

    /** From the middle of a brick to its far corner, across or along the beam (seen from above). */
    private double halfBrick(double brick) {
        return brick / 2.0 * (Math.abs(dir.x) + Math.abs(dir.z)) / dir.horizontalDistance();
    }

    /** Whether the brick around this spot reaches into the road, {@code halfWidth} to either side of the beam. */
    boolean covers(double x, double z, double halfWidth) {
        double brick = brick();
        double midX = middle(x, brick);
        double midZ = middle(z, brick);
        double along = along(midX, midZ);
        double half = halfBrick(brick) / dir.horizontalDistance();
        return Math.abs(beside(midX, midZ)) < halfWidth + halfBrick(brick) - EPSILON
                && along > EPSILON - half && along < length + half - EPSILON;
    }

    /**
     * World height of the brick of this width around this spot, in sixteenths of a block: the highest step that is below the
     * beam all the way across the brick. Past an end of the leg the road stays level.
     */
    int top(double x, double z, double brick) {
        double midX = middle(x, brick);
        double midZ = middle(z, brick);
        double at;
        double half;
        if (!climbsInRows()) {
            at = along(midX, midZ);
            half = halfBrick(brick) / dir.horizontalDistance();
        } else {
            at = rows() == Direction.Axis.Z ? (midX - from.x) / dir.x : (midZ - from.z) / dir.z;
            half = brick / 2.0 / mainAxis();
        }
        double lowest = from.y + Math.min(dir.y * onLeg(at - half), dir.y * onLeg(at + half)) - BELOW_BEAM;
        return Mth.floor((lowest * 16.0 - LEVEL + EPSILON) / STEP) * STEP + LEVEL;
    }
}

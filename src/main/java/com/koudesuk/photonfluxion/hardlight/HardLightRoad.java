package com.koudesuk.photonfluxion.hardlight;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamRay;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * Lays a road along a beam: a strip at least as wide as asked for under every leg, of slabs on the grid of the world, and a
 * square platform around every mirror, so that there is a way past it. Where two legs want the same spot the nearer one gets
 * it, which joins them at the height of the mirror on the outside of the turn.
 * <p>
 * {@code parts} is the road by the block each part of it is in, {@code end} where the last of them begins.
 */
public record HardLightRoad(Map<BlockPos, HardLightRoad.Part> parts, double end) {
    public static final HardLightRoad NONE = new HardLightRoad(Map.of(), 0.0);
    private static final int BLOCK = 16;
    /** Two legs both get a spot when they are this far (sixteenths of a block) apart there: room to walk under a slope. */
    private static final int STOREY = 4 * BLOCK;

    /** What lies in one block, and how far down the beam it begins. */
    public record Part(HardLightCell cell, double start) {}

    /**
     * Where two legs are as near as each other, the steeper one gets the spot: by this many blocks times its slope. Its steps
     * then begin right at the mirror, and the level one does not end in a drop.
     */
    private static final double HEAD_START = 0.02;

    /** A column of treads, counted in treads from the world origin. */
    private record Column(int x, int z) {}

    /** What one leg would put into a column. Distances are rounded, so that noise does not decide between two legs. */
    private record Offer(long distance, int leg, int top) {
        private static final Comparator<Offer> NEAREST = Comparator.comparingLong(Offer::distance).thenComparingInt(Offer::leg);
    }

    /** The road along {@code path}, {@code width} blocks wide. */
    public static HardLightRoad along(BeamPath path, int width) {
        List<HardLightLeg> legs = legs(path);
        Map<Column, List<Offer>> offers = new HashMap<>();
        for (int i = 0; i < legs.size(); i++) {
            if (legs.get(i).carriesRoad()) {
                offer(offers, legs.get(i), i, mirrors(path, i), width / 2.0);
            }
        }
        Map<BlockPos, int[]> blocks = new HashMap<>();
        offers.forEach((column, all) -> accepted(all).forEach(offer -> put(blocks, column, offer)));
        Map<BlockPos, Part> parts = new HashMap<>();
        blocks.forEach((pos, treads) -> {
            HardLightCell cell = HardLightCell.of(legs, treads);
            parts.put(pos, new Part(cell, cell.start(pos)));
        });
        return new HardLightRoad(parts, parts.values().stream().mapToDouble(Part::start).max().orElse(0.0));
    }

    private static List<HardLightLeg> legs(BeamPath path) {
        List<HardLightLeg> legs = new ArrayList<>();
        double walked = 0.0;
        for (BeamRay ray : path.legs()) {
            legs.add(new HardLightLeg(ray.from(), ray.dir(), ray.length(), walked));
            walked += ray.length();
        }
        return legs;
    }

    /** The mirrors at both ends of a leg. */
    private static List<BlockPos> mirrors(BeamPath path, int leg) {
        return path.mirrors().subList(Math.min(Math.max(0, leg - 1), path.mirrors().size()), Math.min(leg + 1, path.mirrors().size()));
    }

    private static void offer(Map<Column, List<Offer>> offers, HardLightLeg leg, int index, List<BlockPos> mirrors, double halfWidth) {
        // a brick only has to touch the road, so its far side can be this much further out
        double margin = halfWidth + 1.5;
        double endX = leg.from().x + leg.dir().x * leg.length();
        double endZ = leg.from().z + leg.dir().z * leg.length();
        int lastX = Mth.floor((Math.max(leg.from().x, endX) + margin) / HardLightLeg.TREAD);
        int lastZ = Mth.floor((Math.max(leg.from().z, endZ) + margin) / HardLightLeg.TREAD);
        double headStart = HEAD_START * leg.slope();
        for (int x = Mth.floor((Math.min(leg.from().x, endX) - margin) / HardLightLeg.TREAD); x <= lastX; x++) {
            for (int z = Mth.floor((Math.min(leg.from().z, endZ) - margin) / HardLightLeg.TREAD); z <= lastZ; z++) {
                double midX = (x + 0.5) * HardLightLeg.TREAD;
                double midZ = (z + 0.5) * HardLightLeg.TREAD;
                boolean platform = onPlatform(mirrors, midX, midZ, halfWidth);
                if (platform || leg.covers(midX, midZ, halfWidth)) {
                    // two legs meet here, and only the smallest bricks leave no step out between them
                    int top = leg.top(midX, midZ, platform ? HardLightLeg.TREAD : leg.brick());
                    offers.computeIfAbsent(new Column(x, z), column -> new ArrayList<>())
                            .add(new Offer(Math.round((leg.distance(midX, midZ) - headStart) / HardLightLeg.EPSILON), index, top));
                }
            }
        }
    }

    private static boolean onPlatform(List<BlockPos> mirrors, double x, double z, double halfWidth) {
        for (BlockPos mirror : mirrors) {
            if (Math.abs(x - mirror.getX() - 0.5) < halfWidth && Math.abs(z - mirror.getZ() - 0.5) < halfWidth) {
                return true;
            }
        }
        return false;
    }

    /** The nearest leg, and every further one that is a storey away from those before it. */
    private static List<Offer> accepted(List<Offer> offers) {
        offers.sort(Offer.NEAREST);
        List<Offer> accepted = new ArrayList<>();
        for (Offer offer : offers) {
            if (accepted.stream().allMatch(other -> Math.abs(offer.top() - other.top()) >= STOREY)) {
                accepted.add(offer);
            }
        }
        return accepted;
    }

    /** A tread belongs to the block its top is in, or right on top of. */
    private static void put(Map<BlockPos, int[]> blocks, Column column, Offer offer) {
        int y = Math.floorDiv(offer.top() - 1, BLOCK);
        BlockPos pos = new BlockPos(Math.floorDiv(column.x(), HardLightCell.SIDE), y, Math.floorDiv(column.z(), HardLightCell.SIDE));
        int index = HardLightCell.index(Math.floorMod(column.x(), HardLightCell.SIDE), Math.floorMod(column.z(), HardLightCell.SIDE));
        blocks.computeIfAbsent(pos, block -> HardLightCell.noTreads())[index] = HardLightCell.tread(offer.top() - y * BLOCK, offer.leg());
    }
}

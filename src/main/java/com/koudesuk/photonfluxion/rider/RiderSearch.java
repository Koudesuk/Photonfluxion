package com.koudesuk.photonfluxion.rider;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamNetwork;
import com.koudesuk.photonfluxion.beam.BeamNetwork.Beam;
import com.koudesuk.photonfluxion.beam.BeamRay;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Dijkstra's algorithm over the shining beams of a level: the shortest rides from one platform to the others. The places on
 * the map are the platforms and the beginnings of the beams that Condensers send; the ways between them are the beams, and
 * count as many blocks as they are long. Every beam is a one-way street: a way leads from its source to its end and never
 * back, so getting from A to B says nothing about getting from B to A. On every platform riders may change to any beam that
 * can be boarded there: they cross its middle and do not stop.
 * <p>
 * The nearest place is always looked at next, and none of them twice. A search for one platform is over when it gets there,
 * whatever else there is further away.
 */
final class RiderSearch {
    /** Points this close (squared) are the same. */
    private static final double SAME = 1.0E-12;

    /**
     * The shortest way to one place: to a platform, or to where a {@code beam} begins. Riders come from the place
     * {@code before} over these {@code points}, and have {@code travelled} that many blocks when they are at {@code spot}.
     */
    record Step(BlockPos place, @Nullable Beam beam, Vec3 spot, double travelled, List<Vec3> points, @Nullable Step before) {
        /** The whole ride, from the platform where the search began. */
        RiderRoute route() {
            List<Step> steps = new ArrayList<>();
            for (Step step = this; step != null; step = step.before()) {
                steps.add(step);
            }
            List<Vec3> way = new ArrayList<>();
            for (Step step : steps.reversed()) {
                for (Vec3 point : step.points()) {
                    if (way.isEmpty() || point.distanceToSqr(way.getLast()) > SAME) {
                        way.add(point);
                    }
                }
            }
            return new RiderRoute(steps.getLast().place(), place, List.copyOf(way));
        }
    }

    private final BeamNetwork network;
    /** Ways that were found, but maybe not the shortest ones to where they lead. */
    private final PriorityQueue<Step> found = new PriorityQueue<>(Comparator.comparingDouble(Step::travelled).thenComparing(Step::place));
    /** Places whose shortest way is known. */
    private final Set<BlockPos> known = new HashSet<>();

    private RiderSearch(BeamNetwork network) {
        this.network = network;
    }

    /** The other platforms riders can get to, the nearest first. Ends with {@code goal} if that is one of them. */
    static List<Step> platforms(BeamNetwork network, BlockPos from, @Nullable BlockPos goal) {
        RiderSearch search = new RiderSearch(network);
        List<Step> platforms = new ArrayList<>();
        search.found.add(new Step(from, null, Vec3.atCenterOf(from), 0.0, List.of(), null));
        for (Step step = search.found.poll(); step != null; step = search.found.poll()) {
            if (!search.known.add(step.place())) {
                continue;
            }
            if (step.beam() == null && step.before() != null) {
                platforms.add(step);
                if (step.place().equals(goal)) {
                    break;
                }
            }
            search.goOn(step);
        }
        return platforms;
    }

    /** The shortest ride between these two platforms; null when there is none. */
    static @Nullable RiderRoute route(BeamNetwork network, BlockPos from, BlockPos to) {
        List<Step> platforms = platforms(network, from, to);
        return platforms.isEmpty() || !platforms.getLast().place().equals(to) ? null : platforms.getLast().route();
    }

    /** From a platform one can take every beam that can be boarded there, from the beginning of a beam just that one. */
    private void goOn(Step step) {
        if (step.beam() != null) {
            follow(step, step.beam(), 0);
            return;
        }
        for (RiderRoute.Boarding boarding : RiderRoute.boardings(network, step.place())) {
            follow(step, boarding.beam(), boarding.leg());
        }
    }

    /** Along the beam from that leg on: to all platforms beside it, and to the beam of the Condenser it feeds. */
    private void follow(Step step, Beam beam, int first) {
        List<BeamRay> legs = beam.path().legs();
        Vec3 here = legs.get(first).closestTo(step.spot());
        double travelled = step.travelled() + step.spot().distanceTo(here);
        // the ride itself begins on the beam; only who changes on the way crosses the platform
        List<Vec3> points = new ArrayList<>(step.before() == null ? List.of(here) : List.of(step.spot(), here));
        for (int leg = first; leg < legs.size(); leg++) {
            BeamRay ray = legs.get(leg);
            for (BlockPos platform : RiderRoute.stops(network, beam.path(), leg)) {
                Vec3 middle = Vec3.atCenterOf(platform);
                Vec3 off = RiderRoute.gettingOff(ray, here, platform);
                List<Vec3> there = new ArrayList<>(points);
                there.add(off);
                offer(new Step(platform, null, middle, travelled + here.distanceTo(off) + off.distanceTo(middle), there, step));
            }
            travelled += here.distanceTo(ray.to());
            here = ray.to();
            points.add(here);
        }
        Beam next = network.next(beam);
        if (next != null) {
            // a Condenser takes the beam at its edge and sends its own from another point
            Vec3 start = next.path().points().getFirst();
            offer(new Step(next.source(), next, start, travelled + here.distanceTo(start), points, step));
        }
    }

    private void offer(Step step) {
        if (!known.contains(step.place())) {
            found.add(step);
        }
    }
}

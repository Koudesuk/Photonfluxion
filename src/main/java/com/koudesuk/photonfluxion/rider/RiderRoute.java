package com.koudesuk.photonfluxion.rider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamNetwork;
import com.koudesuk.photonfluxion.beam.BeamNetwork.Beam;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.block.AbstractMirrorBlock;
import com.koudesuk.photonfluxion.block.PhotonCondenserBlock;
import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.machine.MachineStatus;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The {@code way} from one platform to another: along the shining beams between them, off Mirrors and through Condensers,
 * always the way the light goes. Riders get on the first beam and off the last one where it comes closest to the platform.
 * What shines is up to the {@link BeamNetwork}, so only the platform one leaves from has to be loaded.
 * <p>
 * An Entangled Mirror is the end of the line: the light goes on somewhere else, the riders do not.
 * <p>
 * A beam can be boarded beside the Condenser or Entangled Mirror it leaves and beside every Mirror it bounces off. By itself
 * a platform leads to the arrival of its beam: the platform the beam ends on, else one beside the Condenser that takes it,
 * else one beside its last Mirror, else, where that Condenser only relays the light, the arrival of the next beam. Which
 * beam that is where there are several, {@link #next(BeamNetwork, BlockPos)} says. A {@code RiderControllerBlockEntity} may
 * pick any platform {@link #ahead} instead; {@link RiderSearch} finds the shortest way there, which may change from one beam
 * to another on the platforms between.
 */
public record RiderRoute(BlockPos from, BlockPos to, List<Vec3> way) {
    /** How a platform is doing, and the route it is on: one it starts, or else one that ends there. */
    public record Found(MachineStatus status, @Nullable RiderRoute route) {}

    /** A platform on a beam, and the leg of the beam it gives access to. */
    private record Stop(BlockPos platform, int leg) {}

    /** A leg of a beam that can be boarded at a platform. */
    record Boarding(Beam beam, int leg) {
        /** Lower goes first: beams that start beside the platform, condensed ones off a Mirror there, weak ones off a Mirror. */
        int rank() {
            return leg == 0 ? 0 : beam.boardable() ? 1 : 2;
        }
    }

    /** The route from this platform to {@code destination}; with null, to the next one. */
    public static Found find(ServerLevel level, BlockPos platform, @Nullable BlockPos destination) {
        BeamNetwork network = BeamNetwork.of(level);
        List<RiderSearch.Step> found = destination == null ? List.of() : RiderSearch.platforms(network, platform, destination);
        if (found.isEmpty()) {
            return next(level, network, platform);
        }
        return found.getLast().place().equals(destination) ? new Found(MachineStatus.RIDER_READY, found.getLast().route())
                : new Found(MachineStatus.RIDER_NO_WAY, null);
    }

    private static Found next(ServerLevel level, BeamNetwork network, BlockPos platform) {
        RiderRoute onward = next(network, platform);
        if (onward != null) {
            return new Found(MachineStatus.RIDER_READY, onward);
        }
        List<Beam> beams = beamsAt(network, platform);
        RiderRoute inward = inward(network, platform, beams);
        return inward != null ? new Found(MachineStatus.RIDER_ARRIVAL, inward)
                : new Found(!beams.isEmpty() ? MachineStatus.NO_OTHER_RIDER
                        : besideMachine(level, platform) ? MachineStatus.NO_BEAMS
                        : MachineStatus.NOT_ON_BEAM, null);
    }

    /**
     * Where the platform leads by itself; null for nowhere. Several beams may start, bounce or end there: a line that begins
     * beside the platform goes before one that only passes, and that before the weak beam that feeds some machine. Among
     * equals the shortest ride wins, so nothing depends on which way the base is built.
     */
    public static @Nullable RiderRoute next(BeamNetwork network, BlockPos platform) {
        record Choice(int rank, RiderRoute route) {}
        List<Choice> choices = new ArrayList<>();
        for (Boarding boarding : boardings(network, platform)) {
            RiderRoute route = onward(network, platform, boarding);
            if (route != null) {
                choices.add(new Choice(boarding.rank(), route));
            }
        }
        return choices.stream()
                .min(Comparator.comparingInt(Choice::rank).thenComparingDouble(choice -> choice.route().length()))
                .map(Choice::route).orElse(null);
    }

    /** From the platform with that beam to its arrival, or to the one of the next beam that has one. */
    private static @Nullable RiderRoute onward(BeamNetwork network, BlockPos platform, Boarding boarding) {
        int first = boarding.leg();
        List<BeamRay> travelled = new ArrayList<>();
        Set<BlockPos> followed = new HashSet<>();
        for (Beam beam = boarding.beam(); beam != null && followed.add(beam.source()); beam = network.next(beam)) {
            List<BeamRay> legs = beam.path().legs();
            Stop arrival = arrival(network, beam.path(), platform);
            if (arrival != null && arrival.leg() >= first) {
                travelled.addAll(legs.subList(first, arrival.leg() + 1));
                return along(platform, arrival.platform(), travelled);
            }
            travelled.addAll(legs.subList(first, legs.size()));
            first = 0;
        }
        return null;
    }

    /** A route that ends at this platform: from one of these beams, or else from the closest one that feeds them. */
    private static @Nullable RiderRoute inward(BeamNetwork network, BlockPos platform, List<Beam> beams) {
        List<Beam> upstream = new ArrayList<>(beams);
        Set<BlockPos> known = new HashSet<>();
        beams.forEach(beam -> known.add(beam.source()));
        for (int i = 0; i < upstream.size(); i++) {
            Beam beam = upstream.get(i);
            for (Stop stop : departures(network, beam)) {
                RiderRoute route = stop.platform().equals(platform) ? null : RiderSearch.route(network, stop.platform(), platform);
                if (route != null) {
                    return route;
                }
            }
            network.at(beam.source()).stream()
                    .filter(feeder -> beam.relay() && feeder.feeds(beam.source()) && known.add(feeder.source()))
                    .sorted(Comparator.comparing(Beam::source))
                    .forEach(upstream::add);
        }
        return null;
    }

    /** Every platform riders can get to from this one, the nearest first, each by the shortest way. */
    public static List<RiderRoute> ahead(BeamNetwork network, BlockPos platform) {
        return RiderSearch.platforms(network, platform, null).stream().map(RiderSearch.Step::route)
                .sorted(Comparator.comparingDouble(RiderRoute::length)).toList();
    }

    // ---- beams -----------------------------------------------------------------------------------------------------------

    /** The beams that start, bounce or end at this platform, always in the same order. */
    private static List<Beam> beamsAt(BeamNetwork network, BlockPos platform) {
        return Stream.concat(Stream.of(platform), RiderStructure.around(platform).stream())
                .flatMap(pos -> network.at(pos).stream())
                .distinct()
                .sorted(Comparator.comparing(Beam::source))
                .toList();
    }

    /** Where riders can get on a beam at this platform; the same beam may come by more than once. */
    static List<Boarding> boardings(BeamNetwork network, BlockPos platform) {
        List<Boarding> boardings = new ArrayList<>();
        for (Beam beam : beamsAt(network, platform)) {
            departures(network, beam).stream().filter(stop -> stop.platform().equals(platform))
                    .forEach(stop -> boardings.add(new Boarding(beam, stop.leg())));
        }
        return boardings;
    }

    private static boolean besideMachine(ServerLevel level, BlockPos platform) {
        return RiderStructure.around(platform).stream()
                .anyMatch(pos -> blockAt(level, pos) instanceof PhotonCondenserBlock || blockAt(level, pos) instanceof AbstractMirrorBlock<?>);
    }

    private static @Nullable Block blockAt(ServerLevel level, BlockPos pos) {
        BlockState state = LoadedChunks.blockState(level, pos);
        return state != null ? state.getBlock() : null;
    }

    // ---- platforms on one beam ---------------------------------------------------------------------------------------------

    /** Where the beam can be boarded. A beam that runs out of range right at a Mirror has no leg after it. */
    private static List<Stop> departures(BeamNetwork network, Beam beam) {
        List<Stop> departures = new ArrayList<>();
        if (beam.boardable()) {
            network.beside(beam.source()).forEach(platform -> departures.add(new Stop(platform, 0)));
        }
        List<BlockPos> mirrors = beam.path().mirrors();
        for (int leg = 1; leg <= mirrors.size() && leg + 1 < beam.path().points().size(); leg++) {
            for (BlockPos platform : network.beside(mirrors.get(leg - 1))) {
                departures.add(new Stop(platform, leg));
            }
        }
        return departures;
    }

    /**
     * Where riders from {@code from} get off that beam by themselves; null if it only feeds the next Condenser, or nobody. Of
     * several platforms around one machine it is the first one the beam comes by.
     */
    private static @Nullable Stop arrival(BeamNetwork network, BeamPath path, BlockPos from) {
        int last = path.mirrors().size();
        for (int leg = last; leg >= Math.max(0, last - 1); leg--) {
            List<BlockPos> stops = stops(network, path, leg).stream().filter(stop -> !stop.equals(from)).toList();
            if (!stops.isEmpty()) {
                BeamRay ray = path.legs().get(leg);
                return new Stop(Collections.min(stops, Comparator.comparingDouble(stop -> along(ray, stop))), leg);
            }
        }
        return null;
    }

    /** How far along the ray its closest point to the platform is; behind its end goes on counting. */
    private static double along(BeamRay ray, BlockPos platform) {
        return Vec3.atCenterOf(platform).subtract(ray.from()).dot(ray.to().subtract(ray.from()).normalize());
    }

    /** Where riders can get off at the end of that leg. */
    static List<BlockPos> stops(BeamNetwork network, BeamPath path, int leg) {
        if (leg < path.mirrors().size()) {
            return network.beside(path.mirrors().get(leg));
        }
        if (path.end() != BeamEnd.RECEIVED || path.target() == null) {
            return List.of();
        }
        return network.isPlatform(path.target()) ? List.of(path.target())
                : network.isGateway(path.target()) ? network.beside(path.target()) : List.of();
    }

    // ---- the ride --------------------------------------------------------------------------------------------------------

    /** The other platform, seen from one of the two. */
    public BlockPos other(BlockPos platform) {
        return platform.equals(from) ? to : from;
    }

    /** Blocks to travel along the beams. */
    public double length() {
        return RidePath.length(way);
    }

    /**
     * Where riders who are at {@code on} leave that leg for the platform: where it comes closest, but never back there against
     * the light.
     */
    static Vec3 gettingOff(BeamRay leg, Vec3 on, BlockPos platform) {
        Vec3 closest = leg.closestTo(Vec3.atCenterOf(platform));
        return closest.subtract(on).dot(leg.dir()) < 0.0 ? on : closest;
    }

    /** The route along these legs of beams that follow each other. */
    public static RiderRoute along(BlockPos from, BlockPos to, List<BeamRay> legs) {
        List<Vec3> way = new ArrayList<>();
        way.add(legs.getFirst().closestTo(Vec3.atCenterOf(from)));
        for (int leg = 1; leg < legs.size(); leg++) {
            way.add(legs.get(leg - 1).to());
            // a Condenser takes the beam at its edge and sends its own from another point
            if (!legs.get(leg).from().equals(way.getLast())) {
                way.add(legs.get(leg).from());
            }
        }
        way.add(gettingOff(legs.getLast(), way.getLast(), to));
        return new RiderRoute(from, to, List.copyOf(way));
    }

    /** The ride from {@code start} to {@code end} for somebody this tall. */
    public RidePath ride(Vec3 start, Vec3 end, double height, double eyes) {
        return new RidePath(start, way, end, height, eyes, PhotonConfig.RIDER_MORPH_TICKS.getAsInt(),
                PhotonConfig.RIDER_ACCELERATION_TICKS.getAsInt(), PhotonConfig.RIDER_SPEED.getAsInt() / 20.0);
    }
}

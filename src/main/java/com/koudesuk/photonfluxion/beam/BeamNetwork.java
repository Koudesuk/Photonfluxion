package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Every beam and every Photon Rider platform of a level as last seen, whether its chunk is loaded now or not: a ride may
 * cross terrain that is not. Saved with the level; server thread only.
 * <p>
 * Machines stand still in a chunk that is not loaded, so the light does not get to what lies behind it, and a long line is
 * never lit from end to end. Which beams count as shining ({@link #at}) is therefore worked out: from the machines that make
 * light through every Condenser that would pass it on, as if all of it were loaded. Nobody gets any photons from that: a
 * Condenser whose light would come through machines that stand still only looks lit ({@link #remote}).
 */
public final class BeamNetwork extends SavedData {
    /** Ticks after which a machine tells about its beam even if nothing changed. One that is silent for longer stands still. */
    public static final int REPORT_INTERVAL = 10;

    /**
     * The beam of the machine at {@code source}: where it goes when there is light for it, and the {@code flux} the machine
     * was last seen sending. A {@code relay}, a Condenser that is switched on, passes on what it gets. An {@code exit}, an
     * Entangled Mirror, does not: its light comes from the other mirror, so for this level it is a source like any other.
     */
    public record Beam(BlockPos source, BeamPath path, long flux, boolean relay, boolean exit) {
        /** A relay that is not loaded sends nothing by itself. */
        static final Codec<Beam> CODEC = RecordCodecBuilder.create(beam -> beam.group(
                BlockPos.CODEC.fieldOf("source").forGetter(Beam::source),
                BeamPath.CODEC.fieldOf("path").forGetter(Beam::path),
                Codec.LONG.optionalFieldOf("flux", 0L).forGetter(b -> b.relay() ? 0L : b.flux()),
                Codec.BOOL.optionalFieldOf("relay", false).forGetter(Beam::relay),
                Codec.BOOL.optionalFieldOf("exit", false).forGetter(Beam::exit)).apply(beam, Beam::new));

        public Beam(BlockPos source, BeamPath path, long flux, boolean relay) {
            this(source, path, flux, relay, false);
        }

        /** Whether riders can get on right where it starts. */
        public boolean boardable() {
            return relay || exit;
        }

        /** Whether it ends in whatever takes beams at {@code pos}. */
        public boolean feeds(BlockPos pos) {
            return path.end() == BeamEnd.RECEIVED && pos.equals(path.target());
        }
    }

    /** The shining beams by what they touch, and how much those carry whose light comes through machines that stand still. */
    private record Light(Map<BlockPos, List<Beam>> touching, Map<BlockPos, Long> remote) {}

    private record Station(BlockPos pos, String name) {
        static final Codec<Station> CODEC = RecordCodecBuilder.create(station -> station.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Station::pos),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Station::name)).apply(station, Station::new));
    }

    public static final Codec<BeamNetwork> CODEC = RecordCodecBuilder.create(network -> network.group(
            Beam.CODEC.listOf().fieldOf("beams").forGetter(n -> List.copyOf(n.beams.values())),
            Station.CODEC.listOf().fieldOf("stations").forGetter(n -> n.stations.entrySet().stream()
                    .map(station -> new Station(station.getKey(), station.getValue())).toList()),
            BlockPos.CODEC.listOf().optionalFieldOf("order", List.of()).forGetter(n -> List.copyOf(n.order))).apply(network, BeamNetwork::new));
    private static final SavedDataType<BeamNetwork> TYPE = new SavedDataType<>(Photonfluxion.id("beam_network"), BeamNetwork::new, CODEC);

    private final Map<BlockPos, Beam> beams = new HashMap<>();
    /** The middle of every platform, and what it is called. */
    private final Map<BlockPos, String> stations = new HashMap<>();
    /** The platforms players arranged, in their order; the same for every Photon Rider Controller of the level. */
    private final List<BlockPos> order = new ArrayList<>();
    /** When each machine last told about its beam. Not saved: at first all of them stand still. */
    private final Map<BlockPos, Long> seen = new HashMap<>();
    /** As of {@link #time}; null until somebody asks. */
    private @Nullable Light light;
    private long time;
    /** The platforms that touch a block; null until somebody asks, and again when a platform comes or goes. */
    private @Nullable Map<BlockPos, List<BlockPos>> beside;

    public BeamNetwork() {}

    private BeamNetwork(List<Beam> beams, List<Station> stations, List<BlockPos> order) {
        beams.forEach(beam -> this.beams.put(beam.source(), beam));
        stations.forEach(station -> this.stations.put(station.pos(), station.name()));
        this.order.addAll(order);
    }

    public static BeamNetwork of(ServerLevel level) {
        BeamNetwork network = level.getDataStorage().computeIfAbsent(TYPE);
        if (network.time != level.getGameTime()) {
            network.time = level.getGameTime();
            network.light = null;
        }
        return network;
    }

    // ---- what the machines tell --------------------------------------------------------------------------------------------

    public void see(Beam beam) {
        seen.put(beam.source(), time);
        if (!beam.equals(beams.put(beam.source(), beam))) {
            setDirty();
        }
    }

    public void see(BlockPos platform, String name) {
        if (!name.equals(stations.put(platform, name))) {
            beside = null;
            setDirty();
        }
    }

    /** There is no machine at {@code pos} any more. */
    public void forget(BlockPos pos) {
        seen.remove(pos);
        if (beams.remove(pos) != null | stations.remove(pos) != null | order.remove(pos)) {
            beside = null;
            setDirty();
        }
    }

    // ---- what is where -----------------------------------------------------------------------------------------------------

    /** The way that beam was last seen going, shining or not. */
    public @Nullable BeamPath path(BlockPos source) {
        Beam beam = beams.get(source);
        return beam == null ? null : beam.path();
    }

    /** Whether something at {@code pos} that takes beams also sends one: that is a Condenser or an Entangled Mirror. */
    public boolean isGateway(BlockPos pos) {
        return beams.containsKey(pos);
    }

    /** Whether {@code pos} is the middle of a platform. */
    public boolean isPlatform(BlockPos pos) {
        return stations.containsKey(pos);
    }

    /** The middles of the platforms that touch the machine at {@code pos}, always in the same order. */
    public List<BlockPos> beside(BlockPos pos) {
        if (beside == null) {
            Map<BlockPos, List<BlockPos>> touching = new HashMap<>();
            stations.keySet().stream().sorted().forEach(platform -> RiderStructure.around(platform)
                    .forEach(block -> touching.computeIfAbsent(block, b -> new ArrayList<>(1)).add(platform)));
            beside = touching;
        }
        return beside.getOrDefault(pos, List.of());
    }

    /** Empty when it has none, or when there is no platform. */
    public String nameOf(BlockPos platform) {
        return stations.getOrDefault(platform, "");
    }

    // ---- the order of the stations -----------------------------------------------------------------------------------------

    /** The place of every platform players arranged; the others are not in it. */
    public Map<BlockPos, Integer> places() {
        Map<BlockPos, Integer> places = new HashMap<>();
        order.forEach(platform -> places.put(platform, places.size()));
        return places;
    }

    /**
     * Puts these platforms in this order. They share out the places they had already, so the platforms between them that are
     * not listed, because no beams lead there from where the player is, stay where they are.
     */
    public void arrange(Collection<BlockPos> platforms) {
        Set<BlockPos> arranged = new LinkedHashSet<>(platforms);
        Set<BlockPos> added = new LinkedHashSet<>(arranged);
        order.forEach(added::remove);
        order.addAll(added);
        Iterator<BlockPos> next = arranged.iterator();
        order.replaceAll(platform -> arranged.contains(platform) ? next.next() : platform);
        setDirty();
    }

    /** Forgets the places of these platforms. */
    public void unarrange(Collection<BlockPos> platforms) {
        if (order.removeAll(Set.copyOf(platforms))) {
            setDirty();
        }
    }

    // ---- light -------------------------------------------------------------------------------------------------------------

    /** The shining beams that leave the machine at {@code pos}, bounce off the Mirror there, or end in that machine or platform. */
    public List<Beam> at(BlockPos pos) {
        return light().touching().getOrDefault(pos, List.of());
    }

    /**
     * What the Condenser at {@code pos} would send if the machines its light comes through did not stand still. 0 when none
     * of them does, because then it has what there is, and when no light would come.
     */
    public long remote(BlockPos pos) {
        return light().remote().getOrDefault(pos, 0L);
    }

    /** The beam of the Condenser that takes this one; an Entangled Mirror sends it somewhere else. */
    public @Nullable Beam next(Beam beam) {
        BlockPos target = beam.path().target();
        return target == null || !beam.feeds(target) ? null
                : at(target).stream().filter(next -> next.relay() && next.source().equals(target)).findFirst().orElse(null);
    }

    private Light light() {
        if (light == null) {
            light = follow();
        }
        return light;
    }

    /** In a chunk that is not loaded, or at the edge of the loaded ones, where nothing runs. */
    private boolean standsStill(Beam beam) {
        Long last = seen.get(beam.source());
        return last == null || time - last > REPORT_INTERVAL;
    }

    /**
     * Follows the light from its sources, the brightest beam first, so that every Condenser is looked at once, with the
     * strongest beam that feeds it. The others would make it brighter, not reach further.
     */
    private Light follow() {
        record Lit(Beam beam, long flux, boolean remote) {}
        PriorityQueue<Lit> brightest = new PriorityQueue<>(Comparator.comparingLong(Lit::flux).reversed());
        for (Beam beam : beams.values()) {
            // what a Condenser last passed on is gone; what a source last made, it makes again
            if (beam.flux() > 0L && !(beam.relay() && standsStill(beam))) {
                brightest.add(new Lit(beam, beam.flux(), false));
            }
        }
        Map<BlockPos, List<Beam>> touching = new HashMap<>();
        Map<BlockPos, Long> remote = new HashMap<>();
        Set<BlockPos> followed = new HashSet<>();
        for (Lit from = brightest.poll(); from != null; from = brightest.poll()) {
            Beam beam = from.beam();
            if (!followed.add(beam.source())) {
                continue;
            }
            touched(beam).forEach(pos -> touching.computeIfAbsent(pos, p -> new ArrayList<>()).add(beam));
            if (from.remote()) {
                remote.put(beam.source(), from.flux());
            }
            Beam fed = beam.path().target() == null || !beam.feeds(beam.path().target()) ? null : beams.get(beam.path().target());
            long flux = PhotonCondenserBlockEntity.passedOn(BeamTracer.attenuate(from.flux(), beam.path().mirrors().size()));
            if (fed != null && fed.relay() && flux > 0L) {
                brightest.add(new Lit(fed, flux, from.remote() || standsStill(beam)));
            }
        }
        return new Light(touching, remote);
    }

    private Set<BlockPos> touched(Beam beam) {
        Set<BlockPos> touched = new LinkedHashSet<>(beam.path().mirrors());
        if (beam.boardable()) {
            touched.add(beam.source());
        }
        BlockPos target = beam.path().target();
        if (target != null && beam.feeds(target) && (isGateway(target) || isPlatform(target))) {
            touched.add(target);
        }
        return touched;
    }
}

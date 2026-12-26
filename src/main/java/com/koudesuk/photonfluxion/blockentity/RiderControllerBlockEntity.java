package com.koudesuk.photonfluxion.blockentity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamNetwork;
import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.menu.RiderControllerMenu;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.rider.RiderRoute;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Photon Rider Controller: says where the Photon Rider it touches sends its riders. The choice is any platform the beams
 * lead to, however many stations lie between and also with changes on the way, or simply the next one; riders take the
 * shortest way there. The choice stays until somebody changes it. Riders leave by
 * its GUI, by a redstone pulse to it, or by one to the platform itself.
 */
public class RiderControllerBlockEntity extends MachineBlockEntity {
    public static final int STATUS = 0;
    private static final int WATCH_INTERVAL = 10;

    /** The middle of the platform to go to; null for the next one. */
    private @Nullable BlockPos destination;
    /** Whether redstone powered it in the last tick: only the change from off to on sends anybody. */
    private boolean powered;

    public RiderControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RIDER_CONTROLLER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.RIDER_CONTROLLER;
    }

    @Override
    public void serverTick(ServerLevel level) {
        boolean signal = hasSignal(level);
        boolean pulse = signal && !powered;
        if (signal != powered) {
            powered = signal;
            setChanged();
        }
        if (pulse) {
            depart(level);
        }
        if (level.getGameTime() % WATCH_INTERVAL == 0) {
            status = way(level, platform());
            updateActive(status == MachineStatus.RIDER_READY);
        }
    }

    /** The platform it controls: the one it touches. */
    public @Nullable PhotonRiderBlockEntity platform() {
        if (level == null) {
            return null;
        }
        for (Direction side : Direction.values()) {
            BlockPos pos = RiderStructure.platformAt(level, worldPosition.relative(side));
            if (pos != null && level.getBlockEntity(pos) instanceof PhotonRiderBlockEntity platform) {
                return platform;
            }
        }
        return null;
    }

    public @Nullable BlockPos destination() {
        return destination;
    }

    /** Whether riders can get where this controller sends them; another one at the same platform may send them elsewhere. */
    private MachineStatus way(ServerLevel level, @Nullable PhotonRiderBlockEntity platform) {
        return platform == null ? MachineStatus.NO_PLATFORM : RiderRoute.find(level, platform.getBlockPos(), destination).status();
    }

    // ---- from the GUI or a computer --------------------------------------------------------------------------------------

    /** Names the platform and sets where its riders go. Whether they can get there shows in the status. */
    public void set(String station, @Nullable BlockPos destination) {
        PhotonRiderBlockEntity platform = platform();
        String name = StringUtil.truncateStringIfNecessary(StringUtil.filterText(station).strip(), PhotonRiderBlockEntity.NAME_LENGTH, false);
        if (platform != null && !platform.name().equals(name)) {
            platform.rename(name);
        }
        this.destination = destination;
        setChanged();
    }

    /** Sends everybody on the platform on their way; returns how many left. */
    public int depart(ServerLevel level) {
        PhotonRiderBlockEntity platform = platform();
        return platform == null ? 0 : platform.launch(level, destination);
    }

    /**
     * Puts the stations in this order, here and in the lists of all other controllers of the level: those riders can get to
     * from here and this one. With none given they go back to the nearest first.
     */
    public void arrange(ServerLevel level, List<BlockPos> order) {
        PhotonRiderBlockEntity platform = platform();
        if (platform == null) {
            return;
        }
        BeamNetwork network = BeamNetwork.of(level);
        Set<BlockPos> known = new HashSet<>(Set.of(platform.getBlockPos()));
        RiderRoute.ahead(network, platform.getBlockPos()).forEach(route -> known.add(route.to()));
        if (order.isEmpty()) {
            network.unarrange(known);
        } else {
            network.arrange(order.stream().filter(known::contains).toList());
        }
    }

    /** What its GUI shows. */
    public RiderStationsPayload stations(ServerLevel level, int containerId) {
        PhotonRiderBlockEntity platform = platform();
        List<RiderStationsPayload.Station> stations = new ArrayList<>();
        if (platform != null) {
            for (RiderRoute route : RiderRoute.ahead(BeamNetwork.of(level), platform.getBlockPos())) {
                stations.add(new RiderStationsPayload.Station(route.to(), nameOf(level, route.to()), Mth.ceil(route.length())));
            }
        }
        if (destination != null && stations.stream().noneMatch(station -> station.pos().equals(destination))) {
            stations.add(new RiderStationsPayload.Station(destination, nameOf(level, destination), RiderStationsPayload.OUT_OF_REACH));
        }
        // the ones nobody arranged come after the others, still the nearest first
        Map<BlockPos, Integer> places = BeamNetwork.of(level).places();
        ToIntFunction<BlockPos> place = pos -> places.getOrDefault(pos, Integer.MAX_VALUE);
        List<RiderStationsPayload.Station> listed = stations.stream().limit(RiderStationsPayload.MAX_STATIONS)
                .sorted(Comparator.comparingInt(station -> place.applyAsInt(station.pos()))).toList();
        Optional<BlockPos> chosen = Optional.ofNullable(destination);
        if (platform == null) {
            return new RiderStationsPayload(containerId, way(level, null), 0, "", chosen, Optional.empty(), listed);
        }
        int own = place.applyAsInt(platform.getBlockPos());
        int before = (int) listed.stream().filter(station -> place.applyAsInt(station.pos()) < own).count();
        return new RiderStationsPayload(containerId, way(level, platform), platform.riders(level).size(), platform.name(), chosen,
                Optional.of(new RiderStationsPayload.Here(platform.getBlockPos(), before)), listed);
    }

    private static String nameOf(ServerLevel level, BlockPos platform) {
        return BeamNetwork.of(level).nameOf(platform);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new RiderControllerMenu(containerId, inventory, this);
    }

    // ---- readings ------------------------------------------------------------------------------------------------------

    @Override
    public int menuValue(int index) {
        return index == STATUS ? status.ordinal() : 0;
    }

    private Component destinationLine() {
        if (destination == null) {
            return line("rider_destination_next");
        }
        String name = level instanceof ServerLevel server ? nameOf(server, destination) : "";
        return line("rider_destination", PhotonRiderBlockEntity.label(name, destination));
    }

    @Override
    public List<Component> diagnostics() {
        PhotonRiderBlockEntity platform = platform();
        return platform == null ? List.of(line("status", status.component()), destinationLine())
                : List.of(line("status", status.component()),
                        line("station", PhotonRiderBlockEntity.label(platform.name(), platform.getBlockPos())), destinationLine());
    }

    @Override
    public List<Component> storedContents() {
        return destination == null ? List.of() : List.of(destinationLine());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        destination = input.read("destination", BlockPos.CODEC).orElse(null);
        powered = input.getBooleanOr("powered", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("destination", BlockPos.CODEC, destination);
        output.putBoolean("powered", powered);
    }
}

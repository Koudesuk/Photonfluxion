package com.koudesuk.photonfluxion.blockentity;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamNetwork;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;
import com.koudesuk.photonfluxion.rider.RiderRoute;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Controller (middle cell) of a Photon Rider platform. While shining beams join it to another platform ({@link RiderRoute}),
 * a redstone pulse sends every player standing on it there at once, each to the same spot on the other platform. That is the
 * next one, unless a Photon Rider Controller beside it ({@link RiderControllerBlockEntity}) says where to go.
 */
public class PhotonRiderBlockEntity extends MachineBlockEntity implements BeamReceiver {
    public static final int STATUS = 0, LINKED = 1, LINK_X = 2, LINK_Y = 3, LINK_Z = 4, LENGTH_X10 = 5, RIDERS = 6;
    /** Ticks between two looks at the beams; a pulse looks at once. */
    private static final int WATCH_INTERVAL = 10;
    /** Room above the platform that still counts as standing on it, for whoever is jumping. */
    private static final double HEADROOM = 0.5;
    /** Most characters of a station's name. */
    public static final int NAME_LENGTH = 32;

    /** A player on their way to {@code landing}. */
    private record Departure(ServerPlayer player, Vec3 landing) {}

    /** What the station is called, empty for one without a name; set with a Photon Rider Controller. */
    private String name = "";
    private @Nullable RiderRoute route;
    /** Whether redstone powered it in the last tick: only the change from off to on sends anybody. */
    private boolean powered;
    /** Whether players leave from here, for the light rings; synced to clients (never saved). */
    private boolean departure;

    public PhotonRiderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_RIDER.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.RIDER;
    }

    /** Whether this is where the ride starts; otherwise it ends here. Only means anything while the platform is active. */
    public boolean isDeparture() {
        return departure;
    }

    /** The beam ends here for good. Taking it keeps a Photon Releaser shining, which stops without a receiver. */
    @Override
    public void receiveBeam(BeamKind kind, long flux, Vec3 direction, BlockPos source) {}

    @Override
    public void serverTick(ServerLevel level) {
        boolean signal = hasSignal(level);
        boolean pulse = signal && !powered;
        if (signal != powered) {
            powered = signal;
            setChanged();
        }
        if (pulse) {
            launch(level, destination(level));
        }
        if (level.getGameTime() % WATCH_INTERVAL == 0) {
            look(level);
            updateActive(route != null);
            syncDeparture(status == MachineStatus.RIDER_READY);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            BeamNetwork.of(server).see(worldPosition, name);
        }
    }

    /** Finds out where a pulse to the platform would send riders now. */
    private void look(ServerLevel level) {
        BeamNetwork.of(level).see(worldPosition, name);
        RiderRoute.Found found = RiderRoute.find(level, worldPosition, destination(level));
        status = found.status();
        route = found.route();
    }

    /**
     * Where a pulse to the platform itself sends riders: where the first Photon Rider Controller beside it with a destination
     * says; null for the next platform. A pulse to a controller goes by that controller alone.
     */
    private @Nullable BlockPos destination(ServerLevel level) {
        for (BlockPos pos : RiderStructure.around(worldPosition)) {
            if (LoadedChunks.blockEntity(level, pos) instanceof RiderControllerBlockEntity controller
                    && controller.destination() != null && controller.platform() == this) {
                return controller.destination();
            }
        }
        return null;
    }

    /** A signal to any of its cells. */
    @Override
    protected boolean readSignal(ServerLevel level) {
        for (BlockPos cell : RiderStructure.cells(worldPosition)) {
            if (level.hasNeighborSignal(cell)) {
                return true;
            }
        }
        return false;
    }

    private void syncDeparture(boolean now) {
        if (now != departure) {
            departure = now;
            syncToClient();
        }
    }

    // ---- the station -----------------------------------------------------------------------------------------------------

    public String name() {
        return name;
    }

    public void rename(String name) {
        this.name = name;
        setChanged();
        if (level instanceof ServerLevel server) {
            BeamNetwork.of(server).see(worldPosition, name);
        }
    }

    /** How a station is written wherever there is room for one line: its name, else where it is. */
    public static Component label(String name, BlockPos pos) {
        return Component.literal(name.isEmpty() ? pos.toShortString() : name);
    }

    /** A named station has its name above its GUI. */
    @Override
    public Component getDisplayName() {
        return name.isEmpty() ? super.getDisplayName() : Component.literal(name);
    }

    // ---- riders --------------------------------------------------------------------------------------------------------

    List<ServerPlayer> riders(ServerLevel level) {
        AABB room = RiderStructure.room(worldPosition).expandTowards(0.0, HEADROOM, 0.0);
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isPassenger() && room.contains(player.position()));
    }

    /**
     * Sends everybody on the platform to {@code destination}, with null to the next platform; whoever would not fit there
     * stays. Returns how many left.
     */
    int launch(ServerLevel level, @Nullable BlockPos destination) {
        RiderRoute.Found found = RiderRoute.find(level, worldPosition, destination);
        RiderRoute route = found.route();
        List<ServerPlayer> riders = riders(level);
        if (found.status() != MachineStatus.RIDER_READY || route == null || riders.isEmpty() || !isThere(level, route.to())) {
            return 0;
        }
        List<Departure> departures = new ArrayList<>();
        for (ServerPlayer player : riders) {
            Vec3 landing = landing(level, player, route.to());
            if (landing != null) {
                departures.add(new Departure(player, landing));
            }
        }
        int left = 0;
        for (Departure leaving : departures) {
            ServerPlayer player = leaving.player();
            if (PhotonRideEntity.carry(player, route.ride(player.position(), leaving.landing(), player.getBbHeight(),
                    player.getEyeHeight(Pose.STANDING)), departures.size())) {
                left++;
            }
        }
        return left;
    }

    /**
     * Whether that platform is where it was last seen. Its chunks are read for this if they are not loaded, which also shows
     * whether there is still room on it.
     */
    private static boolean isThere(ServerLevel level, BlockPos platform) {
        RiderStructure.cells(platform).forEach(level::getChunk);
        if (platform.equals(RiderStructure.platformAt(level, platform))) {
            return true;
        }
        BeamNetwork.of(level).forget(platform);
        return false;
    }

    /** The same spot on the other platform, else its middle, else null: there is no room for them. */
    private @Nullable Vec3 landing(ServerLevel level, ServerPlayer player, BlockPos to) {
        Vec3 same = player.position().add(Vec3.atLowerCornerOf(to.subtract(worldPosition)));
        Vec3 middle = Vec3.atBottomCenterOf(to).add(0.0, RiderStructure.FLOOR, 0.0);
        for (Vec3 spot : List.of(same, middle)) {
            // a hair smaller, so that standing on the floor does not count as being in it
            if (level.noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())).deflate(1.0E-5))) {
                return spot;
            }
        }
        return null;
    }

    // ---- readings ------------------------------------------------------------------------------------------------------

    private BlockPos link() {
        return route == null ? BlockPos.ZERO : route.other(worldPosition);
    }

    /** Length of the ride along the beams, from middle to middle. */
    private int lengthX10() {
        return route == null ? 0 : (int) Math.round(route.length() * 10.0);
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case LINKED -> route != null ? 1 : 0;
            case LINK_X -> link().getX();
            case LINK_Y -> link().getY();
            case LINK_Z -> link().getZ();
            case LENGTH_X10 -> lengthX10();
            case RIDERS -> level instanceof ServerLevel server ? riders(server).size() : 0;
            default -> 0;
        };
    }

    @Override
    public List<Component> diagnostics() {
        List<Component> lines = new ArrayList<>(List.of(
                line("status", status.component()),
                route == null ? line("rider_link_none") : line("rider_link", link().toShortString(), tenths(lengthX10())),
                line("riders", menuValue(RIDERS))));
        lines.addAll(1, storedContents());
        return lines;
    }

    @Override
    public List<Component> storedContents() {
        return name.isEmpty() ? List.of() : List.of(line("station", name));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String stored = input.getStringOr("name", "");
        name = stored.substring(0, Math.min(stored.length(), NAME_LENGTH));
        powered = input.getBooleanOr("powered", false);
        departure = input.getBooleanOr("departure", false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("departure", departure);
        return tag;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!name.isEmpty()) {
            output.putString("name", name);
        }
        output.putBoolean("powered", powered);
    }
}

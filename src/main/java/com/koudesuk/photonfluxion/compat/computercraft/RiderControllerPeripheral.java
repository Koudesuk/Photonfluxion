package com.koudesuk.photonfluxion.compat.computercraft;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.blockentity.RiderControllerBlockEntity;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload.Station;

import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Photon Rider Controller: everything its screen does.
 * <pre>
 * getStations()              -> every platform its beams lead to, the nearest first: { { x, y, z, name, distance }, ... }
 * getStationName()           -> the name of the platform it touches ("" when it has none)
 * setStationName(name)       -> renames that platform; returns the name actually set
 * getDestination()           -> { x, y, z, name }, or nil for the next platform
 * setDestination(name)       -> sends riders to the nearest platform of that name
 * setDestination(x, y, z)    -> sends riders to the platform there, as getStations() lists it
 * clearDestination()         -> sends riders to the next platform
 * getRiders()                -> how many players stand on the platform
 * depart()                   -> sends them on their way; returns how many left
 * </pre>
 * All but getDestination() and getRiders() are errors while it touches no platform.
 */
public final class RiderControllerPeripheral extends MachinePeripheral {
    private final RiderControllerBlockEntity controller;

    RiderControllerPeripheral(RiderControllerBlockEntity controller) {
        super(controller);
        this.controller = controller;
    }

    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getStations() throws LuaException {
        return reachable().stream().map(station -> Map.<String, Object>of("x", station.pos().getX(), "y", station.pos().getY(),
                "z", station.pos().getZ(), "name", station.name(), "distance", station.distance())).toList();
    }

    @LuaFunction(mainThread = true)
    public final String getStationName() throws LuaException {
        return platform().name();
    }

    @LuaFunction(mainThread = true)
    public final String setStationName(String name) throws LuaException {
        PhotonRiderBlockEntity platform = platform();
        controller.set(name, controller.destination());
        return platform.name();
    }

    @LuaFunction(mainThread = true)
    public final @Nullable Map<String, Object> getDestination() throws LuaException {
        BlockPos to = controller.destination();
        if (to == null) {
            return null;
        }
        String name = look().stations().stream().filter(station -> station.pos().equals(to)).map(Station::name).findFirst().orElse("");
        return Map.of("x", to.getX(), "y", to.getY(), "z", to.getZ(), "name", name);
    }

    @LuaFunction(mainThread = true)
    public final void setDestination(IArguments arguments) throws LuaException {
        if (arguments.get(0) instanceof String name) {
            choose(station -> station.name().equals(name));
        } else {
            BlockPos pos = new BlockPos(arguments.getInt(0), arguments.getInt(1), arguments.getInt(2));
            choose(station -> station.pos().equals(pos));
        }
    }

    @LuaFunction(mainThread = true)
    public final void clearDestination() throws LuaException {
        controller.set(platform().name(), null);
    }

    @LuaFunction(mainThread = true)
    public final int getRiders() throws LuaException {
        return look().riders();
    }

    @LuaFunction(mainThread = true)
    public final int depart() throws LuaException {
        platform();
        return controller.depart(level());
    }

    private void choose(Predicate<Station> wanted) throws LuaException {
        for (Station station : reachable()) {
            if (wanted.test(station)) {
                controller.set(platform().name(), station.pos());
                return;
            }
        }
        throw new LuaException("The beams lead to no such platform");
    }

    private List<Station> reachable() throws LuaException {
        platform();
        return look().stations().stream().filter(station -> station.distance() != RiderStationsPayload.OUT_OF_REACH)
                .sorted(Comparator.comparingInt(Station::distance)).toList();
    }

    /** What its screen would show now. */
    private RiderStationsPayload look() throws LuaException {
        return controller.stations(level(), 0);
    }

    private PhotonRiderBlockEntity platform() throws LuaException {
        PhotonRiderBlockEntity platform = controller.platform();
        if (platform == null) {
            throw new LuaException("There is no Photon Rider next to this controller");
        }
        return platform;
    }

    private ServerLevel level() throws LuaException {
        if (controller.getLevel() instanceof ServerLevel level) {
            return level;
        }
        throw new LuaException("The controller is gone");
    }
}

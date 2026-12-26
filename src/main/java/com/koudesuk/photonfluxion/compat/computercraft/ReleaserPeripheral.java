package com.koudesuk.photonfluxion.compat.computercraft;

import java.util.Map;

import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;

import dan200.computercraft.api.lua.LuaFunction;

/**
 * Photon Releaser:
 * <pre>
 * getPhotons()        -> { stored, capacity }
 * getOutputLimit()    -> the most Photon/t it sends
 * setOutputLimit(n)   -> sets that, from 0 (off) to the most the config allows; returns the limit actually set
 * </pre>
 */
public final class ReleaserPeripheral extends MachinePeripheral {
    private final PhotonReleaserBlockEntity releaser;

    ReleaserPeripheral(PhotonReleaserBlockEntity releaser) {
        super(releaser);
        this.releaser = releaser;
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getPhotons() {
        return stored(releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), releaser.menuValue(PhotonReleaserBlockEntity.PHOTON_CAPACITY));
    }

    @LuaFunction(mainThread = true)
    public final int getOutputLimit() {
        return releaser.menuValue(PhotonReleaserBlockEntity.SETTING);
    }

    @LuaFunction(mainThread = true)
    public final int setOutputLimit(int limit) {
        releaser.limitOutput(limit);
        return getOutputLimit();
    }
}

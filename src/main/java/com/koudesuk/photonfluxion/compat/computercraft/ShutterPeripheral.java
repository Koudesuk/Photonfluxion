package com.koudesuk.photonfluxion.compat.computercraft;

import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;

import dan200.computercraft.api.lua.LuaFunction;

/**
 * Optical Shutter:
 * <pre>
 * align() -> turns it square to the beam that comes closest to its middle; false when there is no beam
 * </pre>
 */
public final class ShutterPeripheral extends MachinePeripheral {
    private final OpticalShutterBlockEntity shutter;

    ShutterPeripheral(OpticalShutterBlockEntity shutter) {
        super(shutter);
        this.shutter = shutter;
    }

    @LuaFunction(mainThread = true)
    public final boolean align() {
        return shutter.align();
    }
}

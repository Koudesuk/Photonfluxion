package com.koudesuk.photonfluxion.compat.computercraft;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorMachine;
import com.koudesuk.photonfluxion.machine.Aimable;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.registry.ModFluids;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * CC: Tweaked peripheral for every machine (the parts of a chamber or a Photon Rider expose the whole). Type
 * {@code photonfluxion_<kind>}. All functions run on the server thread. Some machines add their own in a subclass.
 * <pre>
 * getKind()        -> "collector" | "condenser" | "mirror" | "chamber" | ... (MachineKind)
 * getStatus()      -> status id, e.g. "firing_powered"
 * getDiagnostics() -> the Photon Detector lines as plain text
 * getEnergy()      -> { stored, capacity } or nil for machines without FE
 * getLiquid()      -> { stored, capacity } in mB of Liquid Photon, or nil for machines without a tank
 * getAngles()      -> { yaw, pitch } (Condenser, mirrors, Shutter)
 * setAngles(y, p)  -> turns the machine (clamped to its limits); returns the angles actually set
 * getRedstoneSteps()       -> { yaw, pitch }: degrees a mirror turns per redstone level (0 = ignores redstone)
 * setRedstoneSteps(y, p)   -> sets them (clamped to -24..24); returns the steps actually set
 * </pre>
 */
public class MachinePeripheral implements IPeripheral {
    private final MachineBlockEntity machine;

    public MachinePeripheral(MachineBlockEntity machine) {
        this.machine = machine;
    }

    @Override
    public String getType() {
        return "photonfluxion_" + kind();
    }

    @Override
    public boolean equals(@Nullable IPeripheral other) {
        return other instanceof MachinePeripheral peripheral && peripheral.machine == machine;
    }

    @Override
    public Object getTarget() {
        return machine;
    }

    private String kind() {
        return machine.kind().name().toLowerCase(Locale.ROOT);
    }

    @LuaFunction(mainThread = true)
    public final String getKind() {
        return kind();
    }

    @LuaFunction(mainThread = true)
    public final String getStatus() {
        return machine.status().name().toLowerCase(Locale.ROOT);
    }

    @LuaFunction(mainThread = true)
    public final List<String> getDiagnostics() {
        return machine.diagnostics().stream().map(Component::getString).toList();
    }

    @LuaFunction(mainThread = true)
    public final @Nullable Map<String, Object> getEnergy() {
        if (machine.getLevel() == null) {
            return null;
        }
        EnergyHandler energy = machine.getLevel().getCapability(Capabilities.Energy.BLOCK, machine.getBlockPos(), null);
        return energy == null ? null : stored(energy.getAmountAsLong(), energy.getCapacityAsLong());
    }

    @LuaFunction(mainThread = true)
    public final @Nullable Map<String, Object> getLiquid() {
        if (machine.getLevel() == null) {
            return null;
        }
        ResourceHandler<FluidResource> tank = machine.getLevel().getCapability(Capabilities.Fluid.BLOCK, machine.getBlockPos(), null);
        return tank == null ? null : stored(tank.getAmountAsLong(0), tank.getCapacityAsLong(0, FluidResource.of(ModFluids.LIQUID_PHOTON.get())));
    }

    static Map<String, Object> stored(long stored, long capacity) {
        return Map.of("stored", stored, "capacity", capacity);
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getAngles() throws LuaException {
        Aimable aimable = aimable();
        return Map.of("yaw", aimable.gimbal().yaw(), "pitch", aimable.gimbal().pitch());
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> setAngles(double yaw, double pitch) throws LuaException {
        aimable().setAngles(new Angles(yaw, pitch));
        return getAngles();
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getRedstoneSteps() throws LuaException {
        MirrorMachine mirror = mirror();
        return Map.of("yaw", mirror.yawStep(), "pitch", mirror.pitchStep());
    }

    /** Like the Mirror's screen: the mirror turns at once if it gets a signal. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> setRedstoneSteps(double yaw, double pitch) throws LuaException {
        mirror().setRedstoneSteps(yaw, pitch);
        return getRedstoneSteps();
    }

    private MirrorMachine mirror() throws LuaException {
        if (machine instanceof MirrorMachine mirror) {
            return mirror;
        }
        throw new LuaException("Only mirrors have redstone steps");
    }

    private Aimable aimable() throws LuaException {
        if (machine instanceof Aimable aimable) {
            return aimable;
        }
        throw new LuaException("This machine cannot be turned");
    }
}

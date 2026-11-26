package com.koudesuk.photonfluxion.compat.computercraft;

import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModBlocks;

import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Only called when CC: Tweaked is installed. */
public final class ComputerCraftCompat {
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PeripheralCapability.get(), ModBlockEntities.PHOTON_COLLECTOR.get(), (machine, side) -> new MachinePeripheral(machine));
        event.registerBlockEntity(PeripheralCapability.get(), ModBlockEntities.PHOTON_CONDENSER.get(), (machine, side) -> new MachinePeripheral(machine));
        event.registerBlockEntity(PeripheralCapability.get(), ModBlockEntities.MIRROR.get(), (machine, side) -> new MachinePeripheral(machine));
        event.registerBlockEntity(PeripheralCapability.get(), ModBlockEntities.COLLISION_CHAMBER.get(), (machine, side) -> new MachinePeripheral(machine));
        event.registerBlockEntity(PeripheralCapability.get(), ModBlockEntities.PHOTON_ACTIVATOR.get(), (machine, side) -> new MachinePeripheral(machine));
        event.registerBlock(PeripheralCapability.get(), (level, pos, state, blockEntity, side) -> {
            MachineBlockEntity machine = MachineBlockEntity.at(level, pos);
            return machine == null ? null : new MachinePeripheral(machine);
        }, ModBlocks.COLLISION_CHAMBER_PART.get());
    }

    private ComputerCraftCompat() {}
}

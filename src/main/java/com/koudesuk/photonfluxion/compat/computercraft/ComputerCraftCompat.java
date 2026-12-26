package com.koudesuk.photonfluxion.compat.computercraft;

import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.RiderControllerBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModBlocks;

import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Only called when CC: Tweaked is installed. */
public final class ComputerCraftCompat {
    public static void register(RegisterCapabilitiesEvent event) {
        machine(event, ModBlockEntities.PHOTON_COLLECTOR.get());
        machine(event, ModBlockEntities.PHOTON_CONDENSER.get());
        machine(event, ModBlockEntities.MIRROR.get());
        machine(event, ModBlockEntities.COLLISION_CHAMBER.get());
        machine(event, ModBlockEntities.PHOTON_ACTIVATOR.get());
        machine(event, ModBlockEntities.PHOTON_LIQUEFIER.get());
        machine(event, ModBlockEntities.PHOTON_RELEASER.get());
        machine(event, ModBlockEntities.OPTICAL_SHUTTER.get());
        machine(event, ModBlockEntities.HARD_LIGHT_PROJECTOR.get());
        machine(event, ModBlockEntities.PHOTON_RIDER.get());
        machine(event, ModBlockEntities.RIDER_CONTROLLER.get());
        machine(event, ModBlockEntities.ENTANGLED_MIRROR.get());
        event.registerBlock(PeripheralCapability.get(), (level, pos, state, blockEntity, side) -> {
            MachineBlockEntity machine = MachineBlockEntity.at(level, pos);
            return machine == null ? null : peripheral(machine);
        }, ModBlocks.COLLISION_CHAMBER_PART.get(), ModBlocks.PHOTON_RIDER_PART.get());
    }

    private static <M extends MachineBlockEntity> void machine(RegisterCapabilitiesEvent event, BlockEntityType<M> type) {
        event.registerBlockEntity(PeripheralCapability.get(), type, (machine, side) -> peripheral(machine));
    }

    /** What every machine offers, and what only this kind does. */
    private static MachinePeripheral peripheral(MachineBlockEntity machine) {
        return switch (machine) {
            case PhotonLiquefierBlockEntity liquefier -> new LiquefierPeripheral(liquefier);
            case PhotonReleaserBlockEntity releaser -> new ReleaserPeripheral(releaser);
            case OpticalShutterBlockEntity shutter -> new ShutterPeripheral(shutter);
            case RiderControllerBlockEntity controller -> new RiderControllerPeripheral(controller);
            default -> new MachinePeripheral(machine);
        };
    }

    private ComputerCraftCompat() {}
}

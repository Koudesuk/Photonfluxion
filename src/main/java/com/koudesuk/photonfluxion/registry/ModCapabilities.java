package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.compat.computercraft.ComputerCraftCompat;

import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class ModCapabilities {
    public static void register(RegisterCapabilitiesEvent event) {
        // Condenser: FE input on every side except its front (beam output) face.
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.PHOTON_CONDENSER.get(),
                (condenser, side) -> condenser.energyFor(side));
        // Chamber: the controller exposes its buffer; the bottom-center part is the FE connector of the model.
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.COLLISION_CHAMBER.get(),
                (chamber, side) -> chamber.energy());
        event.registerBlock(Capabilities.Energy.BLOCK,
                (level, pos, state, blockEntity, side) -> ChamberStructure.connectorEnergy(level, pos, state),
                ModBlocks.COLLISION_CHAMBER_PART.get());
        // Activator: FE and items on the faces its side configuration opens (pipes and hoppers of every mod)
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.PHOTON_ACTIVATOR.get(),
                (activator, side) -> activator.energyFor(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.PHOTON_ACTIVATOR.get(),
                (activator, side) -> activator.itemsFor(side));
        // Liquefier: FE on every side; Liquid Photon on the faces its port configuration opens, the way its mode allows
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.PHOTON_LIQUEFIER.get(),
                (liquefier, side) -> liquefier.energy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.PHOTON_LIQUEFIER.get(),
                (liquefier, side) -> liquefier.pipesFor(side));
        // Releaser: Liquid Photon through its back, opposite to the beam
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.PHOTON_RELEASER.get(),
                (releaser, side) -> side == releaser.inputSide() ? releaser.input() : null);
        // Hard Light Projector: Liquid Photon and FE, each through the faces the player opens for it, never the front
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.HARD_LIGHT_PROJECTOR.get(),
                (projector, side) -> projector.liquidFor(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.HARD_LIGHT_PROJECTOR.get(),
                (projector, side) -> projector.energyFor(side));
        // optional: CC: Tweaked computers can read and steer machines
        if (ModList.get().isLoaded("computercraft")) {
            ComputerCraftCompat.register(event);
        }
    }

    private ModCapabilities() {}
}

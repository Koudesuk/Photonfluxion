package com.koudesuk.photonfluxion.compat.jade;

import com.koudesuk.photonfluxion.block.CollisionChamberPartBlock;
import com.koudesuk.photonfluxion.block.MachineBlock;

import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade (optional): looking at a machine shows its name; holding Jade's Show Details key (Left Shift by default) adds
 * the same live diagnostics as the Photon Detector.
 */
@WailaPlugin
public class PhotonJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(MachineInfoProvider.INSTANCE, MachineBlock.class);
        registration.registerBlockDataProvider(MachineInfoProvider.INSTANCE, CollisionChamberPartBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(MachineInfoProvider.Client.INSTANCE, MachineBlock.class);
        registration.registerBlockComponent(MachineInfoProvider.Client.INSTANCE, CollisionChamberPartBlock.class);
    }
}

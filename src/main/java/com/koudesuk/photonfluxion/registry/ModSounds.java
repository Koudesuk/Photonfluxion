package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sound events; which files they play is in the generated sounds.json ({@code datagen.ModSoundsProvider}), so a
 * resource pack can replace them without touching the code.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Photonfluxion.MODID);

    /** Photon Activator: the hum of the lasers while it works, replayed every few seconds like the beacon's. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ACTIVATOR_WORKING = register("block.photon_activator.working");
    /** Photon Activator: a batch of ingots activated. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ACTIVATOR_DONE = register("block.photon_activator.done");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Photonfluxion.id(name)));
    }

    private ModSounds() {}
}

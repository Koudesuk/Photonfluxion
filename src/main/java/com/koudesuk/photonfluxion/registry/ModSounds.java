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

    /** Photon Activator: the hum of its lasers while it works (a client loop). */
    public static final DeferredHolder<SoundEvent, SoundEvent> ACTIVATOR_WORKING = register("block.photon_activator.working");
    /** Photon Activator: the last batch done, nothing left to activate. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ACTIVATOR_DONE = register("block.photon_activator.done");
    /** Collision Chamber: its hum while it generates (a client loop, {@code client.sound.MachineLoops}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAMBER_HUM = register("block.collision_chamber.hum");
    /** Collision Chamber: one arc crawling over the receiver. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAMBER_ZAP = register("block.collision_chamber.zap");
    /** Collision Chamber: one arc discharging outward into the air. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAMBER_BURST = register("block.collision_chamber.burst");
    /** Photon Condenser: running while it emits (a client loop). */
    public static final DeferredHolder<SoundEvent, SoundEvent> CONDENSER_RUNNING = register("block.photon_condenser.running");
    /** Photon Liquefier: working, in either mode (a client loop). */
    public static final DeferredHolder<SoundEvent, SoundEvent> LIQUEFIER_RUNNING = register("block.photon_liquefier.running");
    /** Hard Light Projector: running while it projects (a client loop). */
    public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_RUNNING = register("block.hard_light_projector.running");
    /** Footsteps on a hard light road. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HARD_LIGHT_STEP = register("block.hard_light.step");
    /** Photon Rider: setting off (a client sound, {@code client.sound.RideSound}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> RIDER_DEPART = register("block.photon_rider.depart");
    /** Photon Rider: the light at the other platform has turned back into the rider. */
    public static final DeferredHolder<SoundEvent, SoundEvent> RIDER_ARRIVE = register("block.photon_rider.arrive");
    /** Two beams annihilating where they cross: a steady crackle (vanilla fire by default). */
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAM_CROSSING = register("beam.crossing");
    /** The burst that hurts whatever stands where beams cross (vanilla extinguish by default). */
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAM_CROSSING_BURST = register("beam.crossing_burst");

    /** An ingot and a pearl have become a pair of entangled crystals there (vanilla amethyst by default). */
    public static final DeferredHolder<SoundEvent, SoundEvent> CRYSTALS_ENTANGLED = register("beam.crystals_entangled");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Photonfluxion.id(name)));
    }

    private ModSounds() {}
}

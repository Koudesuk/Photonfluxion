package com.koudesuk.photonfluxion.datagen;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.registry.ModSounds;

import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.SoundDefinition;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;

/**
 * sounds.json. Our machines have their own files (mono OGG in assets/photonfluxion/sounds); the Activator's chime,
 * the Photon Rider and the crossing of beams play vanilla sounds, referenced as events so they follow vanilla's own
 * files. Every event has its own subtitle, and a resource pack can replace any of them without touching the code.
 */
public class ModSoundsProvider extends SoundDefinitionsProvider {
    public ModSoundsProvider(PackOutput output) {
        super(output, Photonfluxion.MODID);
    }

    @Override
    public void registerSounds() {
        // all done: the same sparkling chime as an ingot activated in the light
        add(ModSounds.ACTIVATOR_DONE, vanilla("block.photon_activator.done", "minecraft:block.amethyst_block.chime"));
        // seamless loops
        add(ModSounds.ACTIVATOR_WORKING, file("block.photon_activator.working", "block/photon_activator/working"));
        add(ModSounds.CHAMBER_HUM, file("block.collision_chamber.hum", "block/collision_chamber/hum"));
        // heard only right next to the condenser: silent from 4 blocks away
        add(ModSounds.CONDENSER_RUNNING, subtitled("block.photon_condenser.running")
                .with(sound(Photonfluxion.id("block/photon_condenser/running")).attenuationDistance(4)));
        // these are gone 8 blocks away
        add(ModSounds.LIQUEFIER_RUNNING, subtitled("block.photon_liquefier.running")
                .with(sound(Photonfluxion.id("block/photon_liquefier/running")).attenuationDistance(8)));
        add(ModSounds.PROJECTOR_RUNNING, subtitled("block.hard_light_projector.running")
                .with(sound(Photonfluxion.id("block/hard_light_projector/running")).attenuationDistance(8)));
        // one sound per arc, picked at random
        add(ModSounds.CHAMBER_ZAP, variants("block.collision_chamber.zap", "block/collision_chamber/zap", 8, 1.0F));
        add(ModSounds.CHAMBER_BURST, variants("block.collision_chamber.burst", "block/collision_chamber/burst", 4, 1.0F));
        // glass taps on five notes that go together in any order; as loud as vanilla footsteps at this volume
        add(ModSounds.HARD_LIGHT_STEP, variants("block.hard_light.step", "block/hard_light/step", 8, 0.25F));
        // vanilla's trip through a portal, which RideSound makes something else of, and one of its two teleport sounds: always
        // the same file, so that the sounds of riders who arrive together fall on top of each other
        add(ModSounds.RIDER_DEPART, vanilla("block.photon_rider.depart", "minecraft:block.portal.travel"));
        add(ModSounds.RIDER_ARRIVE, subtitled("block.photon_rider.arrive")
                .with(sound("minecraft:mob/endermen/portal")));
        add(ModSounds.BEAM_CROSSING, vanilla("beam.crossing", "minecraft:block.fire.ambient"));
        add(ModSounds.BEAM_CROSSING_BURST, vanilla("beam.crossing_burst", "minecraft:block.fire.extinguish"));
        add(ModSounds.CRYSTALS_ENTANGLED, vanilla("beam.crystals_entangled", "minecraft:block.amethyst_block.chime"));
    }

    private static SoundDefinition file(String event, String path) {
        return subtitled(event).with(sound(Photonfluxion.id(path)));
    }

    /** {@code path1} .. {@code pathN}. */
    private static SoundDefinition variants(String event, String path, int count, float volume) {
        SoundDefinition.Sound[] sounds = new SoundDefinition.Sound[count];
        for (int i = 0; i < count; i++) {
            sounds[i] = sound(Photonfluxion.id(path + (i + 1))).volume(volume);
        }
        return subtitled(event).with(sounds);
    }

    private static SoundDefinition vanilla(String event, String vanillaEvent) {
        return subtitled(event).with(sound(vanillaEvent, SoundDefinition.SoundType.EVENT));
    }

    private static SoundDefinition subtitled(String event) {
        return SoundDefinition.definition().subtitle("subtitles.photonfluxion." + event);
    }
}

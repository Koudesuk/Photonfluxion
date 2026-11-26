package com.koudesuk.photonfluxion.datagen;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.registry.ModSounds;

import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.SoundDefinition;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;

/**
 * sounds.json. Our events play vanilla sounds for now (referenced as events, so they follow vanilla's own files),
 * each with its own subtitle; a resource pack can give them real files without any code.
 */
public class ModSoundsProvider extends SoundDefinitionsProvider {
    public ModSoundsProvider(PackOutput output) {
        super(output, Photonfluxion.MODID);
    }

    @Override
    public void registerSounds() {
        // the lasers' hum: the beacon's ambient loop, replayed by the activator while it works
        add(ModSounds.ACTIVATOR_WORKING, SoundDefinition.definition()
                .subtitle("subtitles.photonfluxion.block.photon_activator.working")
                .with(sound("minecraft:block.beacon.ambient", SoundDefinition.SoundType.EVENT)));
        // a batch done: the same chime as an ingot activated in the light
        add(ModSounds.ACTIVATOR_DONE, SoundDefinition.definition()
                .subtitle("subtitles.photonfluxion.block.photon_activator.done")
                .with(sound("minecraft:block.amethyst_block.chime", SoundDefinition.SoundType.EVENT)));
    }
}

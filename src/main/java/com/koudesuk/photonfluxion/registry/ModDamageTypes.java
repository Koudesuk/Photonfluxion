package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;

import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageEffects;
import net.minecraft.world.damagesource.DamageType;

public final class ModDamageTypes {
    public static final ResourceKey<DamageType> PHOTON_BEAM = ResourceKey.create(Registries.DAMAGE_TYPE, Photonfluxion.id("photon_beam"));

    /** Datagen bootstrap; the JSON lands in data/photonfluxion/damage_type/. */
    public static void bootstrap(BootstrapContext<DamageType> context) {
        context.register(PHOTON_BEAM, new DamageType("photonfluxion.photonBeam", 0.1F, DamageEffects.BURNING));
    }

    private ModDamageTypes() {}
}

package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(Photonfluxion.MODID);

    /** One player on their way along a beam. Clients work out where it is by themselves, so it never sends its position. */
    public static final DeferredHolder<EntityType<?>, EntityType<PhotonRideEntity>> PHOTON_RIDE = ENTITIES.registerEntityType("photon_ride",
            PhotonRideEntity::new, MobCategory.MISC, builder -> builder
                    .sized(0.5F, 0.5F)
                    .noSummon()
                    .noLootTable()
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE));

    private ModEntities() {}
}

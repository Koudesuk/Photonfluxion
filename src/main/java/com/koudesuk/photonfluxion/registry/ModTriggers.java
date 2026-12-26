package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.advancement.ChamberGenerationTrigger;
import com.koudesuk.photonfluxion.advancement.PhotonRideTrigger;

import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.criterion.PlayerTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Advancement criterion triggers. */
public final class ModTriggers {
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, Photonfluxion.MODID);

    public static final DeferredHolder<CriterionTrigger<?>, ChamberGenerationTrigger> CHAMBER_GENERATION =
            TRIGGERS.register("chamber_generation", ChamberGenerationTrigger::new);
    /** {@code photonfluxion:beams_crossed}: a condensed beam owned by the player annihilated with a crossing beam. */
    public static final DeferredHolder<CriterionTrigger<?>, PlayerTrigger> BEAMS_CROSSED =
            TRIGGERS.register("beams_crossed", PlayerTrigger::new);
    /** {@code photonfluxion:activator_full_speed}: a Photon Activator owned by the player did a whole operation at full speed. */
    public static final DeferredHolder<CriterionTrigger<?>, PlayerTrigger> ACTIVATOR_FULL_SPEED =
            TRIGGERS.register("activator_full_speed", PlayerTrigger::new);
    /** {@code photonfluxion:road_projected}: a Hard Light Projector owned by the player is running. */
    public static final DeferredHolder<CriterionTrigger<?>, PlayerTrigger> ROAD_PROJECTED =
            TRIGGERS.register("road_projected", PlayerTrigger::new);
    /** {@code photonfluxion:entangled_both_ways}: an Entangled Mirror owned by the player takes in and sends out light at once. */
    public static final DeferredHolder<CriterionTrigger<?>, PlayerTrigger> ENTANGLED_BOTH_WAYS =
            TRIGGERS.register("entangled_both_ways", PlayerTrigger::new);
    public static final DeferredHolder<CriterionTrigger<?>, PhotonRideTrigger> PHOTON_RIDE =
            TRIGGERS.register("photon_ride", PhotonRideTrigger::new);

    private ModTriggers() {}
}

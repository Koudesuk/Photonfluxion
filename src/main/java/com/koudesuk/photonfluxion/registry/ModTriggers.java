package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.advancement.ChamberGenerationTrigger;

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

    private ModTriggers() {}
}

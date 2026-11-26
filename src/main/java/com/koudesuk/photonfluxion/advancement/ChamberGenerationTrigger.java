package com.koudesuk.photonfluxion.advancement;

import java.util.Optional;

import com.koudesuk.photonfluxion.registry.ModTriggers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.criterion.ContextAwarePredicate;
import net.minecraft.advancements.criterion.EntityPredicate;
import net.minecraft.advancements.criterion.MinMaxBounds;
import net.minecraft.advancements.criterion.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code photonfluxion:chamber_generation}: a Collision Chamber owned by the player generated {@code fe_per_tick}
 * FE in one tick. Same shape as vanilla's {@code construct_beacon} (a player predicate plus an int range).
 */
public class ChamberGenerationTrigger extends SimpleCriterionTrigger<ChamberGenerationTrigger.TriggerInstance> {
    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void trigger(ServerPlayer player, int fePerTick) {
        trigger(player, instance -> instance.fePerTick().matches(fePerTick));
    }

    public record TriggerInstance(Optional<ContextAwarePredicate> player, MinMaxBounds.Ints fePerTick)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                MinMaxBounds.Ints.CODEC.optionalFieldOf("fe_per_tick", MinMaxBounds.Ints.ANY).forGetter(TriggerInstance::fePerTick))
                .apply(i, TriggerInstance::new));

        /** At least {@code fePerTick} FE generated in one tick. */
        public static Criterion<TriggerInstance> atLeast(int fePerTick) {
            return ModTriggers.CHAMBER_GENERATION.get().createCriterion(
                    new TriggerInstance(Optional.empty(), MinMaxBounds.Ints.atLeast(fePerTick)));
        }
    }
}

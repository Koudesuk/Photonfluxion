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
import net.minecraft.util.Mth;

/**
 * {@code photonfluxion:photon_ride}: the player got to the end of a ride along {@code distance} blocks of beam, rounded up
 * like the distances that a Photon Rider Controller lists.
 */
public class PhotonRideTrigger extends SimpleCriterionTrigger<PhotonRideTrigger.TriggerInstance> {
    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void trigger(ServerPlayer player, double blocks) {
        int distance = Mth.ceil(blocks);
        trigger(player, instance -> instance.distance().matches(distance));
    }

    public record TriggerInstance(Optional<ContextAwarePredicate> player, MinMaxBounds.Ints distance)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                MinMaxBounds.Ints.CODEC.optionalFieldOf("distance", MinMaxBounds.Ints.ANY).forGetter(TriggerInstance::distance))
                .apply(i, TriggerInstance::new));

        /** A ride of at least that many blocks. */
        public static Criterion<TriggerInstance> atLeast(int distance) {
            return ModTriggers.PHOTON_RIDE.get().createCriterion(
                    new TriggerInstance(Optional.empty(), MinMaxBounds.Ints.atLeast(distance)));
        }
    }
}

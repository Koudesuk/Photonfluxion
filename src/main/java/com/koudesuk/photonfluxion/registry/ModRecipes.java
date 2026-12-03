package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.recipe.PhotonActivationRecipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Photon Activator's data-driven recipes ({@code photonfluxion:photon_activation}). */
public final class ModRecipes {
    public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Photonfluxion.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Photonfluxion.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<PhotonActivationRecipe>> PHOTON_ACTIVATION =
            TYPES.register("photon_activation", id -> RecipeType.<PhotonActivationRecipe>simple(id));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PhotonActivationRecipe>> PHOTON_ACTIVATION_SERIALIZER =
            SERIALIZERS.register("photon_activation",
                    () -> new RecipeSerializer<>(PhotonActivationRecipe.MAP_CODEC, PhotonActivationRecipe.STREAM_CODEC));

    private ModRecipes() {}
}

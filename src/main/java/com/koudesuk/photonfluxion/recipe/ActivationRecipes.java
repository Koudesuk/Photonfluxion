package com.koudesuk.photonfluxion.recipe;

import java.util.Collection;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.registry.ModRecipes;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/**
 * Finds the activation recipe of an item on either side. The server asks its recipe manager; the client keeps the
 * recipes the server sends at login and on {@code /reload} ({@link #onDatapackSync}), set by the client event handler.
 * Only plain items (no components) are activated, as before.
 */
public final class ActivationRecipes {
    private static volatile List<RecipeHolder<PhotonActivationRecipe>> client = List.of();

    public static @Nullable RecipeHolder<PhotonActivationRecipe> find(@Nullable Level level, ItemStack stack) {
        if (level == null || stack.isEmpty() || !stack.isComponentsPatchEmpty()) {
            return null;
        }
        if (level instanceof ServerLevel server) {
            return server.recipeAccess().getRecipeFor(ModRecipes.PHOTON_ACTIVATION.get(), new SingleRecipeInput(stack), server)
                    .orElse(null);
        }
        for (RecipeHolder<PhotonActivationRecipe> recipe : client) {
            if (recipe.value().input().test(stack)) {
                return recipe;
            }
        }
        return null;
    }

    public static boolean isIngredient(@Nullable Level level, ItemStack stack) {
        return find(level, stack) != null;
    }

    /** What the client knows (JEI, menu slot checks); empty outside a world. */
    public static List<RecipeHolder<PhotonActivationRecipe>> clientRecipes() {
        return client;
    }

    public static void setClientRecipes(Collection<RecipeHolder<PhotonActivationRecipe>> recipes) {
        client = List.copyOf(recipes);
    }

    /** Game bus: vanilla no longer sends every recipe to clients, so ask for ours. */
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(ModRecipes.PHOTON_ACTIVATION.get());
    }

    private ActivationRecipes() {}
}

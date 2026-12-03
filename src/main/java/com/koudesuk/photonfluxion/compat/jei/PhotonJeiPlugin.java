package com.koudesuk.photonfluxion.compat.jei;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.registry.ModItems;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * JEI (optional). Recipes are plain crafting recipes, which JEI already shows; this adds an information page
 * per item explaining what it does, and a page for the in-world light activation of Photonium Ingots.
 * Only loaded by JEI itself.
 */
@JeiPlugin
public class PhotonJeiPlugin implements IModPlugin {
    private static final Identifier UID = Photonfluxion.id("jei");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new LightActivationCategory(registration.getJeiHelpers().getGuiHelper()),
                new PhotonActivationCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ModItems.ITEMS.getEntries().forEach(item -> registration.addIngredientInfo(item.get(),
                Component.translatable("photonfluxion.jei.info." + item.getId().getPath())));
        registration.addRecipes(LightActivationCategory.TYPE, LightActivationCategory.recipes());
        registration.addRecipes(PhotonActivationCategory.TYPE, ActivationRecipes.clientRecipes());
    }

    /** The Photon Activator does the same transformation as a machine (its info page tells how). */
    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(LightActivationCategory.TYPE, ModItems.PHOTON_ACTIVATOR.get());
        registration.addCraftingStation(PhotonActivationCategory.TYPE, ModItems.PHOTON_ACTIVATOR.get());
    }
}

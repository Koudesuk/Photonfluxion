package com.koudesuk.photonfluxion.compat.jei;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.registry.ModFluids;
import com.koudesuk.photonfluxion.registry.ModItems;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * JEI (optional). Recipes are plain crafting recipes, which JEI already shows; this adds an information page
 * per item (and for Liquid Photon) explaining what it does, and pages for what happens in the world: the light activation
 * of Photonium Ingots and the birth of Entangled Photon Crystals. Only loaded by JEI itself.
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
                new PhotonActivationCategory(registration.getJeiHelpers().getGuiHelper()),
                new EntanglementCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ModItems.ITEMS.getEntries().forEach(item -> registration.addIngredientInfo(item.get(),
                Component.translatable("photonfluxion.jei.info." + item.getId().getPath())));
        registration.addIngredientInfo(new FluidStack(ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME), NeoForgeTypes.FLUID_STACK,
                Component.translatable("photonfluxion.jei.info.liquid_photon"));
        registration.addRecipes(LightActivationCategory.TYPE, LightActivationCategory.recipes());
        registration.addRecipes(PhotonActivationCategory.TYPE, ActivationRecipes.clientRecipes());
        registration.addRecipes(EntanglementCategory.TYPE, EntanglementCategory.recipes());
    }

    /** The Photon Activator does the light activation as a machine (its info page tells how). */
    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(LightActivationCategory.TYPE, ModItems.PHOTON_ACTIVATOR.get());
        registration.addCraftingStation(PhotonActivationCategory.TYPE, ModItems.PHOTON_ACTIVATOR.get());
        registration.addCraftingStation(EntanglementCategory.TYPE, ModItems.PHOTON_CONDENSER.get());
    }
}

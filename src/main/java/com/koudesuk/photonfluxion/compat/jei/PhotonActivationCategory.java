package com.koudesuk.photonfluxion.compat.jei;

import java.math.BigDecimal;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.recipe.PhotonActivationRecipe;
import com.koudesuk.photonfluxion.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * The Photon Activator's {@code photonfluxion:photon_activation} recipes, as the server sent them
 * ({@code ActivationRecipes#clientRecipes}), so datapack recipes show up too. The cost line uses the server's
 * {@code photonsPerOperation} (server configs reach the client at login), or the bare multiplier if it is unknown.
 */
final class PhotonActivationCategory extends AbstractRecipeCategory<RecipeHolder<PhotonActivationRecipe>> {
    static final IRecipeHolderType<PhotonActivationRecipe> TYPE = IRecipeHolderType.create(Photonfluxion.id("photon_activation"));

    private static final int WIDTH = 120;
    private static final int HEIGHT = 44;
    private static final int TEXT_COLOR = 0xFF404040;

    PhotonActivationCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("photonfluxion.jei.category.photon_activation"),
                gui.createDrawableItemLike(ModItems.PHOTON_ACTIVATOR.get()), WIDTH, HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<PhotonActivationRecipe> recipe, IFocusGroup focuses) {
        builder.addInputSlot(14, 4).setStandardSlotBackground().add(recipe.value().input());
        builder.addOutputSlot(88, 4).setOutputSlotBackground().add(recipe.value().resultTemplate());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<PhotonActivationRecipe> recipe, IFocusGroup focuses) {
        builder.addRecipeArrowWidget().setPosition(48, 4);
        builder.addText(cost(recipe.value()), WIDTH, HEIGHT - 26)
                .setPosition(0, 26)
                .setTextAlignment(HorizontalAlignment.CENTER)
                .setColor(TEXT_COLOR);
    }

    private static Component cost(PhotonActivationRecipe recipe) {
        if (PhotonConfig.SPEC.isLoaded()) {
            return Component.translatable("photonfluxion.jei.photon_activation.cost",
                    recipe.photons(PhotonConfig.ACTIVATOR_PHOTONS_PER_OPERATION.getAsInt()), PhotonConfig.ACTIVATOR_BATCH.getAsInt());
        }
        return Component.translatable("photonfluxion.jei.photon_activation.cost_share",
                BigDecimal.valueOf(recipe.cost()).stripTrailingZeros().toPlainString());
    }
}

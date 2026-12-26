package com.koudesuk.photonfluxion.compat.jei;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.item.EntangledCrystalItem;
import com.koudesuk.photonfluxion.registry.ModItems;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * In-world page like {@link LightActivationCategory}: what has to lie where two condensed beams annihilate, and the pair of
 * crystals it becomes. The behaviour itself lives in {@link EntangledCrystalItem}; this only explains it.
 */
final class EntanglementCategory extends AbstractRecipeCategory<EntanglementCategory.Recipe> {
    static final IRecipeType<Recipe> TYPE = IRecipeType.create(Photonfluxion.id("entanglement"), Recipe.class);

    private static final int WIDTH = 120;
    private static final int HEIGHT = 64;
    private static final int TEXT_COLOR = 0xFF404040;

    record Recipe(ItemStack ingot, ItemStack pearl, ItemStack crystals) {}

    /** Nothing where the server config keeps beams from annihilating: there are no crystals to be had that way. */
    static List<Recipe> recipes() {
        if (PhotonConfig.SPEC.isLoaded() && !PhotonConfig.BEAM_CROSSING_ENABLED.getAsBoolean()) {
            return List.of();
        }
        return List.of(new Recipe(new ItemStack(ModItems.PHOTONIUM_INGOT.get()), new ItemStack(Items.ENDER_PEARL),
                new ItemStack(ModItems.ENTANGLED_PHOTON_CRYSTAL.get(), EntangledCrystalItem.PAIR)));
    }

    EntanglementCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("photonfluxion.jei.category.entanglement"),
                gui.createDrawableItemLike(ModItems.ENTANGLED_PHOTON_CRYSTAL.get()), WIDTH, HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(4, 21).setStandardSlotBackground().add(recipe.ingot());
        builder.addInputSlot(24, 21).setStandardSlotBackground().add(recipe.pearl());
        // where the two beams come from; display only
        builder.addSlot(RecipeIngredientRole.RENDER_ONLY, 56, 1)
                .addItemStacks(List.of(new ItemStack(ModItems.PHOTON_CONDENSER.get(), 2)))
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(
                        Component.translatable("photonfluxion.jei.entanglement.beams").withStyle(ChatFormatting.GRAY)));
        builder.addOutputSlot(94, 21).setOutputSlotBackground().add(recipe.crystals());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addRecipeArrowWidget().setPosition(52, 21);
        builder.addText(Component.translatable("photonfluxion.jei.entanglement.hint"), WIDTH, HEIGHT - 44)
                .setPosition(0, 44)
                .setTextAlignment(HorizontalAlignment.CENTER)
                .setColor(TEXT_COLOR);
    }
}

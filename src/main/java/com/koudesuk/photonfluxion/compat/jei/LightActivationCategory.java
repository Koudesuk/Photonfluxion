package com.koudesuk.photonfluxion.compat.jei;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;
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
 * In-world transformation page, laid out like AE2's "throw it in water" page: the input, the light it needs
 * (cycling examples, display only) above the arrow, the result, and the rule underneath. The behaviour itself
 * lives in {@code InactivePhotoniumIngotItem}; this only explains it.
 */
final class LightActivationCategory extends AbstractRecipeCategory<LightActivationCategory.Recipe> {
    static final IRecipeType<Recipe> TYPE = IRecipeType.create(Photonfluxion.id("light_activation"), Recipe.class);

    private static final int WIDTH = 120;
    private static final int HEIGHT = 64;
    private static final int TEXT_COLOR = 0xFF404040;

    record Recipe(ItemStack input, ItemStack output) {}

    static List<Recipe> recipes() {
        return List.of(new Recipe(new ItemStack(ModItems.INACTIVE_PHOTONIUM_INGOT.get()), new ItemStack(ModItems.PHOTONIUM_INGOT.get())));
    }

    LightActivationCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("photonfluxion.jei.category.light_activation"),
                gui.createDrawableItemLike(ModItems.PHOTONIUM_INGOT.get()), WIDTH, HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(14, 21).setStandardSlotBackground().add(recipe.input());
        // examples of bright enough light; display only, so looking up glowstone does not list this page
        builder.addSlot(RecipeIngredientRole.RENDER_ONLY, 52, 1)
                .addItemStacks(List.of(new ItemStack(Items.GLOWSTONE), new ItemStack(Items.SEA_LANTERN),
                        new ItemStack(Items.SHROOMLIGHT), new ItemStack(ModItems.PHOTONIUM_BLOCK.get())))
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(
                        Component.translatable("photonfluxion.jei.light_activation.light").withStyle(ChatFormatting.GRAY)));
        builder.addOutputSlot(88, 21).setOutputSlotBackground().add(recipe.output());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addRecipeArrowWidget().setPosition(48, 21);
        builder.addText(Component.translatable("photonfluxion.jei.light_activation.hint"), WIDTH, HEIGHT - 44)
                .setPosition(0, 44)
                .setTextAlignment(HorizontalAlignment.CENTER)
                .setColor(TEXT_COLOR);
    }
}

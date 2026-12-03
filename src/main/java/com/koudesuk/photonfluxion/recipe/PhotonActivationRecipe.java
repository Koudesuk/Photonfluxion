package com.koudesuk.photonfluxion.recipe;

import com.koudesuk.photonfluxion.registry.ModRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;

/**
 * What the Photon Activator turns into what ({@code photonfluxion:photon_activation}): one plain item of
 * {@code ingredient} becomes {@code result}. An operation (a batch of up to {@code ingotsPerOperation} items) needs
 * {@code cost} times the server's {@code photonsPerOperation}, so server admins keep one knob for every recipe and a
 * changed config never gets silently ignored. The default recipe (Inactive Photonium Ingot, cost 1) is exactly the
 * machine's behaviour before recipes were data-driven.
 * <pre>{@code
 * {"type": "photonfluxion:photon_activation", "ingredient": "#c:glass_blocks/cheap",
 *  "result": {"id": "photonfluxion:optical_glass"}, "cost": 0.25}
 * }</pre>
 */
public class PhotonActivationRecipe extends SingleItemRecipe {
    public static final double MIN_COST = 1.0E-4;
    public static final double MAX_COST = 1.0E4;

    public static final MapCodec<PhotonActivationRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                    Recipe.CommonInfo.MAP_CODEC.forGetter((PhotonActivationRecipe r) -> r.commonInfo),
                    Ingredient.CODEC.fieldOf("ingredient").forGetter((PhotonActivationRecipe r) -> r.input()),
                    ItemStackTemplate.CODEC.fieldOf("result").forGetter(PhotonActivationRecipe::resultTemplate),
                    Codec.doubleRange(MIN_COST, MAX_COST).optionalFieldOf("cost", 1.0).forGetter(PhotonActivationRecipe::cost))
            .apply(i, PhotonActivationRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PhotonActivationRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, (PhotonActivationRecipe r) -> r.commonInfo,
            Ingredient.CONTENTS_STREAM_CODEC, (PhotonActivationRecipe r) -> r.input(),
            ItemStackTemplate.STREAM_CODEC, PhotonActivationRecipe::resultTemplate,
            ByteBufCodecs.DOUBLE, PhotonActivationRecipe::cost,
            PhotonActivationRecipe::new);

    private final double cost;

    public PhotonActivationRecipe(Recipe.CommonInfo commonInfo, Ingredient ingredient, ItemStackTemplate result, double cost) {
        super(commonInfo, ingredient, result);
        this.cost = cost;
    }

    public ItemStackTemplate resultTemplate() {
        return result();
    }

    /** Multiplier of the configured photons per operation. */
    public double cost() {
        return cost;
    }

    /** Photons one operation of this recipe needs, given the configured photons per operation (at least 1). */
    public long photons(int photonsPerOperation) {
        return Math.max(1L, Math.round(photonsPerOperation * cost));
    }

    @Override
    public RecipeType<PhotonActivationRecipe> getType() {
        return ModRecipes.PHOTON_ACTIVATION.get();
    }

    @Override
    public RecipeSerializer<PhotonActivationRecipe> getSerializer() {
        return ModRecipes.PHOTON_ACTIVATION_SERIALIZER.get();
    }

    @Override
    public String group() {
        return "";
    }

    /** A machine recipe: not part of the player's recipe book (JEI shows it instead). */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }
}

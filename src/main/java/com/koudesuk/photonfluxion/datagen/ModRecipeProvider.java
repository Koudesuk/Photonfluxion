package com.koudesuk.photonfluxion.datagen;

import java.util.concurrent.CompletableFuture;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.recipe.PhotonActivationRecipe;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.Tags;

/** Vanilla-material recipes (design spec §9.3); balancing seeds, not final costs. */
public class ModRecipeProvider extends RecipeProvider {
    protected ModRecipeProvider(HolderLookup.Provider registries, RecipeOutput output) {
        super(registries, output);
    }

    /**
     * Every ingredient with a convention ({@code c:}) tag uses it, so other mods' iron, copper, gems, dusts, any
     * glass colour and other mods' Photonium all work. Ingredients without a convention tag (daylight detector,
     * smooth stone slab, spyglass, compass, book) stay exact items. Unlock criteria are unchanged.
     */
    @Override
    protected void buildRecipes() {
        // Photonium: iron + glowstone dust, activated in bright light as a dropped item (InactivePhotoniumIngotItem)
        shapeless(RecipeCategory.MISC, ModItems.INACTIVE_PHOTONIUM_INGOT.get())
                .requires(Tags.Items.INGOTS_IRON)
                .requires(Tags.Items.DUSTS_GLOWSTONE)
                .unlockedBy(getHasName(Items.GLOWSTONE_DUST), has(Items.GLOWSTONE_DUST))
                .save(output);
        // overworld alternative, for players who have not reached the Nether yet
        shapeless(RecipeCategory.MISC, ModItems.INACTIVE_PHOTONIUM_INGOT.get())
                .requires(Tags.Items.INGOTS_IRON)
                .requires(Tags.Items.GEMS_AMETHYST)
                .unlockedBy(getHasName(Items.AMETHYST_SHARD), has(Items.AMETHYST_SHARD))
                .save(output, Photonfluxion.id("inactive_photonium_ingot_from_amethyst").toString());
        // 9 ingots <-> 1 block: vanilla's nineBlockStorageRecipes with the c: tags, same ids and unlock criteria.
        // The packing id photonfluxion:photonium_block is the builder's default, and save(output, id) refuses a
        // redundant id, so it takes the plain save
        shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.PHOTONIUM_BLOCK.get())
                .define('#', ModTags.PHOTONIUM_INGOTS)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .unlockedBy(getHasName(ModItems.PHOTONIUM_INGOT.get()), has(ModItems.PHOTONIUM_INGOT.get()))
                .save(output);
        shapeless(RecipeCategory.MISC, ModItems.PHOTONIUM_INGOT.get(), 9)
                .requires(ModTags.PHOTONIUM_STORAGE_BLOCK_ITEMS)
                .unlockedBy(getHasName(ModItems.PHOTONIUM_BLOCK.get()), has(ModItems.PHOTONIUM_BLOCK.get()))
                .save(output, Photonfluxion.id("photonium_ingot_from_block").toString());

        // machines: Photonium Ingots (P) and Blocks (B) in place of iron
        shaped(RecipeCategory.REDSTONE, ModItems.PHOTON_COLLECTOR.get())
                .pattern("GDG")
                .pattern("QRQ")
                .pattern("PCP")
                .define('G', Tags.Items.GLASS_PANES)
                .define('D', Items.DAYLIGHT_DETECTOR)
                .define('Q', Tags.Items.GEMS_QUARTZ)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy(getHasName(ModItems.PHOTONIUM_INGOT.get()), has(ModItems.PHOTONIUM_INGOT.get()))
                .save(output);

        shaped(RecipeCategory.REDSTONE, ModItems.MIRROR.get())
                .pattern("PGP")
                .pattern("PAP")
                .pattern(" S ")
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('S', Items.SMOOTH_STONE_SLAB)
                .unlockedBy(getHasName(ModItems.PHOTONIUM_INGOT.get()), has(ModItems.PHOTONIUM_INGOT.get()))
                .save(output);

        shaped(RecipeCategory.REDSTONE, ModItems.PHOTON_CONDENSER.get())
                .pattern("PGP")
                .pattern("ADA")
                .pattern("PRP")
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('D', Tags.Items.GEMS_DIAMOND)
                .define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE)
                .unlockedBy(getHasName(ModItems.PHOTON_COLLECTOR.get()), has(ModItems.PHOTON_COLLECTOR.get()))
                .save(output);

        shaped(RecipeCategory.REDSTONE, ModItems.COLLISION_CHAMBER.get())
                .pattern("GEG")
                .pattern("DCD")
                .pattern("BRB")
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('E', Tags.Items.ENDER_PEARLS)
                .define('D', Tags.Items.GEMS_DIAMOND)
                .define('C', ModItems.PHOTON_CONDENSER.get())
                .define('B', ModTags.PHOTONIUM_STORAGE_BLOCK_ITEMS)
                .define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE)
                .unlockedBy(getHasName(ModItems.PHOTON_CONDENSER.get()), has(ModItems.PHOTON_CONDENSER.get()))
                .save(output);

        // the four lamps, the window, a furnace to work the ingots in, redstone for the controls
        shaped(RecipeCategory.REDSTONE, ModItems.PHOTON_ACTIVATOR.get())
                .pattern("PLP")
                .pattern("GFG")
                .pattern("PRP")
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('L', Items.REDSTONE_LAMP)
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('F', Items.BLAST_FURNACE)
                .define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE)
                .unlockedBy(getHasName(ModItems.PHOTONIUM_INGOT.get()), has(ModItems.PHOTONIUM_INGOT.get()))
                .save(output);

        // the screen, a Photon Detector to see the beams, a comparator to measure them, redstone for the keys,
        // Photonium Ingots on top and Photonium Blocks for the heavy base
        shaped(RecipeCategory.REDSTONE, ModItems.PHOTON_ANALYZER.get())
                .pattern("PGP")
                .pattern("RDR")
                .pattern("BCB")
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('B', ModTags.PHOTONIUM_STORAGE_BLOCK_ITEMS)
                .define('G', Tags.Items.GLASS_PANES)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .define('D', ModItems.PHOTON_DETECTOR.get())
                .define('C', Items.COMPARATOR)
                .unlockedBy(getHasName(ModItems.PHOTON_DETECTOR.get()), has(ModItems.PHOTON_DETECTOR.get()))
                .save(output);

        // a Condenser to take in beams, a glass tank with a bucket on top, a Redstone Block for all the FE it needs
        shaped(RecipeCategory.REDSTONE, ModItems.PHOTON_LIQUEFIER.get())
                .pattern("PUP")
                .pattern("GCG")
                .pattern("PRP")
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('U', Tags.Items.BUCKETS_EMPTY)
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('C', ModItems.PHOTON_CONDENSER.get())
                .define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE)
                .unlockedBy(getHasName(ModItems.PHOTON_CONDENSER.get()), has(ModItems.PHOTON_CONDENSER.get()))
                .save(output);

        // built like the Collector, whose beam it sends, but fed from a bucket
        shaped(RecipeCategory.REDSTONE, ModItems.PHOTON_RELEASER.get())
                .pattern(" G ")
                .pattern("QUQ")
                .pattern("PRP")
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('G', Tags.Items.GLASS_PANES)
                .define('Q', Tags.Items.GEMS_QUARTZ)
                .define('U', Tags.Items.BUCKETS_EMPTY)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy(getHasName(ModItems.PHOTON_LIQUEFIER.get()), has(ModItems.PHOTON_LIQUEFIER.get()))
                .save(output);

        // an iron iris; Optical Glass because it takes nothing from the beam
        shaped(RecipeCategory.REDSTONE, ModItems.OPTICAL_SHUTTER.get())
                .pattern(" I ")
                .pattern("IOI")
                .pattern(" R ")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('O', ModItems.OPTICAL_GLASS.get())
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy(getHasName(ModItems.OPTICAL_GLASS.get()), has(ModItems.OPTICAL_GLASS.get()))
                .save(output);

        shaped(RecipeCategory.REDSTONE, ModItems.HARD_LIGHT_PROJECTOR.get())
                .pattern(" O ")
                .pattern("GDG")
                .pattern("BRB")
                .define('B', ModTags.PHOTONIUM_STORAGE_BLOCK_ITEMS)
                .define('O', ModItems.OPTICAL_GLASS.get())
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('D', Tags.Items.GEMS_DIAMOND)
                .define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE)
                .unlockedBy(getHasName(ModItems.PHOTON_LIQUEFIER.get()), has(ModItems.PHOTON_LIQUEFIER.get()))
                .save(output);

        // it takes two of them to go anywhere, so each costs less than a Collision Chamber
        shaped(RecipeCategory.TRANSPORTATION, ModItems.PHOTON_RIDER.get())
                .pattern("OEO")
                .pattern("EDE")
                .pattern("BRB")
                .define('O', ModItems.OPTICAL_GLASS.get())
                .define('E', Tags.Items.ENDER_PEARLS)
                .define('D', Tags.Items.GEMS_DIAMOND)
                .define('B', ModTags.PHOTONIUM_STORAGE_BLOCK_ITEMS)
                .define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE)
                .unlockedBy(getHasName(ModItems.PHOTON_CONDENSER.get()), has(ModItems.PHOTON_CONDENSER.get()))
                .save(output);

        // a screen, a compass to say where to, an Ender Pearl like the platform's
        shaped(RecipeCategory.TRANSPORTATION, ModItems.RIDER_CONTROLLER.get())
                .pattern("PGP")
                .pattern("RNR")
                .pattern("PEP")
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('G', Tags.Items.GLASS_PANES)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .define('N', Items.COMPASS)
                .define('E', Tags.Items.ENDER_PEARLS)
                .unlockedBy(getHasName(ModItems.PHOTON_RIDER.get()), has(ModItems.PHOTON_RIDER.get()))
                .save(output);

        // a Mirror with a holder for the crystal; the crystals themselves only form where two beams annihilate
        shaped(RecipeCategory.REDSTONE, ModItems.ENTANGLED_MIRROR.get())
                .pattern("AEA")
                .pattern("OMO")
                .pattern("PDP")
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('E', Tags.Items.ENDER_PEARLS)
                .define('O', ModItems.OPTICAL_GLASS.get())
                .define('M', ModItems.MIRROR.get())
                .define('P', ModTags.PHOTONIUM_INGOTS)
                .define('D', Tags.Items.GEMS_DIAMOND)
                .unlockedBy(getHasName(ModItems.MIRROR.get()), has(ModItems.MIRROR.get()))
                .save(output);

        // tools: the cheaper Inactive Photonium Ingot (X)
        shaped(RecipeCategory.TOOLS, ModItems.PHOTON_DETECTOR.get())
                .pattern("A")
                .pattern("S")
                .pattern("X")
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('S', Items.SPYGLASS)
                .define('X', ModItems.INACTIVE_PHOTONIUM_INGOT.get())
                .unlockedBy(getHasName(Items.SPYGLASS), has(Items.SPYGLASS))
                .save(output);

        shaped(RecipeCategory.TOOLS, ModItems.WRENCH.get())
                .pattern("X X")
                .pattern(" C ")
                .pattern(" X ")
                .define('X', ModItems.INACTIVE_PHOTONIUM_INGOT.get())
                .define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy(getHasName(ModItems.INACTIVE_PHOTONIUM_INGOT.get()), has(ModItems.INACTIVE_PHOTONIUM_INGOT.get()))
                .save(output);

        // unlocked by the first activated ingot, the point where the machines become craftable
        shapeless(RecipeCategory.MISC, ModItems.GUIDE_BOOK.get())
                .requires(Items.BOOK)
                .requires(ModTags.PHOTONIUM_INGOTS)
                .unlockedBy(getHasName(ModItems.PHOTONIUM_INGOT.get()), has(ModItems.PHOTONIUM_INGOT.get()))
                .save(output);

        // Photon Activator (photonfluxion:photon_activation). cost = share of the configured photonsPerOperation:
        // the ingot recipe at 1 is exactly the machine's behaviour before recipes were data-driven
        activation("photonium_ingot", Ingredient.of(ModItems.INACTIVE_PHOTONIUM_INGOT.get()), ModItems.PHOTONIUM_INGOT.get(), 1.0);
        // any plain or stained glass (c:glass_blocks/cheap: no tinted glass); only in the Activator, never in the world
        activation("optical_glass", tag(Tags.Items.GLASS_BLOCKS_CHEAP), ModItems.OPTICAL_GLASS.get(), 0.25);
    }

    private void activation(String name, Ingredient input, Item result, double cost) {
        output.accept(ResourceKey.create(Registries.RECIPE, Photonfluxion.id("photon_activation/" + name)),
                new PhotonActivationRecipe(new Recipe.CommonInfo(false), input, new ItemStackTemplate(result), cost), null);
    }

    public static final class Runner extends RecipeProvider.Runner {
        public Runner(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, RecipeOutput output) {
            return new ModRecipeProvider(registries, output);
        }

        @Override
        public String getName() {
            return "Photonfluxion recipes";
        }
    }
}

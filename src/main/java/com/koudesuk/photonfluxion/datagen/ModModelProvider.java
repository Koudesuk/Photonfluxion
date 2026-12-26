package com.koudesuk.photonfluxion.datagen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModFluids;
import com.koudesuk.photonfluxion.registry.ModItems;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.renderer.item.RangeSelectItemModel;
import net.minecraft.client.renderer.item.properties.numeric.CustomModelDataProperty;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplate;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import net.neoforged.neoforge.client.model.item.DynamicFluidContainerModel;

/**
 * Blockstates, item definitions and the derived models. The geometry itself is the hand-imported Blockbench
 * models under models/block; everything generated here only references or specialises them:
 * <ul>
 * <li>{@code *_idle}: child model swapping texture #1 (animated operation strip) for its static counterpart,
 * used while the machine is not ACTIVE and by the machine items;</li>
 * <li>{@code block/entangled_mirror/*}: child models of the Mirror's parts with textures of their own;</li>
 * <li>{@code item/collision_chamber}, {@code item/photon_rider}: the idle model, three blocks wide, at one third of the
 * default block display scale;</li>
 * <li>{@code block/collision_chamber_part}, {@code block/photon_rider_part}: particle-only models for the invisible filler
 * cells;</li>
 * <li>{@code block/liquid_photon}: particle-only too, the fluid itself is drawn from its fluid model;</li>
 * <li>{@code block/hard_light}, {@code block/optical_shutter_particles}: the same, drawn by their block entity renderers.</li>
 * </ul>
 */
public class ModModelProvider extends ModelProvider {
    private static final TextureSlot BODY = TextureSlot.create("0");
    private static final TextureSlot OPERATION = TextureSlot.create("1");
    /** Steps of the ingot's activation on the Photon Activator's turntable (textures/item/photonium_activation). */
    private static final int ACTIVATION_STAGES = 16;

    public ModModelProvider(PackOutput output) {
        super(output, Photonfluxion.MODID);
    }

    @Override
    protected void registerModels(BlockModelGenerators blocks, ItemModelGenerators items) {
        // machine items show the idle (static) look: only a placed machine that is working animates
        Identifier collector = block("photon_collector");
        Identifier collectorIdle = idle(blocks, collector, "photon_collector");
        animated(blocks, ModBlocks.PHOTON_COLLECTOR.get(), collector, collectorIdle, BlockModelGenerators.ROTATION_HORIZONTAL_FACING);
        blocks.registerSimpleItemModel(ModBlocks.PHOTON_COLLECTOR.get(), collectorIdle);

        // condenser body lives in the chunk mesh; the nozzle is drawn by its block entity renderer.
        // FACING (where the nozzle points, six ways) uses vanilla's facing rotations, mirrored by Mount.FRONT
        Identifier condenser = block("photon_condenser/body");
        Identifier condenserIdle = idle(blocks, condenser, "photon_condenser");
        Identifier nozzlePitchIdle = idle(blocks, block("photon_condenser/nozzle_pitch"), "photon_condenser");
        animated(blocks, ModBlocks.PHOTON_CONDENSER.get(), condenser, condenserIdle, BlockModelGenerators.ROTATION_FACING);
        blocks.itemModelOutput.accept(ModItems.PHOTON_CONDENSER.get(), ItemModelUtils.composite(
                ItemModelUtils.plainModel(condenserIdle),
                ItemModelUtils.plainModel(block("photon_condenser/nozzle_yaw")),
                ItemModelUtils.plainModel(nozzlePitchIdle)));

        // mirror base is static; yaw and pitch parts are drawn by its block entity renderer.
        // FACING (the face the base sits on) uses vanilla's column rotations, mirrored by machine.Mount
        mirror(blocks, ModBlocks.MIRROR.get(), "mirror");
        // the entangled mirror is the same model in other colours
        for (String part : List.of("base", "yaw", "pitch")) {
            recoloured(blocks, "mirror", "entangled_mirror", part, part.equals("pitch"));
        }
        mirror(blocks, ModBlocks.ENTANGLED_MIRROR.get(), "entangled_mirror");

        Identifier chamber = block("collision_chamber");
        Identifier chamberIdle = idle(blocks, chamber, "collision_chamber");
        animated(blocks, ModBlocks.COLLISION_CHAMBER.get(), chamber, chamberIdle, null);
        Identifier chamberItem = wideItemTemplate(chamberIdle).create(Photonfluxion.id("item/collision_chamber"), new TextureMapping(), items.modelOutput);
        items.itemModelOutput.accept(ModItems.COLLISION_CHAMBER.get(), ItemModelUtils.plainModel(chamberItem));

        // activator cabinet in the chunk mesh, turned by the horizontal facing like the collector; the turntable
        // (and the ingot on it) is drawn by its block entity renderer
        Identifier activator = block("photon_activator");
        Identifier activatorIdle = idle(blocks, activator, "photon_activator");
        animated(blocks, ModBlocks.PHOTON_ACTIVATOR.get(), activator, activatorIdle, BlockModelGenerators.ROTATION_HORIZONTAL_FACING);
        blocks.itemModelOutput.accept(ModItems.PHOTON_ACTIVATOR.get(), ItemModelUtils.composite(
                ItemModelUtils.plainModel(activatorIdle),
                ItemModelUtils.plainModel(block("photon_activator/turntable"))));

        // analyzer terminal: the screen (its north side) turned by the horizontal facing; it animates while linked
        Identifier analyzer = block("photon_analyzer");
        Identifier analyzerIdle = idle(blocks, analyzer, "photon_analyzer");
        animated(blocks, ModBlocks.PHOTON_ANALYZER.get(), analyzer, analyzerIdle, BlockModelGenerators.ROTATION_HORIZONTAL_FACING);
        blocks.registerSimpleItemModel(ModBlocks.PHOTON_ANALYZER.get(), analyzerIdle);

        // liquefier: its front turned by the horizontal facing; releaser: its muzzle turned six ways like the condenser's nozzle
        Identifier liquefier = block("photon_liquefier");
        Identifier liquefierIdle = idle(blocks, liquefier, "photon_liquefier");
        animated(blocks, ModBlocks.PHOTON_LIQUEFIER.get(), liquefier, liquefierIdle, BlockModelGenerators.ROTATION_HORIZONTAL_FACING);
        blocks.registerSimpleItemModel(ModBlocks.PHOTON_LIQUEFIER.get(), liquefierIdle);
        Identifier releaser = block("photon_releaser");
        Identifier releaserIdle = idle(blocks, releaser, "photon_releaser");
        animated(blocks, ModBlocks.PHOTON_RELEASER.get(), releaser, releaserIdle, BlockModelGenerators.ROTATION_FACING);
        blocks.registerSimpleItemModel(ModBlocks.PHOTON_RELEASER.get(), releaserIdle);

        // shutter: turned any way at all, so its block entity renderer draws it, open or closed (idle)
        blocks.registerSimpleItemModel(ModBlocks.OPTICAL_SHUTTER.get(), idle(blocks, block("optical_shutter"), "optical_shutter"));
        particleOnly(blocks, ModBlocks.OPTICAL_SHUTTER.get(), "optical_shutter_particles", texture("optical_shutter/optical_shutter"));

        // projector: its lens, where the beam leaves, turned by the horizontal facing
        Identifier projector = block("hard_light_projector");
        Identifier projectorIdle = idle(blocks, projector, "hard_light_projector");
        animated(blocks, ModBlocks.HARD_LIGHT_PROJECTOR.get(), projector, projectorIdle, BlockModelGenerators.ROTATION_HORIZONTAL_FACING);
        blocks.registerSimpleItemModel(ModBlocks.HARD_LIGHT_PROJECTOR.get(), projectorIdle);

        // rider platform: the middle cell draws all nine
        Identifier rider = block("photon_rider");
        Identifier riderIdle = idle(blocks, rider, "photon_rider");
        animated(blocks, ModBlocks.PHOTON_RIDER.get(), rider, riderIdle, null);
        Identifier riderItem = wideItemTemplate(riderIdle).create(Photonfluxion.id("item/photon_rider"), new TextureMapping(), items.modelOutput);
        items.itemModelOutput.accept(ModItems.PHOTON_RIDER.get(), ItemModelUtils.plainModel(riderItem));

        // its controller: a terminal like the analyzer
        Identifier riderController = block("photon_rider_controller");
        Identifier riderControllerIdle = idle(blocks, riderController, "photon_rider_controller");
        animated(blocks, ModBlocks.RIDER_CONTROLLER.get(), riderController, riderControllerIdle, BlockModelGenerators.ROTATION_HORIZONTAL_FACING);
        blocks.registerSimpleItemModel(ModBlocks.RIDER_CONTROLLER.get(), riderControllerIdle);

        particleOnly(blocks, ModBlocks.COLLISION_CHAMBER_PART.get(), "collision_chamber_part", texture("collision_chamber/collision_chamber"));
        particleOnly(blocks, ModBlocks.PHOTON_RIDER_PART.get(), "photon_rider_part", texture("photon_rider/photon_rider"));
        particleOnly(blocks, ModBlocks.HARD_LIGHT.get(), "hard_light", texture("hard_light/hard_light"));
        particleOnly(blocks, ModBlocks.LIQUID_PHOTON.get(), "liquid_photon", texture("liquid_photon/liquid_photon_still"));
        // vanilla's bucket with the fluid's own texture behind NeoForge's mask
        items.itemModelOutput.accept(ModItems.LIQUID_PHOTON_BUCKET.get(), new DynamicFluidContainerModel.Unbaked(
                new DynamicFluidContainerModel.Textures(Optional.empty(),
                        Optional.of(new Material(Identifier.withDefaultNamespace("item/bucket"))),
                        Optional.of(new Material(Identifier.fromNamespaceAndPath("neoforge", "item/mask/bucket_fluid"))),
                        Optional.empty()),
                ModFluids.LIQUID_PHOTON.get(), false, true, true));

        items.generateFlatItem(ModItems.ENTANGLED_PHOTON_CRYSTAL.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(ModItems.PHOTON_DETECTOR.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(ModItems.WRENCH.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        items.generateFlatItem(ModItems.GUIDE_BOOK.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(ModItems.PHOTONIUM_INGOT.get(), ModelTemplates.FLAT_ITEM);
        activationStages(items);

        // plain cube with the animated texture; POWERED (redstone pulse) does not change the look
        Identifier photonium = ModelTemplates.CUBE_ALL.create(ModBlocks.PHOTONIUM_BLOCK.get(),
                new TextureMapping().put(TextureSlot.ALL, texture("photonium_block/photonium_block")), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ModBlocks.PHOTONIUM_BLOCK.get(), BlockModelGenerators.plainVariant(photonium)));
        blocks.registerSimpleItemModel(ModBlocks.PHOTONIUM_BLOCK.get(), photonium);

        // plain cube; its texture is semi-transparent, so 26.1 puts it in the translucent layer by itself
        Identifier opticalGlass = ModelTemplates.CUBE_ALL.create(ModBlocks.OPTICAL_GLASS.get(),
                new TextureMapping().put(TextureSlot.ALL, texture("optical_glass/optical_glass")), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ModBlocks.OPTICAL_GLASS.get(), BlockModelGenerators.plainVariant(opticalGlass)));
        blocks.registerSimpleItemModel(ModBlocks.OPTICAL_GLASS.get(), opticalGlass);
    }

    /**
     * The Inactive Photonium Ingot's item definition: its usual flat model, unless custom model data float 0 says
     * how far it is activated. Only the Photon Activator's renderer sets that, for the ingot on its turntable: 15
     * blended stages, then the Photonium Ingot's own model at 1. Ordinary ingots carry no custom model data, so
     * they look exactly as before.
     */
    private static void activationStages(ItemModelGenerators items) {
        Item inactive = ModItems.INACTIVE_PHOTONIUM_INGOT.get();
        List<RangeSelectItemModel.Entry> stages = new ArrayList<>();
        for (int i = 1; i < ACTIVATION_STAGES; i++) {
            Identifier stage = Photonfluxion.id("item/photonium_activation/stage_%02d".formatted(i));
            ModelTemplates.FLAT_ITEM.create(stage, TextureMapping.layer0(new Material(stage)), items.modelOutput);
            stages.add(ItemModelUtils.override(ItemModelUtils.plainModel(stage), (float) i / ACTIVATION_STAGES));
        }
        stages.add(ItemModelUtils.override(
                ItemModelUtils.plainModel(ModelLocationUtils.getModelLocation(ModItems.PHOTONIUM_INGOT.get())), 1.0F));
        items.itemModelOutput.accept(inactive, ItemModelUtils.rangeSelect(new CustomModelDataProperty(0),
                ItemModelUtils.plainModel(items.createFlatItemModel(inactive, ModelTemplates.FLAT_ITEM)), stages));
    }

    /** The parts {@code base}, {@code yaw} and {@code pitch} of a mirror: only the base is in the chunk mesh, the item shows all. */
    private static void mirror(BlockModelGenerators blocks, Block block, String machine) {
        Identifier base = block(machine + "/base");
        Identifier pitch = block(machine + "/pitch");
        idle(blocks, pitch, machine);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(base))
                .with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.composite(
                ItemModelUtils.plainModel(base),
                ItemModelUtils.plainModel(block(machine + "/yaw")),
                ItemModelUtils.plainModel(pitch)));
    }

    /** One part of {@code machine} with the geometry of the same part of {@code like} and textures of its own. */
    private static void recoloured(BlockModelGenerators blocks, String like, String machine, String part, boolean operates) {
        Material body = texture(machine + "/" + machine);
        ExtendedModelTemplateBuilder template = ExtendedModelTemplateBuilder.builder().parent(block(like + "/" + part))
                .requiredTextureSlot(TextureSlot.PARTICLE).requiredTextureSlot(BODY);
        TextureMapping textures = new TextureMapping().put(TextureSlot.PARTICLE, body).put(BODY, body);
        if (operates) {
            template.requiredTextureSlot(OPERATION);
            textures.put(OPERATION, texture(machine + "/" + machine + "_operation"));
        }
        template.build().create(block(machine + "/" + part), textures, blocks.modelOutput);
    }

    /** ACTIVE picks the animated or idle model; {@code rotations} (null = none) turns it by the facing. */
    private static void animated(BlockModelGenerators blocks, Block block, Identifier active, Identifier idle,
            @Nullable PropertyDispatch<VariantMutator> rotations) {
        var dispatch = MultiVariantGenerator.dispatch(block).with(BlockModelGenerators.createBooleanModelDispatch(
                MachineBlock.ACTIVE, BlockModelGenerators.plainVariant(active), BlockModelGenerators.plainVariant(idle)));
        blocks.blockStateOutput.accept(rotations == null ? dispatch : dispatch.with(rotations));
    }

    /** A block that draws nothing itself: its model only names the texture of its break particles. */
    private static void particleOnly(BlockModelGenerators blocks, Block block, String name, Material particle) {
        Identifier model = ExtendedModelTemplateBuilder.builder().requiredTextureSlot(TextureSlot.PARTICLE).build()
                .create(block(name), new TextureMapping().put(TextureSlot.PARTICLE, particle), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(model)));
    }

    /** {@code <model>_idle}: same geometry, operation texture replaced by its static counterpart. */
    private static Identifier idle(BlockModelGenerators blocks, Identifier model, String machine) {
        ExtendedModelTemplate template = ExtendedModelTemplateBuilder.builder().parent(model).requiredTextureSlot(OPERATION).build();
        return template.create(model.withSuffix("_idle"),
                new TextureMapping().put(OPERATION, texture(machine + "/" + machine + "_operation_idle")), blocks.modelOutput);
    }

    /** Default block display transforms scaled by 1/3, for the models that are three blocks wide (chamber and rider platform). */
    private static ExtendedModelTemplate wideItemTemplate(Identifier parent) {
        float third = 1.0F / 3.0F;
        return ExtendedModelTemplateBuilder.builder()
                .parent(parent)
                .transform(ItemDisplayContext.GUI, t -> t.rotation(30, 225, 0).scale(0.625F * third))
                .transform(ItemDisplayContext.GROUND, t -> t.translation(0, 3, 0).scale(0.25F * third))
                .transform(ItemDisplayContext.FIXED, t -> t.scale(0.5F * third))
                .transform(ItemDisplayContext.ON_SHELF, t -> t.rotation(0, 180, 0).scale(third))
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2.5F, 0).scale(0.375F * third))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 45, 0).scale(0.4F * third))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 225, 0).scale(0.4F * third))
                .build();
    }

    private static Identifier block(String path) {
        return Photonfluxion.id("block/" + path);
    }

    private static Material texture(String path) {
        return new Material(Photonfluxion.id("block/" + path));
    }
}

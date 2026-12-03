package com.koudesuk.photonfluxion.datagen;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.registry.ModBlocks;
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

/**
 * Blockstates, item definitions and the derived models. The geometry itself is the hand-imported Blockbench
 * models under models/block; everything generated here only references or specialises them:
 * <ul>
 * <li>{@code *_idle}: child model swapping texture #1 (animated operation strip) for its static first frame,
 * used while the machine is not ACTIVE and by the machine items;</li>
 * <li>{@code item/collision_chamber}: the idle 3x3x3 model at one third of the default block display scale;</li>
 * <li>{@code block/collision_chamber_part}: particle-only model for the invisible filler cells.</li>
 * </ul>
 */
public class ModModelProvider extends ModelProvider {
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
        Identifier mirrorBase = block("mirror/base");
        Identifier mirrorPitch = block("mirror/pitch");
        idle(blocks, mirrorPitch, "mirror");
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(ModBlocks.MIRROR.get(), BlockModelGenerators.plainVariant(mirrorBase))
                .with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
        blocks.itemModelOutput.accept(ModItems.MIRROR.get(), ItemModelUtils.composite(
                ItemModelUtils.plainModel(mirrorBase),
                ItemModelUtils.plainModel(block("mirror/yaw")),
                ItemModelUtils.plainModel(mirrorPitch)));

        Identifier chamber = block("collision_chamber");
        Identifier chamberIdle = idle(blocks, chamber, "collision_chamber");
        animated(blocks, ModBlocks.COLLISION_CHAMBER.get(), chamber, chamberIdle, null);
        Identifier chamberItem = chamberItemTemplate(chamberIdle).create(Photonfluxion.id("item/collision_chamber"), new TextureMapping(), items.modelOutput);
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

        Identifier part = ExtendedModelTemplateBuilder.builder().requiredTextureSlot(TextureSlot.PARTICLE).build()
                .create(block("collision_chamber_part"),
                        new TextureMapping().put(TextureSlot.PARTICLE, texture("collision_chamber/collision_chamber")), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ModBlocks.COLLISION_CHAMBER_PART.get(), BlockModelGenerators.plainVariant(part)));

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

    /** ACTIVE picks the animated or idle model; {@code rotations} (null = none) turns it by the facing. */
    private static void animated(BlockModelGenerators blocks, Block block, Identifier active, Identifier idle,
            @Nullable PropertyDispatch<VariantMutator> rotations) {
        var dispatch = MultiVariantGenerator.dispatch(block).with(BlockModelGenerators.createBooleanModelDispatch(
                MachineBlock.ACTIVE, BlockModelGenerators.plainVariant(active), BlockModelGenerators.plainVariant(idle)));
        blocks.blockStateOutput.accept(rotations == null ? dispatch : dispatch.with(rotations));
    }

    /** {@code <model>_idle}: same geometry, operation texture replaced by its static first frame. */
    private static Identifier idle(BlockModelGenerators blocks, Identifier model, String machine) {
        ExtendedModelTemplate template = ExtendedModelTemplateBuilder.builder().parent(model).requiredTextureSlot(OPERATION).build();
        return template.create(model.withSuffix("_idle"),
                new TextureMapping().put(OPERATION, texture(machine + "/" + machine + "_operation_idle")), blocks.modelOutput);
    }

    /** Default block display transforms scaled by 1/3, since the chamber model spans 3x3x3 blocks. */
    private static ExtendedModelTemplate chamberItemTemplate(Identifier parent) {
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

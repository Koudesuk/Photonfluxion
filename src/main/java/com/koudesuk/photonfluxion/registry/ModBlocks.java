package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.block.CollisionChamberBlock;
import com.koudesuk.photonfluxion.block.CollisionChamberPartBlock;
import com.koudesuk.photonfluxion.block.EntangledMirrorBlock;
import com.koudesuk.photonfluxion.block.HardLightBlock;
import com.koudesuk.photonfluxion.block.HardLightProjectorBlock;
import com.koudesuk.photonfluxion.block.LiquidPhotonBlock;
import com.koudesuk.photonfluxion.block.MirrorBlock;
import com.koudesuk.photonfluxion.block.OpticalShutterBlock;
import com.koudesuk.photonfluxion.block.PhotonActivatorBlock;
import com.koudesuk.photonfluxion.block.PhotonAnalyzerBlock;
import com.koudesuk.photonfluxion.block.PhotonCollectorBlock;
import com.koudesuk.photonfluxion.block.PhotonCondenserBlock;
import com.koudesuk.photonfluxion.block.PhotonLiquefierBlock;
import com.koudesuk.photonfluxion.block.PhotonReleaserBlock;
import com.koudesuk.photonfluxion.block.PhotonRiderBlock;
import com.koudesuk.photonfluxion.block.PhotonRiderPartBlock;
import com.koudesuk.photonfluxion.block.PhotoniumBlock;
import com.koudesuk.photonfluxion.block.RiderControllerBlock;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Photonfluxion.MODID);

    public static final DeferredBlock<PhotonCollectorBlock> PHOTON_COLLECTOR =
            BLOCKS.registerBlock("photon_collector", PhotonCollectorBlock::new, ModBlocks::machine);
    /** Its shape follows the model, but it still conducts redstone like the full block it always was. */
    public static final DeferredBlock<PhotonCondenserBlock> PHOTON_CONDENSER =
            BLOCKS.registerBlock("photon_condenser", PhotonCondenserBlock::new, p -> machine(p).isRedstoneConductor((state, level, pos) -> true));
    /** Its shape turns with the yaw in its block entity, so states cannot cache it (like a shulker box). */
    public static final DeferredBlock<MirrorBlock> MIRROR =
            BLOCKS.registerBlock("mirror", MirrorBlock::new, p -> machine(p).forceSolidOn().dynamicShape());
    /** The same shape as a Mirror. */
    public static final DeferredBlock<EntangledMirrorBlock> ENTANGLED_MIRROR =
            BLOCKS.registerBlock("entangled_mirror", EntangledMirrorBlock::new, p -> machine(p).forceSolidOn().dynamicShape());
    public static final DeferredBlock<CollisionChamberBlock> COLLISION_CHAMBER =
            BLOCKS.registerBlock("collision_chamber", CollisionChamberBlock::new, p -> machine(p).pushReaction(PushReaction.BLOCK));
    /**
     * Invisible filler for the 26 non-controller cells of the 3x3x3 chamber. Drops nothing: the controller drops the item.
     * Its collision follows the model, but it still conducts redstone like the solid cell it always was.
     */
    public static final DeferredBlock<CollisionChamberPartBlock> COLLISION_CHAMBER_PART =
            BLOCKS.registerBlock("collision_chamber_part", CollisionChamberPartBlock::new, p -> machine(p).pushReaction(PushReaction.BLOCK).noLootTable()
                    .isRedstoneConductor((state, level, pos) -> true));

    public static final DeferredBlock<PhotonActivatorBlock> PHOTON_ACTIVATOR =
            BLOCKS.registerBlock("photon_activator", PhotonActivatorBlock::new, ModBlocks::machine);
    /** Its shape follows the model, but it still conducts redstone like the full block it always was. */
    public static final DeferredBlock<PhotonAnalyzerBlock> PHOTON_ANALYZER =
            BLOCKS.registerBlock("photon_analyzer", PhotonAnalyzerBlock::new, p -> machine(p).isRedstoneConductor((state, level, pos) -> true));
    /** Its shape follows the model, but it conducts redstone like a full block (as the Condenser does). */
    public static final DeferredBlock<PhotonLiquefierBlock> PHOTON_LIQUEFIER =
            BLOCKS.registerBlock("photon_liquefier", PhotonLiquefierBlock::new, p -> machine(p).isRedstoneConductor((state, level, pos) -> true));
    public static final DeferredBlock<PhotonReleaserBlock> PHOTON_RELEASER =
            BLOCKS.registerBlock("photon_releaser", PhotonReleaserBlock::new, ModBlocks::machine);

    /**
     * A thin frame: a repeater into it opens this one, not the machines behind it as well. Its shape turns with the angles
     * in its block entity, so states cannot cache it (like a Mirror).
     */
    public static final DeferredBlock<OpticalShutterBlock> OPTICAL_SHUTTER =
            BLOCKS.registerBlock("optical_shutter", OpticalShutterBlock::new, p -> machine(p).forceSolidOn().dynamicShape()
                    .isRedstoneConductor((state, level, pos) -> false));

    /** Its shape follows the model, but it conducts redstone like a full block (as the Condenser does). */
    public static final DeferredBlock<HardLightProjectorBlock> HARD_LIGHT_PROJECTOR =
            BLOCKS.registerBlock("hard_light_projector", HardLightProjectorBlock::new, p -> machine(p).isRedstoneConductor((state, level, pos) -> true));
    /** Middle cell of the 3x3x1 platform; the other eight are {@link #PHOTON_RIDER_PART}. */
    public static final DeferredBlock<PhotonRiderBlock> PHOTON_RIDER =
            BLOCKS.registerBlock("photon_rider", PhotonRiderBlock::new, p -> machine(p).pushReaction(PushReaction.BLOCK));
    /** Drops nothing: the middle cell drops the item. */
    public static final DeferredBlock<PhotonRiderPartBlock> PHOTON_RIDER_PART =
            BLOCKS.registerBlock("photon_rider_part", PhotonRiderPartBlock::new, p -> machine(p).pushReaction(PushReaction.BLOCK).noLootTable());
    /** Its shape follows the model, but it conducts redstone like a full block (as the Condenser does). */
    public static final DeferredBlock<RiderControllerBlock> RIDER_CONTROLLER =
            BLOCKS.registerBlock("photon_rider_controller", RiderControllerBlock::new, p -> machine(p).isRedstoneConductor((state, level, pos) -> true));
    /**
     * A block of a hard light road: solid to whoever walks on it and to liquids, but anything built takes its place. It
     * shapes itself by its block entity, so states cannot cache it. No item and no drops: only a projector makes it.
     */
    public static final DeferredBlock<HardLightBlock> HARD_LIGHT =
            BLOCKS.registerBlock("hard_light", HardLightBlock::new, p -> p.replaceable()
                    .forceSolidOn()
                    .dynamicShape()
                    .noOcclusion()
                    .strength(-1.0F, 0.0F)
                    .lightLevel(state -> HardLightBlock.LIGHT)
                    .sound(new DeferredSoundType(1.0F, 1.0F, () -> SoundEvents.GLASS_BREAK, ModSounds.HARD_LIGHT_STEP,
                            () -> SoundEvents.GLASS_PLACE, () -> SoundEvents.GLASS_HIT, ModSounds.HARD_LIGHT_STEP))
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable()
                    .isValidSpawn((state, level, pos, entity) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    /** Like an iron block (stone tool or better), but glowing; it is also a redstone pulse source, so it does not conduct. */
    public static final DeferredBlock<PhotoniumBlock> PHOTONIUM_BLOCK =
            BLOCKS.registerBlock("photonium_block", PhotoniumBlock::new, p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 15)
                    .isRedstoneConductor((state, level, pos) -> false));

    /**
     * Glass beams pass through ({@code photonfluxion:beam_transparent}) while players and mobs cannot: a solid, safe
     * beam path. Otherwise vanilla glass (same properties), except that it drops itself.
     */
    public static final DeferredBlock<TransparentBlock> OPTICAL_GLASS =
            BLOCKS.registerBlock("optical_glass", TransparentBlock::new, p -> p.instrument(NoteBlockInstrument.HAT)
                    .strength(0.3F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, entity) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    /** Vanilla water's properties, but glowing: it dims as it fades. */
    public static final DeferredBlock<LiquidPhotonBlock> LIQUID_PHOTON =
            BLOCKS.registerBlock("liquid_photon", p -> new LiquidPhotonBlock(ModFluids.LIQUID_PHOTON.get(), p), p -> p.mapColor(MapColor.SAND)
                    .replaceable()
                    .noCollision()
                    .strength(100.0F)
                    .lightLevel(LiquidPhotonBlock::light)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable()
                    .liquid()
                    .sound(SoundType.EMPTY));

    private static BlockBehaviour.Properties machine(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(3.5F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion();
    }

    private ModBlocks() {}
}

package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.block.CollisionChamberBlock;
import com.koudesuk.photonfluxion.block.CollisionChamberPartBlock;
import com.koudesuk.photonfluxion.block.MirrorBlock;
import com.koudesuk.photonfluxion.block.PhotonActivatorBlock;
import com.koudesuk.photonfluxion.block.PhotonAnalyzerBlock;
import com.koudesuk.photonfluxion.block.PhotonCollectorBlock;
import com.koudesuk.photonfluxion.block.PhotonCondenserBlock;
import com.koudesuk.photonfluxion.block.PhotoniumBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Photonfluxion.MODID);

    public static final DeferredBlock<PhotonCollectorBlock> PHOTON_COLLECTOR =
            BLOCKS.registerBlock("photon_collector", PhotonCollectorBlock::new, ModBlocks::machine);
    public static final DeferredBlock<PhotonCondenserBlock> PHOTON_CONDENSER =
            BLOCKS.registerBlock("photon_condenser", PhotonCondenserBlock::new, ModBlocks::machine);
    public static final DeferredBlock<MirrorBlock> MIRROR =
            BLOCKS.registerBlock("mirror", MirrorBlock::new, ModBlocks::machine);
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
    public static final DeferredBlock<PhotonAnalyzerBlock> PHOTON_ANALYZER =
            BLOCKS.registerBlock("photon_analyzer", PhotonAnalyzerBlock::new, ModBlocks::machine);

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

    private static BlockBehaviour.Properties machine(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(3.5F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion();
    }

    private ModBlocks() {}
}

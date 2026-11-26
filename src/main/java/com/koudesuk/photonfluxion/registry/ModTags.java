package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Solid blocks that photon beams pass through (empty by default: glass is NOT a laser window). */
    public static final TagKey<Block> BEAM_TRANSPARENT = TagKey.create(Registries.BLOCK, Photonfluxion.id("beam_transparent"));
    /** Light-emitting blocks that collectors ignore (modpack balancing hook). */
    public static final TagKey<Block> LIGHT_SOURCE_BLACKLIST = TagKey.create(Registries.BLOCK, Photonfluxion.id("light_source_blacklist"));

    /** Convention tags ({@code c:}) so other mods and recipes can find Photonium. */
    public static final TagKey<Item> PHOTONIUM_INGOTS = TagKey.create(Registries.ITEM, common("ingots/photonium"));
    public static final TagKey<Item> PHOTONIUM_STORAGE_BLOCK_ITEMS = TagKey.create(Registries.ITEM, common("storage_blocks/photonium"));
    public static final TagKey<Block> PHOTONIUM_STORAGE_BLOCKS = TagKey.create(Registries.BLOCK, common("storage_blocks/photonium"));

    /** Photon beam burns; advancement damage predicates match damage types through tags only. */
    public static final TagKey<DamageType> PHOTON_BEAM_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE, Photonfluxion.id("photon_beam"));

    private static Identifier common(String path) {
        return Identifier.fromNamespaceAndPath("c", path);
    }

    private ModTags() {}
}

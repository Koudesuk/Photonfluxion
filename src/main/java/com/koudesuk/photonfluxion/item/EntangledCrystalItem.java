package com.koudesuk.photonfluxion.item;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.registry.ModDataComponents;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * Entangled Photon Crystal: joins the two Entangled Mirrors that hold the two crystals of one pair. The crystals of a pair
 * share an id ({@link ModDataComponents#ENTANGLED_PAIR}), so they stack with each other and with no others.
 * <p>
 * A pair comes from an Ingot of Photonium and an Ender Pearl lying where two condensed beams annihilate ({@link #entangle}).
 * Crystals that come from anywhere else (creative mode, commands, recipes of a modpack) become a pair in the inventory.
 */
public class EntangledCrystalItem extends Item {
    /** Two crystals make a pair, so that is a stack. */
    public static final int PAIR = 2;
    /** How far from the annihilation (blocks) the ingredients may lie. */
    private static final double REACH = 1.5;

    public EntangledCrystalItem(Properties properties) {
        super(properties);
    }

    public static @Nullable UUID pairOf(ItemStack crystal) {
        return crystal.get(ModDataComponents.ENTANGLED_PAIR);
    }

    /** What tells players one pair from another: short enough to remember and to fit into a menu value. */
    public static int code(UUID pair) {
        return (int) (pair.getMostSignificantBits() >>> 40);
    }

    public static Component label(int code) {
        return Component.literal(String.format("#%06X", code));
    }

    public static Component label(ItemStack crystal) {
        UUID pair = pairOf(crystal);
        return pair == null ? Component.translatable("photonfluxion.gui.value.none") : label(code(pair));
    }

    /**
     * Two condensed beams annihilate at {@code point}: turns one Ingot of Photonium and one Ender Pearl that lie there into
     * a pair of crystals. Does nothing unless both are there.
     */
    public static boolean entangle(ServerLevel level, Vec3 point) {
        ItemEntity ingot = lyingAt(level, point, ModTags.PHOTONIUM_INGOTS);
        ItemEntity pearl = lyingAt(level, point, Tags.Items.ENDER_PEARLS);
        if (ingot == null || pearl == null) {
            return false;
        }
        takeOne(ingot);
        takeOne(pearl);
        ItemStack pair = new ItemStack(ModItems.ENTANGLED_PHOTON_CRYSTAL.get(), PAIR);
        pair.set(ModDataComponents.ENTANGLED_PAIR, UUID.randomUUID());
        ItemEntity crystals = new ItemEntity(level, point.x, point.y, point.z, pair);
        crystals.setDefaultPickUpDelay();
        level.addFreshEntity(crystals);
        level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 24, 0.1, 0.1, 0.1, 0.12);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, point.x, point.y, point.z, 40, 0.2, 0.2, 0.2, 0.1);
        level.playSound(null, point.x, point.y, point.z, ModSounds.CRYSTALS_ENTANGLED.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
        return true;
    }

    private static @Nullable ItemEntity lyingAt(ServerLevel level, Vec3 point, TagKey<Item> what) {
        List<ItemEntity> lying = level.getEntitiesOfClass(ItemEntity.class, new AABB(point, point).inflate(REACH),
                item -> item.isAlive() && item.getItem().is(what));
        return lying.isEmpty() ? null : lying.getFirst();
    }

    private static void takeOne(ItemEntity item) {
        // a new stack, because the entity only tells the clients about another one
        ItemStack left = item.getItem().copyWithCount(item.getItem().getCount() - 1);
        if (left.isEmpty()) {
            item.discard();
        } else {
            item.setItem(left);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (pairOf(stack) == null) {
            stack.set(ModDataComponents.ENTANGLED_PAIR, UUID.randomUUID());
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        String key = "item.photonfluxion.entangled_photon_crystal.tooltip.";
        if (pairOf(stack) != null) {
            builder.accept(Component.translatable(key + "pair", label(stack)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        builder.accept(Component.translatable(key + "put_in").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable(key + "take_out").withStyle(ChatFormatting.GRAY));
    }
}

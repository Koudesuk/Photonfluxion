package com.koudesuk.photonfluxion.item;

import java.util.function.Consumer;

import com.koudesuk.photonfluxion.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.LightLayer;

/**
 * Turns into Photonium Ingots after lying in bright light for {@link #CHARGE_TICKS} ticks in a row, as a dropped
 * item (NeoForge's item entity hook). Bright light means either
 * <ul>
 * <li>block light of 14 or more at the ingot: right next to a level 15 source (glowstone, sea lantern, lava...),
 * since light 15 itself only exists inside the source block; or</li>
 * <li>direct sunlight: full sky light minus vanilla's sky darkening, which is only 15 under an open sky in the
 * daytime without rain.</li>
 * </ul>
 * The whole stack converts at once; leaving the light resets the progress.
 */
public class InactivePhotoniumIngotItem extends Item {
    /** 15 seconds: slower than a Photon Activator, which is worth its FE. */
    public static final int CHARGE_TICKS = 300;
    private static final String CHARGE = "photonfluxion:photonium_charge";

    public InactivePhotoniumIngotItem(Properties properties) {
        super(properties);
    }

    public static boolean isBrightEnough(ServerLevel level, BlockPos pos) {
        return level.getBrightness(LightLayer.BLOCK, pos) >= 14
                || level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken() >= 15;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        CompoundTag data = entity.getPersistentData();
        BlockPos pos = entity.blockPosition();
        if (!isBrightEnough(level, pos)) {
            data.remove(CHARGE);
            return false;
        }
        int charge = data.getIntOr(CHARGE, 0) + 1;
        if (charge < CHARGE_TICKS) {
            data.putInt(CHARGE, charge);
            if (charge % 10 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, entity.getX(), entity.getY() + 0.25, entity.getZ(), 1, 0.1, 0.1, 0.1, 0.01);
            }
            return false;
        }
        data.remove(CHARGE);
        entity.setItem(new ItemStack(ModItems.PHOTONIUM_INGOT.get(), stack.getCount()));
        level.sendParticles(ParticleTypes.END_ROD, entity.getX(), entity.getY() + 0.25, entity.getZ(), 12, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.2F);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.photonfluxion.inactive_photonium_ingot.tooltip").withStyle(ChatFormatting.GRAY));
    }
}

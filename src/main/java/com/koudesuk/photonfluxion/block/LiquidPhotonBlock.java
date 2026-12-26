package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.config.PhotonConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Liquid Photon poured into the world: like water in the Nether it does not stay, but it goes slowly and silently.
 * It sinks one height at a time, dimming and giving off sparks, until it is gone. It never spreads (see
 * {@code ModFluids}), and a bucket cannot take it back: those photons are lost. Whoever touches it glows and sees in
 * the dark for a while.
 */
public class LiquidPhotonBlock extends LiquidBlock {
    /** Heights of a fluid block: LEVEL 0 (full) to 7 (lowest). */
    public static final int HEIGHTS = 8;
    private static final int SPARKS = 6;

    public LiquidPhotonBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    /** 15 when full, down to 1 at the lowest height. */
    public static int light(BlockState state) {
        return Math.max(0, 15 - 2 * state.getValue(LEVEL));
    }

    /** Called again for every height it sinks to, so each one schedules the next. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        level.scheduleTick(pos, this, PhotonConfig.LIQUID_PHOTON_DISSIPATE_TICKS.getAsInt() / HEIGHTS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        double surface = pos.getY() + state.getFluidState().getOwnHeight();
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, surface, pos.getZ() + 0.5, SPARKS, 0.25, 0.05, 0.25, 0.015);
        int sunk = state.getValue(LEVEL) + 1;
        level.setBlockAndUpdate(pos, sunk < HEIGHTS ? state.setValue(LEVEL, sunk) : Blocks.AIR.defaultBlockState());
    }

    /** The liquid as far as it still reaches, not the whole block. */
    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return Shapes.box(0.0, 0.0, 0.0, 1.0, state.getFluidState().getHeight(level, pos), 1.0);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (!level.isClientSide() && entity instanceof LivingEntity living) {
            int ticks = PhotonConfig.LIQUID_PHOTON_EFFECT_SECONDS.getAsInt() * 20;
            living.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks));
            living.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks));
        }
    }

    @Override
    public ItemStack pickupBlock(@Nullable LivingEntity user, LevelAccessor level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }
}

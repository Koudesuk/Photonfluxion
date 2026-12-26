package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.block.LiquidPhotonType;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Liquid Photon: photons in a form tanks, pipes and buckets can hold. In the world it never flows: both fluids do
 * nothing on their own tick, and {@link com.koudesuk.photonfluxion.block.LiquidPhotonBlock} makes it fade away.
 */
public final class ModFluids {
    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Photonfluxion.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Photonfluxion.MODID);

    public static final DeferredHolder<FluidType, LiquidPhotonType> LIQUID_PHOTON_TYPE = TYPES.register("liquid_photon", LiquidPhotonType::new);

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> LIQUID_PHOTON = FLUIDS.register("liquid_photon",
            () -> new BaseFlowingFluid.Source(liquidPhoton()) {
                @Override
                public void tick(ServerLevel level, BlockPos pos, BlockState block, FluidState fluid) {}
            });
    /** The lower heights of fading Liquid Photon; tanks and pipes only ever hold {@link #LIQUID_PHOTON}. */
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_LIQUID_PHOTON = FLUIDS.register("flowing_liquid_photon",
            () -> new BaseFlowingFluid.Flowing(liquidPhoton()) {
                @Override
                public void tick(ServerLevel level, BlockPos pos, BlockState block, FluidState fluid) {}
            });

    private static BaseFlowingFluid.Properties liquidPhoton() {
        return new BaseFlowingFluid.Properties(LIQUID_PHOTON_TYPE, LIQUID_PHOTON, FLOWING_LIQUID_PHOTON)
                .bucket(ModItems.LIQUID_PHOTON_BUCKET)
                .block(ModBlocks.LIQUID_PHOTON);
    }

    private ModFluids() {}
}

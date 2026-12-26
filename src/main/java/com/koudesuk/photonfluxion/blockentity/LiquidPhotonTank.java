package com.koudesuk.photonfluxion.blockentity;

import java.util.function.IntSupplier;

import com.koudesuk.photonfluxion.registry.ModFluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/** Holds plain Liquid Photon and nothing else; its size is read from the config on use. */
final class LiquidPhotonTank extends FluidStacksResourceHandler {
    private final IntSupplier size;
    private final Runnable changed;

    LiquidPhotonTank(IntSupplier size, Runnable changed) {
        super(1, 0);
        this.size = size;
        this.changed = changed;
    }

    /** Plain Liquid Photon, without any data on it. */
    static boolean isLiquidPhoton(FluidResource resource) {
        return resource.getFluid() == ModFluids.LIQUID_PHOTON.get() && resource.isComponentsPatchEmpty();
    }

    int amount() {
        return getAmountAsInt(0);
    }

    int capacity() {
        return size.getAsInt();
    }

    void setAmount(int amount) {
        set(0, FluidResource.of(ModFluids.LIQUID_PHOTON.get()), amount);
    }

    @Override
    protected int getCapacity(int index, FluidResource resource) {
        return capacity();
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return isLiquidPhoton(resource);
    }

    @Override
    protected void onContentsChanged(int index, FluidStack previousContents) {
        changed.run();
    }
}

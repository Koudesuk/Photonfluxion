package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.item.MirrorLink;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Photonfluxion.MODID);

    /** Mirror bound to a Photon Detector (makes it glint). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MirrorLink>> MIRROR_LINK =
            COMPONENTS.registerComponentType("mirror_link",
                    builder -> builder.persistent(MirrorLink.CODEC).networkSynchronized(MirrorLink.STREAM_CODEC));

    /**
     * Collision Chamber a Photon Analyzer analyzes (makes the item glint). The analyzer block keeps it as an implicit
     * component, so it travels between item and block on placement, wrench pick-up and pick-block alike.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> CHAMBER_LINK =
            COMPONENTS.registerComponentType("chamber_link",
                    builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    private ModDataComponents() {}
}

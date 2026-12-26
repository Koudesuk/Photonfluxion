package com.koudesuk.photonfluxion.registry;

import java.util.UUID;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.item.DetectorLink;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Photonfluxion.MODID);

    /** Machine bound to a Photon Detector (makes it glint). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DetectorLink>> DETECTOR_LINK =
            COMPONENTS.registerComponentType("mirror_link",
                    builder -> builder.persistent(DetectorLink.CODEC).networkSynchronized(DetectorLink.STREAM_CODEC));

    /**
     * Collision Chamber a Photon Analyzer analyzes (makes the item glint). The analyzer block keeps it as an implicit
     * component, so it travels between item and block on placement, wrench pick-up and pick-block alike.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> CHAMBER_LINK =
            COMPONENTS.registerComponentType("chamber_link",
                    builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /** Which pair an Entangled Photon Crystal belongs to: the two crystals of a pair share this id, and no others have it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> ENTANGLED_PAIR =
            COMPONENTS.registerComponentType("entangled_pair",
                    builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    private ModDataComponents() {}
}

package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Photonfluxion.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonCollectorBlockEntity>> PHOTON_COLLECTOR =
            BLOCK_ENTITIES.register("photon_collector",
                    () -> new BlockEntityType<>(PhotonCollectorBlockEntity::new, ModBlocks.PHOTON_COLLECTOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonCondenserBlockEntity>> PHOTON_CONDENSER =
            BLOCK_ENTITIES.register("photon_condenser",
                    () -> new BlockEntityType<>(PhotonCondenserBlockEntity::new, ModBlocks.PHOTON_CONDENSER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MirrorBlockEntity>> MIRROR =
            BLOCK_ENTITIES.register("mirror",
                    () -> new BlockEntityType<>(MirrorBlockEntity::new, ModBlocks.MIRROR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CollisionChamberBlockEntity>> COLLISION_CHAMBER =
            BLOCK_ENTITIES.register("collision_chamber",
                    () -> new BlockEntityType<>(CollisionChamberBlockEntity::new, ModBlocks.COLLISION_CHAMBER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonActivatorBlockEntity>> PHOTON_ACTIVATOR =
            BLOCK_ENTITIES.register("photon_activator",
                    () -> new BlockEntityType<>(PhotonActivatorBlockEntity::new, ModBlocks.PHOTON_ACTIVATOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonAnalyzerBlockEntity>> PHOTON_ANALYZER =
            BLOCK_ENTITIES.register("photon_analyzer",
                    () -> new BlockEntityType<>(PhotonAnalyzerBlockEntity::new, ModBlocks.PHOTON_ANALYZER.get()));

    private ModBlockEntities() {}
}

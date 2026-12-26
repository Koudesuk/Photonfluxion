package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightProjectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.blockentity.RiderControllerBlockEntity;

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
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EntangledMirrorBlockEntity>> ENTANGLED_MIRROR =
            BLOCK_ENTITIES.register("entangled_mirror",
                    () -> new BlockEntityType<>(EntangledMirrorBlockEntity::new, ModBlocks.ENTANGLED_MIRROR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CollisionChamberBlockEntity>> COLLISION_CHAMBER =
            BLOCK_ENTITIES.register("collision_chamber",
                    () -> new BlockEntityType<>(CollisionChamberBlockEntity::new, ModBlocks.COLLISION_CHAMBER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonActivatorBlockEntity>> PHOTON_ACTIVATOR =
            BLOCK_ENTITIES.register("photon_activator",
                    () -> new BlockEntityType<>(PhotonActivatorBlockEntity::new, ModBlocks.PHOTON_ACTIVATOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonAnalyzerBlockEntity>> PHOTON_ANALYZER =
            BLOCK_ENTITIES.register("photon_analyzer",
                    () -> new BlockEntityType<>(PhotonAnalyzerBlockEntity::new, ModBlocks.PHOTON_ANALYZER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonLiquefierBlockEntity>> PHOTON_LIQUEFIER =
            BLOCK_ENTITIES.register("photon_liquefier",
                    () -> new BlockEntityType<>(PhotonLiquefierBlockEntity::new, ModBlocks.PHOTON_LIQUEFIER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonReleaserBlockEntity>> PHOTON_RELEASER =
            BLOCK_ENTITIES.register("photon_releaser",
                    () -> new BlockEntityType<>(PhotonReleaserBlockEntity::new, ModBlocks.PHOTON_RELEASER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OpticalShutterBlockEntity>> OPTICAL_SHUTTER =
            BLOCK_ENTITIES.register("optical_shutter",
                    () -> new BlockEntityType<>(OpticalShutterBlockEntity::new, ModBlocks.OPTICAL_SHUTTER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HardLightProjectorBlockEntity>> HARD_LIGHT_PROJECTOR =
            BLOCK_ENTITIES.register("hard_light_projector",
                    () -> new BlockEntityType<>(HardLightProjectorBlockEntity::new, ModBlocks.HARD_LIGHT_PROJECTOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HardLightBlockEntity>> HARD_LIGHT =
            BLOCK_ENTITIES.register("hard_light",
                    () -> new BlockEntityType<>(HardLightBlockEntity::new, ModBlocks.HARD_LIGHT.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotonRiderBlockEntity>> PHOTON_RIDER =
            BLOCK_ENTITIES.register("photon_rider",
                    () -> new BlockEntityType<>(PhotonRiderBlockEntity::new, ModBlocks.PHOTON_RIDER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiderControllerBlockEntity>> RIDER_CONTROLLER =
            BLOCK_ENTITIES.register("photon_rider_controller",
                    () -> new BlockEntityType<>(RiderControllerBlockEntity::new, ModBlocks.RIDER_CONTROLLER.get()));

    private ModBlockEntities() {}
}

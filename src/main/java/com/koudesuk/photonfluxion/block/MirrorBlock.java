package com.koudesuk.photonfluxion.block;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;

/** Reflects the beams that hit its front. */
public class MirrorBlock extends AbstractMirrorBlock<MirrorBlockEntity> {
    public static final MapCodec<MirrorBlock> CODEC = simpleCodec(MirrorBlock::new);

    public MirrorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<MirrorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<MirrorBlockEntity> blockEntityType() {
        return ModBlockEntities.MIRROR.get();
    }

    /** Number of beams bouncing off the mirror. */
    @Override
    protected boolean hasComparatorOutput() {
        return true;
    }

    @Override
    protected BeamHit atFront(Level level, BlockPos pos, Vec3 point, Vec3 normal) {
        return BeamHit.reflect(point, pos, normal);
    }
}

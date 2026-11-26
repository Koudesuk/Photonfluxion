package com.koudesuk.photonfluxion.beam;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Implemented by blocks that do something other than "solid blocks stop beams".
 * Return {@code null} to let the beam pass through this cell.
 */
public interface BeamInteractor {
    @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray);
}

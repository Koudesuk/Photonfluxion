package com.koudesuk.photonfluxion.beam;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Block entity that consumes beams. Deliveries are buffered and consumed on the receiver's own tick,
 * so every delivery is counted exactly once whatever the block entity tick order is.
 */
public interface BeamReceiver {
    void receiveBeam(BeamKind kind, long flux, Vec3 direction, BlockPos source);
}

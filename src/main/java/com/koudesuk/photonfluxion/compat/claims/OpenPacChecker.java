package com.koudesuk.photonfluxion.compat.claims;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import xaero.pac.common.server.api.OpenPACServerAPI;

/** Open Parties and Claims: wilderness is free; a claim only for players its owner gave full access to. */
final class OpenPacChecker implements ClaimProtection.Checker {
    @Override
    public boolean mayAffect(ServerLevel level, UUID owner, BlockPos pos) {
        OpenPACServerAPI api = OpenPACServerAPI.get(level.getServer());
        Identifier dimension = level.dimension().identifier();
        if (api.getServerClaimsManager().get(dimension, pos) == null) {
            return true;
        }
        return api.getChunkProtection().hasChunkAccess(owner, dimension, pos.getX() >> 4, pos.getZ() >> 4);
    }
}

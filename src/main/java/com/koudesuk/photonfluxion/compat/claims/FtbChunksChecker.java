package com.koudesuk.photonfluxion.compat.claims;

import java.util.UUID;

import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** FTB Chunks: wilderness is free; a claimed chunk only for members and allies of the claiming team. */
final class FtbChunksChecker implements ClaimProtection.Checker {
    @Override
    public boolean mayAffect(ServerLevel level, UUID owner, BlockPos pos) {
        FTBChunksAPI.API api = FTBChunksAPI.api();
        if (!api.isManagerLoaded()) {
            return true;
        }
        ClaimedChunk chunk = api.getManager().getChunk(new ChunkDimPos(level, pos));
        if (chunk == null) {
            return true;
        }
        ChunkTeamData team = chunk.getTeamData();
        return team.isTeamMember(owner) || team.isAlly(owner);
    }
}

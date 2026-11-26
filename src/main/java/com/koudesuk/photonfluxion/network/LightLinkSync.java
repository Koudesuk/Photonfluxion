package com.koudesuk.photonfluxion.network;

import java.util.ArrayList;
import java.util.List;

import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.item.WrenchItem;
import com.koudesuk.photonfluxion.light.LightSourceLedger;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Periodically sends the light source ledger near players holding a Photonfluxion Wrench, so they can see which
 * lights feed which collectors. Same cadence as the detector beam sync; nobody else receives it.
 */
public final class LightLinkSync {
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % PhotonConfig.DETECTOR_SYNC_INTERVAL.getAsInt() != 0) {
            return;
        }
        double range = PhotonConfig.WRENCH_SOURCE_RANGE.getAsInt();
        for (ServerPlayer player : level.players()) {
            if (WrenchItem.isHeldBy(player)) {
                PacketDistributor.sendToPlayer(player, snapshot(level, player.blockPosition(), range));
            }
        }
    }

    private static LightLinksPayload snapshot(ServerLevel level, BlockPos viewer, double range) {
        List<LightLinksPayload.Source> sources = new ArrayList<>();
        LightSourceLedger.of(level).forEachSourceNear(viewer, range, (pos, collectors) -> {
            if (sources.size() < LightLinksPayload.MAX_SOURCES) {
                List<BlockPos> sent = collectors.size() > LightLinksPayload.MAX_COLLECTORS
                        ? collectors.subList(0, LightLinksPayload.MAX_COLLECTORS)
                        : collectors;
                sources.add(new LightLinksPayload.Source(pos, sent));
            }
        });
        return new LightLinksPayload(sources);
    }

    private LightLinkSync() {}
}

package com.koudesuk.photonfluxion.client;

import java.util.List;

import com.koudesuk.photonfluxion.item.PhotonDetectorItem;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Latest beam snapshot from the server. Shown only while the local player holds a detector and the data is fresh. */
public final class ClientBeamCache {
    private static final long STALE_TICKS = 40;

    private static List<BeamSnapshotPayload.Beam> beams = List.of();
    private static long receivedAt;

    public static void handle(BeamSnapshotPayload payload, IPayloadContext context) {
        beams = payload.beams();
        receivedAt = currentTime();
    }

    public static List<BeamSnapshotPayload.Beam> visible() {
        Player player = Minecraft.getInstance().player;
        if (player == null || !PhotonDetectorItem.isHeldBy(player) || currentTime() - receivedAt > STALE_TICKS) {
            return List.of();
        }
        return beams;
    }

    private static long currentTime() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? 0L : minecraft.level.getGameTime();
    }

    private ClientBeamCache() {}
}

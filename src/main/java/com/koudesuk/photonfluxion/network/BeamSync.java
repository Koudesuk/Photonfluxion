package com.koudesuk.photonfluxion.network;

import java.util.ArrayList;
import java.util.List;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.item.PhotonDetectorItem;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Periodically sends nearby beam paths to players holding a Photon Detector; nobody else receives beam data. */
public final class BeamSync {
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % PhotonConfig.DETECTOR_SYNC_INTERVAL.getAsInt() != 0) {
            return;
        }
        double range = PhotonConfig.DETECTOR_RANGE.getAsInt();
        for (ServerPlayer player : level.players()) {
            if (PhotonDetectorItem.isHeldBy(player)) {
                PacketDistributor.sendToPlayer(player, snapshot(level, player.position(), range));
            }
        }
    }

    private static BeamSnapshotPayload snapshot(ServerLevel level, Vec3 viewer, double range) {
        List<BeamSnapshotPayload.Beam> beams = new ArrayList<>();
        for (BeamEmitterBlockEntity emitter : ActiveBeams.in(level)) {
            BeamPath path = emitter.path();
            if (path == null || path.points().getFirst().distanceToSqr(viewer) > range * range) {
                continue;
            }
            List<Vec3> points = path.points().size() > BeamSnapshotPayload.MAX_POINTS
                    ? path.points().subList(0, BeamSnapshotPayload.MAX_POINTS)
                    : path.points();
            boolean condensed = emitter.beamKind() == BeamKind.CONDENSED;
            int strength = BeamSnapshotPayload.strength(emitter.emittedFlux(), fullFlux(condensed));
            beams.add(new BeamSnapshotPayload.Beam(points, condensed, strength, path.end()));
            if (beams.size() >= BeamSnapshotPayload.MAX_BEAMS) {
                break;
            }
        }
        return new BeamSnapshotPayload(beams);
    }

    /** The most a beam of this kind can carry with the current settings: the top of its strength scale. */
    private static long fullFlux(boolean condensed) {
        return condensed
                ? (long) Math.floor(PhotonConfig.CONDENSER_MAX_INPUT.getAsInt() * PhotonConfig.CONDENSER_EFFICIENCY.get())
                : PhotonConfig.COLLECTOR_MAX_OUTPUT.getAsInt();
    }

    private BeamSync() {}
}

package com.koudesuk.photonfluxion.network;

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightProjectorBlockEntity;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.item.PhotonDetectorItem;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload.Beam;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload.Kind;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Periodically sends nearby beam paths, and the ways of hard light roads, to players holding a Photon Detector; nobody else receives them. */
public final class BeamSync {
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % PhotonConfig.DETECTOR_SYNC_INTERVAL.getAsInt() != 0) {
            return;
        }
        double range = PhotonConfig.DETECTOR_RANGE.getAsInt();
        for (ServerPlayer player : level.players()) {
            if (PhotonDetectorItem.isHeldBy(player)) {
                PacketDistributor.sendToPlayer(player, new BeamSnapshotPayload(near(level, player.position(), range)));
            }
        }
    }

    /** What a Photon Detector at {@code viewer} shows: all that starts within {@code range} blocks. */
    public static List<Beam> near(ServerLevel level, Vec3 viewer, double range) {
        return Stream.concat(
                HardLightProjectorBlockEntity.in(level).stream()
                        .filter(projector -> startsNear(projector.path(), viewer, range)).map(BeamSync::road),
                ActiveBeams.in(level).stream()
                        .filter(emitter -> startsNear(emitter.path(), viewer, range)).map(BeamSync::beam))
                .limit(BeamSnapshotPayload.MAX_BEAMS).toList();
    }

    private static boolean startsNear(@Nullable BeamPath path, Vec3 viewer, double range) {
        return path != null && path.points().getFirst().distanceToSqr(viewer) <= range * range;
    }

    private static Beam beam(BeamEmitterBlockEntity emitter) {
        boolean condensed = emitter.beamKind() == BeamKind.CONDENSED;
        return new Beam(points(emitter.path()), condensed ? Kind.CONDENSED : Kind.WEAK,
                BeamSnapshotPayload.strength(emitter.glow(), fullFlux(condensed)), emitter.path().end());
    }

    /** It has to end somewhere, so its end never counts as a waste. */
    private static Beam road(HardLightProjectorBlockEntity projector) {
        return new Beam(points(projector.path()), Kind.ROAD,
                projector.status() == MachineStatus.PROJECTING ? BeamSnapshotPayload.FULL_STRENGTH : 0, BeamEnd.RECEIVED);
    }

    private static List<Vec3> points(BeamPath path) {
        return path.points().subList(0, Math.min(path.points().size(), BeamSnapshotPayload.MAX_POINTS));
    }

    /** The most a beam of this kind can carry with the current settings: the top of its strength scale. */
    private static long fullFlux(boolean condensed) {
        return condensed
                ? (long) Math.floor(PhotonConfig.CONDENSER_MAX_INPUT.getAsInt() * PhotonConfig.CONDENSER_EFFICIENCY.get())
                : PhotonConfig.COLLECTOR_MAX_OUTPUT.getAsInt();
    }

    private BeamSync() {}
}

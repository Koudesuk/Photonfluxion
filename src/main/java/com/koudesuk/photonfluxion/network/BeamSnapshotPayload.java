package com.koudesuk.photonfluxion.network;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.beam.BeamEnd;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.phys.Vec3;

/** Server -> detector holder: the beams and hard light roads near them. Only paths are sent, never machine internals. */
public record BeamSnapshotPayload(List<Beam> beams) implements CustomPacketPayload {
    public static final int MAX_BEAMS = 512;
    public static final int MAX_POINTS = 80;
    /** The strength of a beam at (or above) the full flux of its kind. */
    public static final int FULL_STRENGTH = 255;

    public enum Kind {
        WEAK,
        CONDENSED,
        /** No beam, but the way the road of a Hard Light Projector goes, or would go; its strength is all or nothing. */
        ROAD;

        static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.idMapper(
                ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Kind::ordinal);
    }

    /**
     * {@code strength}: how bright the beam is, {@link #strength(long, long) log scaled}; 0 = nothing right now
     * (the path is shown dimmed as a calibration guide). {@code end}: how the path ends.
     */
    public record Beam(List<Vec3> points, Kind kind, int strength, BeamEnd end) {
        public static final StreamCodec<ByteBuf, Beam> STREAM_CODEC = StreamCodec.composite(
                Vec3.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_POINTS)), Beam::points,
                Kind.STREAM_CODEC, Beam::kind,
                ByteBufCodecs.VAR_INT, Beam::strength,
                BeamEnd.STREAM_CODEC, Beam::end,
                Beam::new);

        public boolean active() {
            return strength > 0;
        }
    }

    /**
     * 0 for no flux, otherwise 1..{@link #FULL_STRENGTH} on a log scale where {@code full} Photon/t (or more) is full:
     * one decade more flux always looks the same step brighter, from a lone torch to a maxed machine.
     */
    public static int strength(long flux, long full) {
        if (flux <= 0L) {
            return 0;
        }
        double scale = Math.log1p(flux) / Math.log1p(Math.max(1L, full));
        return Math.clamp(1L + Math.round((FULL_STRENGTH - 1) * scale), 1, FULL_STRENGTH);
    }

    public static final Type<BeamSnapshotPayload> TYPE = new Type<>(Photonfluxion.id("beam_snapshot"));
    public static final StreamCodec<ByteBuf, BeamSnapshotPayload> STREAM_CODEC =
            Beam.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_BEAMS)).map(BeamSnapshotPayload::new, BeamSnapshotPayload::beams);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

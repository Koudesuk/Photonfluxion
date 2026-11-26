package com.koudesuk.photonfluxion.network;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> detector holder: the beams near them. Only paths are sent, never machine internals. */
public record BeamSnapshotPayload(List<Beam> beams) implements CustomPacketPayload {
    public static final int MAX_BEAMS = 512;
    public static final int MAX_POINTS = 80;

    /** {@code active}: currently carrying photons (inactive paths are shown dimmed as calibration guides). */
    public record Beam(List<Vec3> points, boolean condensed, boolean active) {
        public static final StreamCodec<ByteBuf, Beam> STREAM_CODEC = StreamCodec.composite(
                Vec3.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_POINTS)), Beam::points,
                ByteBufCodecs.BOOL, Beam::condensed,
                ByteBufCodecs.BOOL, Beam::active,
                Beam::new);
    }

    public static final Type<BeamSnapshotPayload> TYPE = new Type<>(Photonfluxion.id("beam_snapshot"));
    public static final StreamCodec<ByteBuf, BeamSnapshotPayload> STREAM_CODEC =
            Beam.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_BEAMS)).map(BeamSnapshotPayload::new, BeamSnapshotPayload::beams);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

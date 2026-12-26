package com.koudesuk.photonfluxion.item;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Photon Detector binding: the machine to aim. A {@code direct} one only needs a target. The other kind is a Mirror that is
 * aimed between a source the player picks and a target. The {@code source} is where the beam comes from, once picked; a
 * direct Mirror asks for it only when several beams hit it.
 */
public record DetectorLink(GlobalPos machine, boolean direct, Optional<BlockPos> source) {
    /** Up to 1.0.3 only Mirrors could be bound, hence the name. */
    public static final Codec<DetectorLink> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.fieldOf("mirror").forGetter(DetectorLink::machine),
            Codec.BOOL.optionalFieldOf("direct", false).forGetter(DetectorLink::direct),
            BlockPos.CODEC.optionalFieldOf("source").forGetter(DetectorLink::source)
    ).apply(i, DetectorLink::new));
    public static final StreamCodec<ByteBuf, DetectorLink> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, DetectorLink::machine,
            ByteBufCodecs.BOOL, DetectorLink::direct,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), DetectorLink::source,
            DetectorLink::new);

    public static DetectorLink of(GlobalPos machine, boolean direct) {
        return new DetectorLink(machine, direct, Optional.empty());
    }

    public DetectorLink withSource(BlockPos pos) {
        return new DetectorLink(machine, direct, Optional.of(pos));
    }
}

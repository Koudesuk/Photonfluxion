package com.koudesuk.photonfluxion.item;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Photon Detector binding: the mirror to aim and, once picked, the beam source feeding it. */
public record MirrorLink(GlobalPos mirror, Optional<BlockPos> source) {
    public static final Codec<MirrorLink> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.fieldOf("mirror").forGetter(MirrorLink::mirror),
            BlockPos.CODEC.optionalFieldOf("source").forGetter(MirrorLink::source)
    ).apply(i, MirrorLink::new));
    public static final StreamCodec<ByteBuf, MirrorLink> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, MirrorLink::mirror,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MirrorLink::source,
            MirrorLink::new);

    public static MirrorLink of(GlobalPos mirror) {
        return new MirrorLink(mirror, Optional.empty());
    }

    public MirrorLink withSource(BlockPos pos) {
        return new MirrorLink(mirror, Optional.of(pos));
    }
}

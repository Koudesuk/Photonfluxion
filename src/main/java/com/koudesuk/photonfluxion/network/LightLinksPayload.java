package com.koudesuk.photonfluxion.network;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> wrench holder: the light sources near them and the Photon Collectors drawing from each. */
public record LightLinksPayload(List<Source> sources) implements CustomPacketPayload {
    public static final int MAX_SOURCES = 1024;
    public static final int MAX_COLLECTORS = 64;

    /** A source with more than one collector shares its budget between them. */
    public record Source(BlockPos pos, List<BlockPos> collectors) {
        public static final StreamCodec<ByteBuf, Source> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Source::pos,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_COLLECTORS)), Source::collectors,
                Source::new);

        public boolean shared() {
            return collectors.size() > 1;
        }
    }

    public static final Type<LightLinksPayload> TYPE = new Type<>(Photonfluxion.id("light_links"));
    public static final StreamCodec<ByteBuf, LightLinksPayload> STREAM_CODEC =
            Source.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SOURCES)).map(LightLinksPayload::new, LightLinksPayload::sources);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

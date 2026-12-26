package com.koudesuk.photonfluxion.network;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.menu.RiderControllerMenu;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Photon Rider Controller sorting screen -> server: the stations it shows in their new order; none = the nearest first again. */
public record RiderArrangePayload(int containerId, List<BlockPos> stations) implements CustomPacketPayload {
    public static final Type<RiderArrangePayload> TYPE = new Type<>(Photonfluxion.id("rider_arrange"));
    /** One more than there are destinations: the station of the controller itself. */
    public static final StreamCodec<ByteBuf, RiderArrangePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RiderArrangePayload::containerId,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(RiderStationsPayload.MAX_STATIONS + 1)), RiderArrangePayload::stations,
            RiderArrangePayload::new);

    /** Server side, on the main thread. */
    public static void handle(RiderArrangePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof RiderControllerMenu menu && menu.containerId == payload.containerId()) {
            menu.arrange(payload.stations());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

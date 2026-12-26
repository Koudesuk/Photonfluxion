package com.koudesuk.photonfluxion.network;

import java.util.Optional;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.menu.RiderControllerMenu;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Photon Rider Controller screen -> server: what the station is to be called and where its riders go (nothing = to the next
 * station), and whether they leave now.
 */
public record RiderOrderPayload(int containerId, String name, Optional<BlockPos> destination, boolean depart) implements CustomPacketPayload {
    public static final Type<RiderOrderPayload> TYPE = new Type<>(Photonfluxion.id("rider_order"));
    public static final StreamCodec<ByteBuf, RiderOrderPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RiderOrderPayload::containerId,
            ByteBufCodecs.stringUtf8(PhotonRiderBlockEntity.NAME_LENGTH), RiderOrderPayload::name,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RiderOrderPayload::destination,
            ByteBufCodecs.BOOL, RiderOrderPayload::depart,
            RiderOrderPayload::new);

    /** Server side, on the main thread. */
    public static void handle(RiderOrderPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof RiderControllerMenu menu && menu.containerId == payload.containerId()) {
            menu.order(payload);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

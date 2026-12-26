package com.koudesuk.photonfluxion.network;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.menu.PhotonAnalyzerMenu;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Photon Analyzer screen -> server: the player turned to the tab with that root, so the snapshots are to show it from now on. */
public record AnalyzerTabPayload(int containerId, GlobalPos root) implements CustomPacketPayload {
    public static final Type<AnalyzerTabPayload> TYPE = new Type<>(Photonfluxion.id("analyzer_tab"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AnalyzerTabPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AnalyzerTabPayload::containerId,
            GlobalPos.STREAM_CODEC, AnalyzerTabPayload::root,
            AnalyzerTabPayload::new);

    /** Server side, on the main thread. */
    public static void handle(AnalyzerTabPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof PhotonAnalyzerMenu menu
                && menu.containerId == payload.containerId()) {
            menu.open(payload.root());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

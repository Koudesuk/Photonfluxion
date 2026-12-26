package com.koudesuk.photonfluxion.network;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.analyzer.MachineSettings;
import com.koudesuk.photonfluxion.menu.PhotonAnalyzerMenu;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Photon Analyzer screen -> server: unsaved settings of one machine of the analyzed system. {@code op} is
 * {@link PhotonAnalyzerMenu#PREVIEW} (show them in the view only), {@link PhotonAnalyzerMenu#SAVE} (put them on the
 * machine) or {@link PhotonAnalyzerMenu#DISCARD} (drop the preview). The open menu checks everything.
 */
public record AnalyzerActionPayload(int containerId, GlobalPos machine, int op, MachineSettings settings) implements CustomPacketPayload {
    public static final Type<AnalyzerActionPayload> TYPE = new Type<>(Photonfluxion.id("analyzer_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AnalyzerActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AnalyzerActionPayload::containerId,
            GlobalPos.STREAM_CODEC, AnalyzerActionPayload::machine,
            ByteBufCodecs.VAR_INT, AnalyzerActionPayload::op,
            MachineSettings.STREAM_CODEC, AnalyzerActionPayload::settings,
            AnalyzerActionPayload::new);

    /** Server side, on the main thread. */
    public static void handle(AnalyzerActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof PhotonAnalyzerMenu menu
                && menu.containerId == payload.containerId()) {
            menu.act(player, payload.machine(), payload.op(), payload.settings());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

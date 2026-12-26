package com.koudesuk.photonfluxion.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ModPayloads {
    /** The client handler is registered separately (RegisterClientPayloadHandlersEvent) to keep client code off servers. */
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(BeamSnapshotPayload.TYPE, BeamSnapshotPayload.STREAM_CODEC)
                .playToClient(LightLinksPayload.TYPE, LightLinksPayload.STREAM_CODEC)
                .playToClient(AnalyzerSnapshotPayload.TYPE, AnalyzerSnapshotPayload.STREAM_CODEC)
                .playToClient(RiderStationsPayload.TYPE, RiderStationsPayload.STREAM_CODEC)
                .playToServer(AnalyzerActionPayload.TYPE, AnalyzerActionPayload.STREAM_CODEC, AnalyzerActionPayload::handle)
                .playToServer(AnalyzerTabPayload.TYPE, AnalyzerTabPayload.STREAM_CODEC, AnalyzerTabPayload::handle)
                .playToServer(RiderOrderPayload.TYPE, RiderOrderPayload.STREAM_CODEC, RiderOrderPayload::handle)
                .playToServer(RiderArrangePayload.TYPE, RiderArrangePayload.STREAM_CODEC, RiderArrangePayload::handle);
    }

    private ModPayloads() {}
}

package com.koudesuk.photonfluxion.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ModPayloads {
    /** The client handler is registered separately (RegisterClientPayloadHandlersEvent) to keep client code off servers. */
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(BeamSnapshotPayload.TYPE, BeamSnapshotPayload.STREAM_CODEC)
                .playToClient(LightLinksPayload.TYPE, LightLinksPayload.STREAM_CODEC)
                .playToClient(AnalyzerSnapshotPayload.TYPE, AnalyzerSnapshotPayload.STREAM_CODEC)
                .playToServer(AnalyzerActionPayload.TYPE, AnalyzerActionPayload.STREAM_CODEC, AnalyzerActionPayload::handle);
    }

    private ModPayloads() {}
}

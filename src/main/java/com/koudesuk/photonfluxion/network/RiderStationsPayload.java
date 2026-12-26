package com.koudesuk.photonfluxion.network;

import java.util.List;
import java.util.Optional;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.machine.MachineStatus;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> whoever has a Photon Rider Controller open: its status, how many players stand on the platform, what that station
 * is called, where riders go (nothing = to the next station), where this station itself comes in the list, and every station
 * they could go to: in the order players gave them, then the others with the nearest first.
 */
public record RiderStationsPayload(int containerId, MachineStatus status, int riders, String name, Optional<BlockPos> destination,
        Optional<Here> here, List<Station> stations) implements CustomPacketPayload {
    public static final int MAX_STATIONS = 1024;
    /** Distance of a destination no beam leads to at the moment. */
    public static final int OUT_OF_REACH = -1;

    /** A platform: its middle cell, its name (may be empty) and the blocks to travel. */
    public record Station(BlockPos pos, String name, int distance) {
        public static final StreamCodec<ByteBuf, Station> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Station::pos,
                ByteBufCodecs.stringUtf8(PhotonRiderBlockEntity.NAME_LENGTH), Station::name,
                ByteBufCodecs.VAR_INT, Station::distance,
                Station::new);
    }

    /** The platform of the controller, and how many of the stations come before it. */
    public record Here(BlockPos pos, int place) {
        public static final StreamCodec<ByteBuf, Here> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Here::pos,
                ByteBufCodecs.VAR_INT, Here::place,
                Here::new);
    }

    public static final Type<RiderStationsPayload> TYPE = new Type<>(Photonfluxion.id("rider_stations"));
    public static final StreamCodec<ByteBuf, RiderStationsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RiderStationsPayload::containerId,
            ByteBufCodecs.VAR_INT.map(MachineStatus::byId, MachineStatus::ordinal), RiderStationsPayload::status,
            ByteBufCodecs.VAR_INT, RiderStationsPayload::riders,
            ByteBufCodecs.stringUtf8(PhotonRiderBlockEntity.NAME_LENGTH), RiderStationsPayload::name,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RiderStationsPayload::destination,
            ByteBufCodecs.optional(Here.STREAM_CODEC), RiderStationsPayload::here,
            Station.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_STATIONS)), RiderStationsPayload::stations,
            RiderStationsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

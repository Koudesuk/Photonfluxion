package com.koudesuk.photonfluxion.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Server -> the player with a Photon Analyzer open: everything its view shows about one tab of a Collision Chamber system.
 * Positions are world positions in the dimension of that tab; {@link #containerId} ties it to the open menu.
 *
 * @param tabs     every tab there is, the chamber's own first
 * @param open     which of them the rest is about
 * @param blocks   what to draw: every machine (with its block entity data, for the moving parts) and the
 *                 chamber's 27 cells
 * @param machines each machine's screen values ({@code menuValue} layout of its kind), for the side panel
 * @param beams    every beam of the system (with a preview: as they would go, where that differs)
 * @param preview  the beams show unsaved settings of one machine; everything else is the real state
 */
public record AnalyzerSnapshotPayload(int containerId, List<Tab> tabs, int open, Summary summary, List<SceneBlock> blocks,
        List<Machine> machines, List<Beam> beams, boolean preview) implements CustomPacketPayload {
    public static final Type<AnalyzerSnapshotPayload> TYPE = new Type<>(Photonfluxion.id("analyzer_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AnalyzerSnapshotPayload> STREAM_CODEC =
            StreamCodec.ofMember(AnalyzerSnapshotPayload::write, AnalyzerSnapshotPayload::read);
    /** Sanity limits for decoding (the server sends far fewer, see the analyzer config). */
    private static final int MAX_ENTRIES = 4096;
    private static final int MAX_POINTS = 256;
    private static final StreamCodec<ByteBuf, BlockState> BLOCK_STATE = ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY);

    /**
     * One part of the system that is shown by itself. {@code root}: where its light comes in, the chamber or an Entangled
     * Mirror. {@code exit}: the other mirror of that pair, and {@code parent} the number of the tab that one is in; null
     * and -1 for the chamber's. {@code status}: of the analyzer for the chamber's tab, else of the mirror at the root.
     */
    public record Tab(GlobalPos root, @Nullable GlobalPos exit, int parent, int status) {
        void write(RegistryFriendlyByteBuf buf) {
            buf.writeGlobalPos(root);
            buf.writeNullable(exit, (b, pos) -> b.writeGlobalPos(pos));
            buf.writeVarInt(parent);
            buf.writeVarInt(status);
        }

        static Tab read(RegistryFriendlyByteBuf buf) {
            return new Tab(buf.readGlobalPos(), buf.readNullable(b -> b.readGlobalPos()), buf.readVarInt(), buf.readVarInt());
        }
    }

    /**
     * The chamber's numbers. {@code stability} is 0..1000 or -1 without generation; {@code emitted} and {@code lost}
     * add up every beam of the open tab (photons sent, photons that never arrived).
     */
    public record Summary(int analyzerStatus, int chamberStatus, int condensedBeams, int weakBeams, long input, long collided,
            int generated, int averageGeneration, int energy, int capacity, int stability, long emitted, long lost) {
        public static final Summary EMPTY = new Summary(0, 0, 0, 0, 0L, 0L, 0, 0, 0, 0, -1, 0L, 0L);

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(analyzerStatus);
            buf.writeVarInt(chamberStatus);
            buf.writeVarInt(condensedBeams);
            buf.writeVarInt(weakBeams);
            buf.writeVarLong(input);
            buf.writeVarLong(collided);
            buf.writeVarInt(generated);
            buf.writeVarInt(averageGeneration);
            buf.writeVarInt(energy);
            buf.writeVarInt(capacity);
            buf.writeVarInt(stability);
            buf.writeVarLong(emitted);
            buf.writeVarLong(lost);
        }

        static Summary read(RegistryFriendlyByteBuf buf) {
            return new Summary(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(),
                    buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarLong(), buf.readVarLong());
        }
    }

    /** One block to draw; {@code tag} is its block entity's client data, empty when it has none. */
    public record SceneBlock(BlockPos pos, BlockState state, CompoundTag tag) {
        void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            BLOCK_STATE.encode(buf, state);
            ByteBufCodecs.COMPOUND_TAG.encode(buf, tag);
        }

        static SceneBlock read(RegistryFriendlyByteBuf buf) {
            return new SceneBlock(buf.readBlockPos(), BLOCK_STATE.decode(buf), ByteBufCodecs.COMPOUND_TAG.decode(buf));
        }
    }

    /**
     * A machine of the system. {@code values} follow its kind's menu layout; {@code editable}: this player may change
     * it (claims, adventure mode); {@code turnable}: a wrench could turn it.
     */
    public record Machine(BlockPos pos, int kind, int[] values, boolean editable, boolean turnable) {
        public int value(int index) {
            return index >= 0 && index < values.length ? values[index] : 0;
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(kind);
            buf.writeVarIntArray(values);
            buf.writeBoolean(editable);
            buf.writeBoolean(turnable);
        }

        static Machine read(RegistryFriendlyByteBuf buf) {
            return new Machine(buf.readBlockPos(), buf.readVarInt(), buf.readVarIntArray(64), buf.readBoolean(), buf.readBoolean());
        }
    }

    /**
     * One beam. {@code points}: the path it really takes; {@code lost}: the rest of its intended path when a crossing
     * beam annihilated it (else empty). {@code delivered}: photons that reach the target. {@code margin}: how centered
     * it hits its mirrors and its receiver, 0..1000, -1 when it reaches nothing. {@code collided}: photons it
     * collided in the chamber, -1 when it does not enter the chamber.
     */
    public record Beam(BlockPos source, boolean condensed, long emitted, long delivered, int mirrors, int end,
            @Nullable BlockPos target, List<Vec3> points, List<Vec3> lost, int margin, long collided) {
        void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(source);
            buf.writeBoolean(condensed);
            buf.writeVarLong(emitted);
            buf.writeVarLong(delivered);
            buf.writeVarInt(mirrors);
            buf.writeVarInt(end);
            buf.writeNullable(target, (b, pos) -> b.writeBlockPos(pos));
            writePoints(buf, points);
            writePoints(buf, lost);
            buf.writeVarInt(margin);
            buf.writeVarLong(collided);
        }

        static Beam read(RegistryFriendlyByteBuf buf) {
            return new Beam(buf.readBlockPos(), buf.readBoolean(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(),
                    buf.readVarInt(), buf.readNullable(b -> b.readBlockPos()), readPoints(buf), readPoints(buf), buf.readVarInt(),
                    buf.readVarLong());
        }
    }

    /** The tab this is about. */
    public Tab tab() {
        return tabs.get(open);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        writeList(buf, tabs, Tab::write);
        buf.writeVarInt(open);
        summary.write(buf);
        writeList(buf, blocks, SceneBlock::write);
        writeList(buf, machines, Machine::write);
        writeList(buf, beams, Beam::write);
        buf.writeBoolean(preview);
    }

    private static AnalyzerSnapshotPayload read(RegistryFriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        List<Tab> tabs = readList(buf, Tab::read);
        int open = buf.readVarInt();
        if (open < 0 || open >= tabs.size()) {
            throw new IllegalArgumentException("Analyzer snapshot of tab " + open + " of " + tabs.size());
        }
        return new AnalyzerSnapshotPayload(containerId, tabs, open, Summary.read(buf),
                readList(buf, SceneBlock::read), readList(buf, Machine::read), readList(buf, Beam::read), buf.readBoolean());
    }

    private interface Writer<T> {
        void write(T value, RegistryFriendlyByteBuf buf);
    }

    private static <T> void writeList(RegistryFriendlyByteBuf buf, List<T> list, Writer<T> writer) {
        buf.writeVarInt(list.size());
        for (T value : list) {
            writer.write(value, buf);
        }
    }

    private static <T> List<T> readList(RegistryFriendlyByteBuf buf, Function<RegistryFriendlyByteBuf, T> reader) {
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_ENTRIES) {
            throw new IllegalArgumentException("Analyzer snapshot with " + size + " entries");
        }
        List<T> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(reader.apply(buf));
        }
        return list;
    }

    private static void writePoints(RegistryFriendlyByteBuf buf, List<Vec3> points) {
        buf.writeVarInt(points.size());
        for (Vec3 point : points) {
            Vec3.STREAM_CODEC.encode(buf, point);
        }
    }

    private static List<Vec3> readPoints(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_POINTS) {
            throw new IllegalArgumentException("Analyzer beam with " + size + " points");
        }
        List<Vec3> points = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            points.add(Vec3.STREAM_CODEC.decode(buf));
        }
        return points;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

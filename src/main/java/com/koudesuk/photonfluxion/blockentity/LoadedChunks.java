package com.koudesuk.photonfluxion.blockentity;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Looks into chunks that are loaded anyway. {@code Level#getBlockEntity} and {@code Level#getBlockState} give the chunk a short
 * ticket each time, even when it is loaded already, so whoever asks every tick keeps it loaded for good; and one that is still
 * on its way, which {@code Level#isLoaded} calls loaded, they wait for with the whole server. These do neither.
 */
public final class LoadedChunks {
    /** The chunk around {@code pos}, or null when it is not loaded. */
    public static @Nullable LevelChunk at(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /** The block entity at {@code pos}, or null when there is none or its chunk is not loaded. */
    public static @Nullable BlockEntity blockEntity(Level level, BlockPos pos) {
        LevelChunk chunk = at(level, pos);
        return chunk == null ? null : chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE);
    }

    /** The block at {@code pos}, or null when its chunk is not loaded or it is outside of the world. */
    public static @Nullable BlockState blockState(Level level, BlockPos pos) {
        return new Reader(level).blockState(pos);
    }

    /** For many blocks close to each other: keeps the chunk it looked into last. Not to be kept beyond the tick. */
    public static final class Reader {
        private final Level level;
        private @Nullable LevelChunk chunk;
        private long chunkPos = ChunkPos.INVALID_CHUNK_POS;

        public Reader(Level level) {
            this.level = level;
        }

        /** The block at {@code pos}, or null when its chunk is not loaded or it is outside of the world. */
        public @Nullable BlockState blockState(BlockPos pos) {
            if (!level.isInValidBounds(pos)) {
                return null;
            }
            long wanted = ChunkPos.pack(pos);
            if (wanted != chunkPos) {
                chunkPos = wanted;
                chunk = at(level, pos);
            }
            return chunk == null ? null : chunk.getBlockState(pos);
        }
    }

    private LoadedChunks() {}
}

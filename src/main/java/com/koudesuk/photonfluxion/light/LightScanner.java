package com.koudesuk.photonfluxion.light;

import java.util.ArrayList;
import java.util.List;

import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/**
 * Finds light sources around a collector. Uses the block's own emission (not the propagated light level,
 * which would count one torch many times) and requires a clear line of sight: full opaque cubes block it.
 * Never touches unloaded chunks.
 */
public final class LightScanner {
    public record Candidate(BlockPos pos, double budget, double weight) {}

    public static List<Candidate> scan(Level level, BlockPos collector) {
        int radius = PhotonConfig.COLLECTOR_RADIUS.getAsInt();
        Search search = new Search(level, new LoadedChunks.Reader(level), collector, radius, PhotonConfig.COLLECTOR_MIN_EMISSION.getAsInt(),
                new ArrayList<>());
        SectionPos.betweenClosedStream(
                SectionPos.blockToSectionCoord(collector.getX() - radius),
                SectionPos.blockToSectionCoord(collector.getY() - radius),
                SectionPos.blockToSectionCoord(collector.getZ() - radius),
                SectionPos.blockToSectionCoord(collector.getX() + radius),
                SectionPos.blockToSectionCoord(collector.getY() + radius),
                SectionPos.blockToSectionCoord(collector.getZ() + radius)).forEach(search::look);
        return search.found();
    }

    /** One scan, a chunk section at a time: each knows which kinds of blocks it is made of, and in most of them none shines. */
    private record Search(Level level, LoadedChunks.Reader blocks, BlockPos collector, int radius, int minEmission, List<Candidate> found) {
        void look(SectionPos at) {
            LevelChunk chunk = LoadedChunks.at(level, at.origin());
            int index = level.getSectionIndexFromSectionY(at.y());
            if (chunk == null || index < 0 || index >= level.getSectionsCount()) {
                return;
            }
            LevelChunkSection section = chunk.getSection(index);
            if (section.hasOnlyAir() || !section.maybeHas(this::mayShine)) {
                return;
            }
            for (BlockPos cell : BlockPos.betweenClosed(
                    Math.max(at.minBlockX(), collector.getX() - radius),
                    Math.max(at.minBlockY(), collector.getY() - radius),
                    Math.max(at.minBlockZ(), collector.getZ() - radius),
                    Math.min(at.maxBlockX(), collector.getX() + radius),
                    Math.min(at.maxBlockY(), collector.getY() + radius),
                    Math.min(at.maxBlockZ(), collector.getZ() + radius))) {
                double distSqr = cell.distSqr(collector);
                if (distSqr > 0.0 && distSqr <= radius * radius) {
                    look(cell, section.getBlockState(cell.getX() & 15, cell.getY() & 15, cell.getZ() & 15), distSqr);
                }
            }
        }

        /** Whether some block with this state may be bright enough; a few kinds only know at their place. */
        private boolean mayShine(BlockState state) {
            return state.hasDynamicLightEmission() || state.getLightEmission(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= minEmission;
        }

        private void look(BlockPos cell, BlockState state, double distSqr) {
            int emission = state.getLightEmission(level, cell);
            if (emission < minEmission || state.is(ModTags.LIGHT_SOURCE_BLACKLIST)) {
                return;
            }
            BlockPos source = cell.immutable();
            if (isVisible(source)) {
                double budget = PhotonConfig.COLLECTOR_COEFFICIENT.get() * emission * emission * multiplier(state);
                found.add(new Candidate(source, budget, 1.0 - distSqr / ((radius + 1.0) * (radius + 1.0))));
            }
        }

        private boolean isVisible(BlockPos source) {
            Boolean visible = BlockGetter.traverseBlocks(Vec3.atCenterOf(source), Vec3.atCenterOf(collector), this, (search, cell) -> {
                if (cell.equals(source) || cell.equals(collector)) {
                    return null;
                }
                BlockState state = blocks.blockState(cell);
                return state == null || state.isSolidRender() ? Boolean.FALSE : null;
            }, search -> Boolean.TRUE);
            return visible;
        }
    }

    /** Photonium Blocks are worth several ordinary light sources of the same emission. */
    private static double multiplier(BlockState state) {
        return state.is(ModBlocks.PHOTONIUM_BLOCK) ? PhotonConfig.PHOTONIUM_LIGHT_MULTIPLIER.get() : 1.0;
    }

    private LightScanner() {}
}

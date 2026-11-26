package com.koudesuk.photonfluxion.light;

import java.util.ArrayList;
import java.util.List;

import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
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
        int minEmission = PhotonConfig.COLLECTOR_MIN_EMISSION.getAsInt();
        double coefficient = PhotonConfig.COLLECTOR_COEFFICIENT.get();
        double falloff = (radius + 1.0) * (radius + 1.0);
        List<Candidate> found = new ArrayList<>();

        for (BlockPos cell : BlockPos.betweenClosed(collector.offset(-radius, -radius, -radius), collector.offset(radius, radius, radius))) {
            double distSqr = cell.distSqr(collector);
            if (distSqr == 0.0 || distSqr > radius * radius || !level.isLoaded(cell)) {
                continue;
            }
            BlockState state = level.getBlockState(cell);
            int emission = state.getLightEmission(level, cell);
            if (emission < minEmission || state.is(ModTags.LIGHT_SOURCE_BLACKLIST)) {
                continue;
            }
            BlockPos source = cell.immutable();
            if (visible(level, source, collector)) {
                found.add(new Candidate(source, coefficient * emission * emission * multiplier(state), 1.0 - distSqr / falloff));
            }
        }
        return found;
    }

    /** Photonium Blocks are worth several ordinary light sources of the same emission. */
    private static double multiplier(BlockState state) {
        return state.is(ModBlocks.PHOTONIUM_BLOCK) ? PhotonConfig.PHOTONIUM_LIGHT_MULTIPLIER.get() : 1.0;
    }

    private static boolean visible(Level level, BlockPos source, BlockPos collector) {
        Boolean blocked = BlockGetter.traverseBlocks(Vec3.atCenterOf(source), Vec3.atCenterOf(collector), level, (l, cell) -> {
            if (cell.equals(source) || cell.equals(collector)) {
                return null;
            }
            if (!l.isLoaded(cell) || l.getBlockState(cell).isSolidRender()) {
                return Boolean.TRUE;
            }
            return null;
        }, l -> Boolean.FALSE);
        return !blocked;
    }

    private LightScanner() {}
}

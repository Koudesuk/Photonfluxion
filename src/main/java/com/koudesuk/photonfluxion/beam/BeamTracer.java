package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Server-side beam path solver. Uses vanilla's voxel traversal ({@link BlockGetter#traverseBlocks}) per straight leg;
 * mirrors start a new leg. Range is consumed by every leg and reflections are capped, so mirror loops terminate.
 */
public final class BeamTracer {
    public static BeamPath trace(Level level, BlockPos source, Vec3 origin, Vec3 direction, double range) {
        return trace(level, source, origin, direction, range, null);
    }

    /** The same, except that the beam goes on through chunks that are not loaded for as long as it did in {@code known}. */
    public static BeamPath trace(Level level, BlockPos source, Vec3 origin, Vec3 direction, double range, @Nullable BeamPath known) {
        int maxReflections = PhotonConfig.BEAM_MAX_REFLECTIONS.getAsInt();
        List<Vec3> points = new ArrayList<>();
        List<BlockPos> mirrors = new ArrayList<>();
        points.add(origin);

        LoadedChunks.Reader blocks = new LoadedChunks.Reader(level);
        Vec3 from = origin;
        Vec3 dir = direction.normalize();
        BlockPos skip = source;
        double remaining = range;

        while (true) {
            BeamRay ray = new BeamRay(from, from.add(dir.scale(remaining)), dir);
            Probe probe = new Probe(level, blocks, ray, skip, known, mirrors.size());
            BeamHit hit = BlockGetter.traverseBlocks(ray.from(), ray.to(), probe, Probe::visit, p -> null);
            if (hit == null) {
                points.add(ray.to());
                return new BeamPath(points, BeamEnd.OUT_OF_RANGE, null, dir, mirrors);
            }
            points.add(hit.point());
            switch (hit.type()) {
                case RECEIVE -> {
                    return new BeamPath(points, BeamEnd.RECEIVED, hit.pos(), dir, mirrors);
                }
                case BLOCK -> {
                    return new BeamPath(points, BeamEnd.BLOCKED, hit.pos(), dir, mirrors);
                }
                case UNLOADED -> {
                    return new BeamPath(points, BeamEnd.UNLOADED, hit.pos(), dir, mirrors);
                }
                case REFLECT -> {
                    if (mirrors.size() >= maxReflections) {
                        return new BeamPath(points, BeamEnd.TOO_MANY_REFLECTIONS, hit.pos(), dir, mirrors);
                    }
                    mirrors.add(hit.pos());
                    remaining -= from.distanceTo(hit.point());
                    dir = BeamMath.reflect(dir, hit.normal()).normalize();
                    from = hit.point();
                    skip = hit.pos();
                    if (remaining <= 1.0E-3) {
                        return new BeamPath(points, BeamEnd.OUT_OF_RANGE, null, dir, mirrors);
                    }
                }
            }
        }
    }

    /** Flux left after {@code reflections} mirror bounces. */
    public static long attenuate(long flux, int reflections) {
        if (reflections == 0) {
            return flux;
        }
        double keep = Math.pow(1.0 - PhotonConfig.MIRROR_LOSS.get(), reflections);
        return (long) Math.floor(flux * keep);
    }

    private record Probe(Level level, LoadedChunks.Reader blocks, BeamRay ray, BlockPos skip, @Nullable BeamPath known, int leg) {
        @Nullable BeamHit visit(BlockPos cell) {
            BlockState state = blocks.blockState(cell);
            if (state != null && state.isAir() || cell.equals(skip)) {
                return null;
            }
            BlockPos pos = cell.immutable();
            BeamHit hit = state != null ? look(pos, state) : BeamHit.unloaded(ray.entry(pos), pos);
            return hit != null && hit.type() == BeamHit.Type.UNLOADED && known != null ? known.recall(leg, ray, pos) : hit;
        }

        private @Nullable BeamHit look(BlockPos pos, BlockState state) {
            if (state.getBlock() instanceof BeamInteractor interactor) {
                return interactor.interact(level, pos, state, ray);
            }
            if (state.is(ModTags.BEAM_TRANSPARENT)) {
                return null;
            }
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                return null;
            }
            BlockHitResult hit = shape.clip(ray.from(), ray.to(), pos);
            return hit == null ? null : BeamHit.block(hit.getLocation(), pos);
        }
    }

    private BeamTracer() {}
}

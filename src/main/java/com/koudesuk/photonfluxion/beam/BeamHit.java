package com.koudesuk.photonfluxion.beam;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Result of a beam probing one block. {@code normal} is only set for reflections. */
public record BeamHit(Type type, Vec3 point, BlockPos pos, @Nullable Vec3 normal) {
    public enum Type {
        RECEIVE,
        BLOCK,
        REFLECT,
        UNLOADED
    }

    public static BeamHit receive(Vec3 point, BlockPos receiver) {
        return new BeamHit(Type.RECEIVE, point, receiver, null);
    }

    public static BeamHit block(Vec3 point, BlockPos pos) {
        return new BeamHit(Type.BLOCK, point, pos, null);
    }

    public static BeamHit reflect(Vec3 point, BlockPos mirror, Vec3 normal) {
        return new BeamHit(Type.REFLECT, point, mirror, normal);
    }

    public static BeamHit unloaded(Vec3 point, BlockPos pos) {
        return new BeamHit(Type.UNLOADED, point, pos, null);
    }
}

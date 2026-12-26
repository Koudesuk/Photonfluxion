package com.koudesuk.photonfluxion.beam;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** One straight leg of a beam: from origin (or last mirror) to the end of the remaining range. */
public record BeamRay(Vec3 from, Vec3 to, Vec3 dir) {
    public double length() {
        return from.distanceTo(to);
    }

    public Vec3 at(double distance) {
        return from.add(dir.scale(distance));
    }

    /** How close the endless line this ray lies on comes to {@code point}. */
    public double distanceTo(Vec3 point) {
        return point.subtract(from).cross(dir).length();
    }

    /** The point of this leg that is closest to {@code point}. */
    public Vec3 closestTo(Vec3 point) {
        return at(Math.clamp(point.subtract(from).dot(dir), 0.0, length()));
    }

    private @Nullable BlockHitResult cellHit(BlockPos pos) {
        return Shapes.block().clip(from, to, pos);
    }

    /** Point where this ray enters the unit cell at {@code pos}. */
    public Vec3 entry(BlockPos pos) {
        BlockHitResult hit = cellHit(pos);
        return hit != null ? hit.getLocation() : Vec3.atCenterOf(pos);
    }

    /** Face of the cell at {@code pos} that this ray enters through, or null when it starts inside. */
    public @Nullable Direction entryFace(BlockPos pos) {
        BlockHitResult hit = cellHit(pos);
        return hit != null ? hit.getDirection() : null;
    }
}

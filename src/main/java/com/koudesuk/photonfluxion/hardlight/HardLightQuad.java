package com.koudesuk.photonfluxion.hardlight;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * A piece of the outside of a brick of hard light, one tread wide or several of the same row: the {@code side} it is on and
 * its four corners, anticlockwise seen from outside. A corner is x, y, z inside the block, u and v on the texture, and how far
 * down the beam it is in blocks.
 * <p>
 * The texture has the top of a whole block in its upper half and the side below; smaller bricks are cut from that.
 */
public record HardLightQuad(Direction side, float[] corners) {
    public static final int CORNERS = 4;
    /** Floats per corner. */
    public static final int STRIDE = 6;

    /** Whether somebody whose eye is there, relative to the block, sees it from outside. */
    public boolean facesTowards(Vec3 eye) {
        double ahead = eye.get(side.getAxis()) - corners[side.getAxis().ordinal()];
        return side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? ahead > 0.0 : ahead < 0.0;
    }

    /**
     * The outside of the bricks in the block at {@code pos}. Next to each other they hide each other's sides, also those in
     * the four blocks {@code around} it, by {@link Direction#get2DDataValue()} (null = nothing there).
     */
    public static List<HardLightQuad> of(HardLightCell cell, @Nullable HardLightCell[] around, BlockPos pos) {
        Outside outside = new Outside(cell, around, pos, new ArrayList<>());
        for (int x = 0; x < HardLightCell.SIDE; x++) {
            for (int z = 0; z < HardLightCell.SIDE; z++) {
                if (cell.height(x, z) > 0) {
                    outside.tread(x, z);
                }
            }
        }
        return outside.quads;
    }

    private record Outside(HardLightCell cell, @Nullable HardLightCell[] around, BlockPos pos, List<HardLightQuad> quads) {
        void tread(int x, int z) {
            for (Direction side : Direction.values()) {
                if (shows(side, x, z)) {
                    row(side, x, z);
                }
            }
        }

        /** All steps are as high as a brick, so the next one hides a side whole or not at all. */
        private boolean shows(Direction side, int x, int z) {
            return side.getAxis().isVertical() || next(x + side.getStepX(), z + side.getStepZ(), side) != cell.height(x, z);
        }

        /** Treads of a row that look the same from this side are drawn as one, together with the first of them. */
        private void row(Direction side, int x, int z) {
            HardLightLeg leg = cell.leg(x, z);
            int stepX = leg.rows() == Direction.Axis.X ? 1 : 0;
            int stepZ = 1 - stepX;
            int at = x * stepX + z * stepZ;
            int most = leg.rows() == side.getAxis() ? 1 : leg.treadsDrawnAsOne();
            if (at % most > 0 && looksLike(side, x, z, x - stepX, z - stepZ)) {
                return;
            }
            int more = 0;
            while ((at + more + 1) % most > 0 && looksLike(side, x, z, x + (more + 1) * stepX, z + (more + 1) * stepZ)) {
                more++;
            }
            face(side, x, z, x + more * stepX, z + more * stepZ);
        }

        private boolean looksLike(Direction side, int x, int z, int otherX, int otherZ) {
            return cell.height(x, z) == cell.height(otherX, otherZ) && cell.leg(x, z).equals(cell.leg(otherX, otherZ))
                    && shows(side, otherX, otherZ);
        }

        /** Height of the tread there, at most one outside of this block on that side; 0 where there is none. */
        private int next(int x, int z, Direction side) {
            int insideX = Math.floorMod(x, HardLightCell.SIDE);
            int insideZ = Math.floorMod(z, HardLightCell.SIDE);
            HardLightCell there = insideX == x && insideZ == z ? cell : around[side.get2DDataValue()];
            return there == null ? 0 : there.height(insideX, insideZ);
        }

        /** One side of the bricks from this tread to the last one. */
        private void face(Direction side, int x, int z, int lastX, int lastZ) {
            float size = (float) HardLightLeg.TREAD;
            float top = cell.height(x, z) / 16.0F;
            float[] from = {x * size, top - HardLightLeg.STEP / 16.0F, z * size};
            float[] to = {(lastX + 1) * size, top, (lastZ + 1) * size};
            Direction.Axis axis = side.getAxis();
            int across = (axis.ordinal() + 1) % 3;
            int up = (axis.ordinal() + 2) % 3;
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            float[] corners = new float[CORNERS * STRIDE];
            for (int corner = 0; corner < CORNERS; corner++) {
                int turn = positive ? corner : CORNERS - 1 - corner;
                float[] at = positive ? to.clone() : from.clone();
                at[across] = (turn == 1 || turn == 2 ? to : from)[across];
                at[up] = (turn >= 2 ? to : from)[up];
                int index = corner * STRIDE;
                System.arraycopy(at, 0, corners, index, 3);
                corners[index + 3] = axis == Direction.Axis.X ? at[2] : at[0];
                corners[index + 4] = (axis == Direction.Axis.Y ? at[2] : 1.0F + top - at[1]) / 2.0F;
                corners[index + 5] = (float) cell.leg(x, z).travelled(pos.getX() + at[0], pos.getZ() + at[2]);
            }
            quads.add(new HardLightQuad(side, corners));
        }
    }
}

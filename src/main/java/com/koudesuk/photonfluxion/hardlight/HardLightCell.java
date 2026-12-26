package com.koudesuk.photonfluxion.hardlight;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The part of a hard light road inside one block: 4x4 treads, each with its own height and the leg of the road it belongs
 * to. This is all a hard light block stores; its shape and its look are worked out from it.
 */
public final class HardLightCell {
    /** Treads along each side of a block. */
    public static final int SIDE = 4;
    private static final int TREADS = SIDE * SIDE;
    /** A tread is its height above the bottom of the block (1-16 sixteenths, 0 = no tread) and, above these bits, its leg. */
    private static final int HEIGHT_BITS = 5;
    private static final int HEIGHT_MASK = (1 << HEIGHT_BITS) - 1;

    private static final Codec<int[]> TREADS_CODEC = Codec.INT_STREAM.comapFlatMap(stream -> Util.fixedSize(stream, TREADS), Arrays::stream);
    public static final Codec<HardLightCell> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            HardLightLeg.CODEC.listOf().fieldOf("legs").forGetter(cell -> cell.legs),
            TREADS_CODEC.fieldOf("treads").forGetter(cell -> cell.treads)).apply(instance, HardLightCell::new));

    private final List<HardLightLeg> legs;
    private final int[] treads;
    private @Nullable VoxelShape shape;

    private HardLightCell(List<HardLightLeg> legs, int[] treads) {
        this.legs = legs;
        this.treads = treads;
    }

    /** Keeps only the legs of {@code road} that these treads belong to. */
    static HardLightCell of(List<HardLightLeg> road, int[] treads) {
        List<HardLightLeg> legs = new ArrayList<>();
        int[] own = new int[TREADS];
        for (int i = 0; i < TREADS; i++) {
            if (treads[i] == 0) {
                continue;
            }
            HardLightLeg leg = road.get(treads[i] >> HEIGHT_BITS);
            if (!legs.contains(leg)) {
                legs.add(leg);
            }
            own[i] = tread(treads[i] & HEIGHT_MASK, legs.indexOf(leg));
        }
        return new HardLightCell(List.copyOf(legs), own);
    }

    static int[] noTreads() {
        return new int[TREADS];
    }

    static int index(int x, int z) {
        return z * SIDE + x;
    }

    static int tread(int height, int leg) {
        return height | leg << HEIGHT_BITS;
    }

    /** Height of a tread above the bottom of the block in sixteenths, 0 where there is none. */
    public int height(int x, int z) {
        return treads[index(x, z)] & HEIGHT_MASK;
    }

    HardLightLeg leg(int x, int z) {
        return legs.get(treads[index(x, z)] >> HEIGHT_BITS);
    }

    /** How far down the beam the first of these treads is, in the block at {@code pos}. */
    double start(BlockPos pos) {
        double start = Double.POSITIVE_INFINITY;
        for (int x = 0; x < SIDE; x++) {
            for (int z = 0; z < SIDE; z++) {
                if (height(x, z) > 0) {
                    start = Math.min(start, leg(x, z).travelled(pos.getX() + (x + 0.5) * HardLightLeg.TREAD, pos.getZ() + (z + 0.5) * HardLightLeg.TREAD));
                }
            }
        }
        return start;
    }

    /** What players and mobs walk on; worked out the first time somebody comes near. */
    public VoxelShape shape() {
        if (shape == null) {
            VoxelShape all = Shapes.empty();
            for (int x = 0; x < SIDE; x++) {
                for (int z = 0; z < SIDE; z++) {
                    if (height(x, z) > 0) {
                        all = Shapes.joinUnoptimized(all, box(x, z), BooleanOp.OR);
                    }
                }
            }
            shape = all.optimize();
        }
        return shape;
    }

    private VoxelShape box(int x, int z) {
        double size = HardLightLeg.TREAD;
        return Shapes.box(x * size, Math.max(0, height(x, z) - HardLightLeg.STEP) / 16.0, z * size, (x + 1) * size, height(x, z) / 16.0, (z + 1) * size);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof HardLightCell cell && Arrays.equals(treads, cell.treads) && legs.equals(cell.legs);
    }

    @Override
    public int hashCode() {
        return 31 * legs.hashCode() + Arrays.hashCode(treads);
    }
}

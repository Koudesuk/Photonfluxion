package com.koudesuk.photonfluxion.block;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Geometry of the Photon Rider platform: three by three blocks, one high. The controller is the middle cell; every other
 * cell holds a part block that knows its offset. Only the floor and a beacon in each corner are solid, so there is room for
 * several players, who can walk in from every side.
 * <p>
 * A beam that has no business with the platform ends at its edge, before it reaches the players on it. One that starts at a
 * machine beside the platform, or goes on into the Condenser or Mirror beside it, passes through.
 */
public final class RiderStructure {
    /** Height of the floor the riders stand on. */
    public static final double FLOOR = 4.0 / 16.0;
    /** From the middle of the platform to the middles of its beacons, along both axes. */
    public static final double BEACONS = 18.5 / 16.0;
    /** Legs may start or end right on a face of a cell; this far on they are inside the next one. */
    private static final double PAST_FACE = 1.0E-3;
    private static final VoxelShape MODEL = Shapes.or(Shapes.box(-1.0, 0.0, -1.0, 2.0, FLOOR, 2.0),
            beacon(-BEACONS, -BEACONS), beacon(BEACONS, -BEACONS), beacon(-BEACONS, BEACONS), beacon(BEACONS, BEACONS));
    private static final VoxelShape[] OUTLINES = new VoxelShape[9];
    private static final VoxelShape[] COLLISIONS = new VoxelShape[9];

    static {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                VoxelShape model = MODEL.move(1 - x, 0.0, 1 - z);
                OUTLINES[x * 3 + z] = model;
                COLLISIONS[x * 3 + z] = Shapes.join(model, Shapes.block(), BooleanOp.AND);
            }
        }
    }

    /** The beacon that far from the middle, with the lens on top of it. */
    private static VoxelShape beacon(double x, double z) {
        return Shapes.or(Block.column(7.0, 0.0, 15.0), Block.column(5.0, 15.0, 16.0)).move(x, 0.0, z);
    }

    /** The whole platform seen from the cell at offset (x, z); the controller is (1, 1). */
    public static VoxelShape outline(int x, int z) {
        return OUTLINES[x * 3 + z];
    }

    /** What is solid inside that cell. */
    public static VoxelShape collision(int x, int z) {
        return COLLISIONS[x * 3 + z];
    }

    public static Iterable<BlockPos> cells(BlockPos controller) {
        return BlockPos.betweenClosed(controller.offset(-1, 0, -1), controller.offset(1, 0, 1));
    }

    /** The box all nine cells make up. */
    public static AABB room(BlockPos controller) {
        return new AABB(controller).inflate(1.0, 0.0, 1.0);
    }

    /** Blocks between {@code pos} and the platform, along the grid: 0 inside it, 1 for a block that touches it. */
    private static int distance(BlockPos controller, BlockPos pos) {
        return Math.max(Math.abs(pos.getX() - controller.getX()) - 1, 0)
                + Math.abs(pos.getY() - controller.getY())
                + Math.max(Math.abs(pos.getZ() - controller.getZ()) - 1, 0);
    }

    /** Whether the block at {@code pos} shares a face with the platform. */
    public static boolean touches(BlockPos controller, BlockPos pos) {
        return distance(controller, pos) == 1;
    }

    /** Every block that shares a face with the platform. */
    public static List<BlockPos> around(BlockPos controller) {
        List<BlockPos> around = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(controller.offset(-2, -1, -2), controller.offset(2, 1, 2))) {
            if (touches(controller, pos)) {
                around.add(pos.immutable());
            }
        }
        return around;
    }

    /** The controller of the platform the cell at {@code pos} belongs to, or null when there is none or it is not loaded. */
    public static @Nullable BlockPos platformAt(Level level, BlockPos pos) {
        if (LoadedChunks.blockState(level, pos) == null) {
            return null;
        }
        BlockPos controller = MultiblockPartBlock.resolve(level, pos);
        BlockState state = LoadedChunks.blockState(level, controller);
        return state != null && state.getBlock() instanceof PhotonRiderBlock ? controller : null;
    }

    /** Whether whoever has their feet at {@code pos} stands on a platform; no beam burns them there. */
    public static boolean shelters(BlockGetter level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        return block instanceof PhotonRiderBlock || block instanceof PhotonRiderPartBlock;
    }

    static boolean canPlace(BlockPlaceContext context, BlockPos controller) {
        return MultiblockPartBlock.canPlace(context, cells(controller), room(controller));
    }

    static void placeParts(Level level, BlockPos controller) {
        BlockState part = ModBlocks.PHOTON_RIDER_PART.get().defaultBlockState();
        for (BlockPos cell : cells(controller)) {
            if (!cell.equals(controller) && level.getBlockState(cell).canBeReplaced()) {
                level.setBlock(cell, part
                        .setValue(PhotonRiderPartBlock.PX, cell.getX() - controller.getX() + 1)
                        .setValue(PhotonRiderPartBlock.PZ, cell.getZ() - controller.getZ() + 1), Block.UPDATE_ALL);
            }
        }
    }

    /** What the platform does to a beam that comes to its {@code cell}. */
    static @Nullable BeamHit interact(Level level, BlockPos controller, BlockPos cell, BeamRay ray) {
        if (startsBeside(controller, ray)) {
            return null;
        }
        Vec3 entry = ray.entry(cell);
        BlockPos behind = behind(controller, entry, ray);
        if (behind == null) {
            return BeamHit.receive(entry, controller);
        }
        BlockState state = LoadedChunks.blockState(level, behind);
        if (state == null) {
            // it may go on or not
            return BeamHit.unloaded(entry, cell);
        }
        return goesOnInto(level, behind, state, ray) ? null : BeamHit.receive(entry, controller);
    }

    private static boolean startsBeside(BlockPos controller, BeamRay ray) {
        return touches(controller, BlockPos.containing(ray.at(-PAST_FACE)));
    }

    /** The first cell behind the platform; null when the beam does not get that far. */
    private static @Nullable BlockPos behind(BlockPos controller, Vec3 entry, BeamRay ray) {
        return BlockGetter.traverseBlocks(entry.add(ray.dir().scale(PAST_FACE)), ray.to(), controller,
                (middle, cell) -> distance(middle, cell) == 0 ? null : cell.immutable(), middle -> null);
    }

    /** Whether there is a Condenser at {@code pos} that takes the beam or a Mirror that reflects it (or sends it elsewhere). */
    private static boolean goesOnInto(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        BeamHit hit = switch (state.getBlock()) {
            case PhotonCondenserBlock condenser -> condenser.interact(level, pos, state, ray);
            case AbstractMirrorBlock<?> mirror -> mirror.interact(level, pos, state, ray);
            default -> null;
        };
        return hit != null && hit.type() != BeamHit.Type.BLOCK;
    }

    private RiderStructure() {}
}

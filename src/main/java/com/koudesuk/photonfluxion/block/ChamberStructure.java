package com.koudesuk.photonfluxion.block;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;

/**
 * Geometry of the 3x3x3 Collision Chamber. The controller is the center cell (the model anchor); every other
 * cell holds a part block whose (px, py, pz) properties are its offset in the cube, so a part finds its
 * controller without any block entity. Cell (1, 0, 1) is the FE connector under the model.
 * <p>
 * Only the model is solid, for players and beams alike: the stepped power chassis at the bottom and the faceted
 * receiver above it. Everything else in the cube is open space.
 */
public final class ChamberStructure {
    /** Receiver center [8, 12.375, 8] of the model. */
    public static final Vec3 RECEIVER_OFFSET = new Vec3(0.5, 12.375 / 16.0, 0.5);

    /**
     * The receiver is a rhombicuboctahedron of edge 16 px around {@link #RECEIVER_OFFSET}: one face for each of the
     * 26 directions (i, j, k) in {-1, 0, 1}^3. Its 18 squares lie 8(1 + sqrt 2) px from the center, its 8 triangles
     * (the diagonal directions) 8(3 + sqrt 2) / sqrt 3 px.
     */
    private static final double SQUARE = 8.0 * (1.0 + Math.sqrt(2.0));
    private static final double TRIANGLE = 8.0 * (3.0 + Math.sqrt(2.0)) / Math.sqrt(3.0);
    private static final List<Face> RECEIVER = receiverFaces();
    /** Radius (blocks) of the sphere inside the receiver: a beam whose axis passes within it always gets in. */
    public static final double RECEIVER_RADIUS = SQUARE / 16.0;

    /** Power chassis tiers, bottom up: {y1, y2, a, b} in model px, each tier two crossed slabs 8 +- a by 8 +- b. */
    private static final int[][] CHASSIS_TIERS = {
            {-16, -14, 24, 18}, {-14, -11, 22, 16}, {-11, -10, 23, 17}, {-10, -8, 19, 14}, {-8, -7, 13, 9}};
    private static final VoxelShape CHASSIS = chassis();

    private static final VoxelShape[] OUTLINES = new VoxelShape[27];
    private static final VoxelShape[] COLLISIONS = new VoxelShape[27];

    static {
        // Selection: one slab for the chassis and one box for the receiver, so the frame stays clean
        double top = RECEIVER_OFFSET.y * 16.0 + SQUARE;
        VoxelShape outline = Shapes.or(px(-16, -16, -16, 32, -7, 32), px(8 - SQUARE, -7, 8 - SQUARE, 8 + SQUARE, top, 8 + SQUARE));
        // Collision: the exact chassis, and the receiver as its three square arms plus the largest cube inside it
        double core = TRIANGLE / Math.sqrt(3.0);
        VoxelShape body = Shapes.or(CHASSIS,
                around(SQUARE, 8.0, 8.0), around(8.0, SQUARE, 8.0), around(8.0, 8.0, SQUARE), around(core, core, core));
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    OUTLINES[index(x, y, z)] = outline.move(1 - x, 1 - y, 1 - z);
                    COLLISIONS[index(x, y, z)] = Shapes.join(body.move(1 - x, 1 - y, 1 - z), Shapes.block(), BooleanOp.AND);
                }
            }
        }
    }

    private record Face(Vec3 normal, double distance) {}

    private static List<Face> receiverFaces() {
        List<Face> faces = new ArrayList<>();
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                for (int k = -1; k <= 1; k++) {
                    int axes = Math.abs(i) + Math.abs(j) + Math.abs(k);
                    if (axes > 0) {
                        faces.add(new Face(new Vec3(i, j, k).normalize(), (axes == 3 ? TRIANGLE : SQUARE) / 16.0));
                    }
                }
            }
        }
        return List.copyOf(faces);
    }

    private static VoxelShape chassis() {
        VoxelShape shape = Shapes.empty();
        for (int[] t : CHASSIS_TIERS) {
            shape = Shapes.or(shape,
                    px(8 - t[2], t[0], 8 - t[3], 8 + t[2], t[1], 8 + t[3]),
                    px(8 - t[3], t[0], 8 - t[2], 8 + t[3], t[1], 8 + t[2]));
        }
        return shape;
    }

    /** Box of half-size (hx, hy, hz) px around the receiver center. */
    private static VoxelShape around(double hx, double hy, double hz) {
        double cy = RECEIVER_OFFSET.y * 16.0;
        return px(8 - hx, cy - hy, 8 - hz, 8 + hx, cy + hy, 8 + hz);
    }

    /** Box in model pixels, relative to the controller cell. */
    private static VoxelShape px(double x1, double y1, double z1, double x2, double y2, double z2) {
        return Shapes.box(x1 / 16.0, y1 / 16.0, z1 / 16.0, x2 / 16.0, y2 / 16.0, z2 / 16.0);
    }

    private static int index(int x, int y, int z) {
        return (x * 3 + y) * 3 + z;
    }

    /** Selection outline of the whole model seen from the cell at offset (x, y, z); the controller is (1, 1, 1). */
    public static VoxelShape outline(int x, int y, int z) {
        return OUTLINES[index(x, y, z)];
    }

    /** The part of the model inside the cell at offset (x, y, z), so players can walk into the open corners. */
    public static VoxelShape collision(int x, int y, int z) {
        return COLLISIONS[index(x, y, z)];
    }

    public static BlockPos controllerOf(BlockPos part, BlockState state) {
        return part.offset(1 - state.getValue(CollisionChamberPartBlock.PX),
                1 - state.getValue(CollisionChamberPartBlock.PY),
                1 - state.getValue(CollisionChamberPartBlock.PZ));
    }

    /** Parts resolve to their controller, anything else to itself. */
    public static BlockPos resolve(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CollisionChamberPartBlock ? controllerOf(pos, state) : pos;
    }

    public static Iterable<BlockPos> cells(BlockPos controller) {
        return BlockPos.betweenClosed(controller.offset(-1, -1, -1), controller.offset(1, 1, 1));
    }

    public static boolean canPlace(BlockPlaceContext context, BlockPos controller) {
        Level level = context.getLevel();
        for (BlockPos cell : cells(controller)) {
            if (!level.isInWorldBounds(cell) || !level.getBlockState(cell).canBeReplaced(context)) {
                return false;
            }
        }
        return level.isUnobstructed(null, Shapes.create(new AABB(controller).inflate(1.0)));
    }

    public static void placeParts(Level level, BlockPos controller) {
        BlockState part = ModBlocks.COLLISION_CHAMBER_PART.get().defaultBlockState();
        for (BlockPos cell : cells(controller)) {
            if (!cell.equals(controller) && level.getBlockState(cell).canBeReplaced()) {
                level.setBlock(cell, part
                        .setValue(CollisionChamberPartBlock.PX, cell.getX() - controller.getX() + 1)
                        .setValue(CollisionChamberPartBlock.PY, cell.getY() - controller.getY() + 1)
                        .setValue(CollisionChamberPartBlock.PZ, cell.getZ() - controller.getZ() + 1), Block.UPDATE_ALL);
            }
        }
    }

    /** Removes the parts belonging to {@code controller} without drops (the controller drops the item). */
    public static void removeParts(Level level, BlockPos controller) {
        for (BlockPos cell : cells(controller)) {
            BlockState state = level.getBlockState(cell);
            if (state.getBlock() instanceof CollisionChamberPartBlock && controllerOf(cell, state).equals(controller)) {
                level.removeBlock(cell, false);
            }
        }
    }

    /**
     * A beam is received where it first meets the receiver's faces and blocked where it first meets the chassis,
     * whichever comes first, from any angle; when it misses both it passes through the open space of the cube.
     */
    public static @Nullable BeamHit interact(BlockPos controller, BlockPos cell, BeamRay ray) {
        double received = enterReceiver(ray.from(), ray.dir(), Vec3.atLowerCornerOf(controller).add(RECEIVER_OFFSET));
        BlockHitResult chassis = CHASSIS.clip(ray.from(), ray.to(), controller);
        if (chassis != null && (received < 0.0 || ray.from().distanceTo(chassis.getLocation()) < received)) {
            return BeamHit.block(chassis.getLocation(), cell);
        }
        return received >= 0.0 && received <= ray.length() ? BeamHit.receive(ray.at(received), controller) : null;
    }

    /**
     * Distance along the ray (unit {@code dir}) to where it enters the receiver, or -1 when it misses; a start inside
     * counts as 0. The ray is clipped against every face plane: it is inside where it is behind all of them.
     */
    private static double enterReceiver(Vec3 from, Vec3 dir, Vec3 center) {
        Vec3 offset = from.subtract(center);
        double enter = 0.0;
        double exit = Double.POSITIVE_INFINITY;
        for (Face face : RECEIVER) {
            double gap = face.distance() - face.normal().dot(offset);
            double approach = face.normal().dot(dir);
            if (Math.abs(approach) < 1.0E-9) {
                if (gap < 0.0) {
                    return -1.0;
                }
            } else if (approach < 0.0) {
                enter = Math.max(enter, gap / approach);
            } else {
                exit = Math.min(exit, gap / approach);
            }
        }
        return enter <= exit ? enter : -1.0;
    }

    /**
     * Distance (blocks) from the receiver's center to its surface along unit {@code dir}: where that ray leaves the
     * nearest face plane in front of it (the receiver is convex, so that is the surface).
     */
    public static double receiverSurface(Vec3 dir) {
        double nearest = Double.POSITIVE_INFINITY;
        for (Face face : RECEIVER) {
            double facing = face.normal().dot(dir);
            if (facing > 1.0E-9) {
                nearest = Math.min(nearest, face.distance() / facing);
            }
        }
        return nearest;
    }

    /** Energy capability of a part block: only the bottom-center connector exposes the chamber buffer. */
    public static @Nullable EnergyHandler connectorEnergy(Level level, BlockPos pos, BlockState state) {
        boolean connector = state.getValue(CollisionChamberPartBlock.PX) == 1
                && state.getValue(CollisionChamberPartBlock.PY) == 0
                && state.getValue(CollisionChamberPartBlock.PZ) == 1;
        if (connector && level.getBlockEntity(controllerOf(pos, state)) instanceof CollisionChamberBlockEntity chamber) {
            return chamber.energy();
        }
        return null;
    }

    private ChamberStructure() {}
}

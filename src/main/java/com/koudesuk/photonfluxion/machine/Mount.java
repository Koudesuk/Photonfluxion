package com.koudesuk.photonfluxion.machine;

import com.koudesuk.photonfluxion.beam.BeamMath;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Orientation of a six-way block, given by its {@code FACING}. Each constant is the rotation table of a vanilla
 * blockstate dispatch, used by the generated blockstate, so chunk mesh, renderer and game logic share one rotation:
 * {@code world = Ry(-y) * Rx(-x) * model}, exactly what blockstate rotations do.
 */
public enum Mount {
    /**
     * Model built standing up, {@code FACING} says where its top points and the base sits on the opposite face
     * (Mirror). Vanilla's {@code ROTATIONS_COLUMN_WITH_FACING}; UP is the identity.
     */
    COLUMN {
        @Override
        public int xRot(Direction facing) {
            return switch (facing) {
                case UP -> 0;
                case DOWN -> 180;
                default -> 90;
            };
        }
    },
    /**
     * Model built with its front to the north, {@code FACING} says where the front points (Condenser nozzle).
     * Vanilla's {@code ROTATION_FACING}; NORTH is the identity and the horizontal facings match
     * {@link BeamMath#facingYaw}.
     */
    FRONT {
        @Override
        public int xRot(Direction facing) {
            return switch (facing) {
                case UP -> 270;
                case DOWN -> 90;
                default -> 0;
            };
        }
    };

    public abstract int xRot(Direction facing);

    /** Both tables turn the horizontal facings the same way; UP and DOWN need no yaw. */
    public int yRot(Direction facing) {
        return switch (facing) {
            case SOUTH -> 180;
            case WEST -> 270;
            case EAST -> 90;
            default -> 0;
        };
    }

    /** Model space to world space; both relative to the block center. */
    public Vec3 toWorld(Direction facing, Vec3 model) {
        return BeamMath.rotateY(BeamMath.rotateX(model, -xRot(facing)), -yRot(facing));
    }

    /** World space to model space; both relative to the block center. */
    public Vec3 toModel(Direction facing, Vec3 world) {
        return BeamMath.rotateX(BeamMath.rotateY(world, yRot(facing)), xRot(facing));
    }

    /** The world side a side of the model ends up on. */
    public Direction toWorld(Direction facing, Direction model) {
        return Direction.getApproximateNearest(toWorld(facing, Vec3.atLowerCornerOf(model.getUnitVec3i())));
    }

    /** The side of the model that ends up on a world side. */
    public Direction toModel(Direction facing, Direction world) {
        return Direction.getApproximateNearest(toModel(facing, Vec3.atLowerCornerOf(world.getUnitVec3i())));
    }
}

package com.koudesuk.photonfluxion.block;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorMachine;
import com.koudesuk.photonfluxion.machine.Mount;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A mirror plane that turns on its base, and does something ({@link #atFront}) with beams that hit its front inside this
 * cell; its back blocks them. Rays that miss the plane inside the cell pass by. The base attaches to the clicked face, like
 * an amethyst cluster: {@link #FACING} is where the mirror's top points (UP = standing on the floor, the original mirror).
 */
public abstract class AbstractMirrorBlock<T extends MachineBlockEntity & MirrorMachine> extends MachineBlock<T> implements BeamInteractor {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** The base and the room the mirror usually turns in; the same at every angle. Built with the top to the north. */
    private static final Map<Direction, VoxelShape> BODY = Shapes.rotateAll(Shapes.or(
            Block.boxZ(14.0, 13.0, 16.0),
            Block.boxZ(11.0, 0.0, 13.0)));
    /** Degrees of yaw from one shape to the next: the big step of the screen buttons. */
    private static final int YAW_STEP = 15;
    /** The body with the two arms holding the mirror, per yaw step. Half a turn swaps the arms, so 180 degrees do. */
    private static final Map<Direction, VoxelShape[]> SHAPES = Util.makeEnumMap(Direction.class, AbstractMirrorBlock::shapes);

    protected AbstractMirrorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    /** What becomes of a beam that hits the front at {@code point}, where the mirror's normal is {@code normal}. */
    protected abstract BeamHit atFront(Level level, BlockPos pos, Vec3 point, Vec3 normal);

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        double yaw = level.getBlockEntity(pos) instanceof MirrorMachine mirror ? mirror.yaw() : 0.0;
        VoxelShape[] shapes = SHAPES.get(state.getValue(FACING));
        return shapes[Math.floorMod(Math.round(yaw / YAW_STEP), shapes.length)];
    }

    private static VoxelShape[] shapes(Direction facing) {
        VoxelShape[] shapes = new VoxelShape[180 / YAW_STEP];
        for (int i = 0; i < shapes.length; i++) {
            shapes[i] = Shapes.or(BODY.get(facing), arm(facing, i * YAW_STEP), arm(facing, i * YAW_STEP + 180));
        }
        return shapes;
    }

    /** Bounds of the model's west arm, [1, 3, 6.875] to [2.625, 11, 9.125], turned by the yaw and then by the mount. */
    private static VoxelShape arm(Direction facing, double yaw) {
        double cos = Math.abs(Math.cos(Math.toRadians(yaw)));
        double sin = Math.abs(Math.sin(Math.toRadians(yaw)));
        Vec3 half = new Vec3(0.8125 * cos + 1.125 * sin, 4.0, 0.8125 * sin + 1.125 * cos).scale(1.0 / 16.0);
        Vec3 middle = BeamMath.rotateY(new Vec3(-6.1875, -1.0, 0.0), yaw).scale(1.0 / 16.0);
        return Shapes.create(new AABB(Mount.COLUMN.toWorld(facing, middle.subtract(half)), Mount.COLUMN.toWorld(facing, middle.add(half)))
                .move(0.5, 0.5, 0.5));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
        super.setPlacedBy(level, pos, state, by, itemStack);
        // a mirror picked up with the Wrench keeps its saved angles
        if (!level.isClientSide() && by != null && !itemStack.has(DataComponents.BLOCK_ENTITY_DATA)
                && level.getBlockEntity(pos) instanceof MirrorMachine mirror) {
            mirror.faceTowards(by.getDirection().getOpposite());
        }
    }

    /**
     * Dust connects to the sides of an axis that has a redstone step ({@code direction} goes from the dust to this
     * mirror). The block entity tells its neighbours when that changes.
     */
    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return direction != null && level.getBlockEntity(pos) instanceof MirrorMachine mirror
                && mirror.connectsRedstone(direction.getOpposite());
    }

    @Override
    public final @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        if (!(level.getBlockEntity(pos) instanceof MirrorMachine mirror)) {
            return BeamHit.block(ray.entry(pos), pos);
        }
        Vec3 normal = mirror.normal();
        double facing = ray.dir().dot(normal);
        if (Math.abs(facing) < 1.0E-6) {
            return null;
        }
        double t = mirror.planePoint().subtract(ray.from()).dot(normal) / facing;
        if (t < 0.0 || t > ray.length()) {
            return null;
        }
        Vec3 point = ray.at(t);
        if (!new AABB(pos).inflate(1.0E-4).contains(point)) {
            return null;
        }
        return facing < 0.0 ? atFront(level, pos, point, normal) : BeamHit.block(point, pos);
    }
}

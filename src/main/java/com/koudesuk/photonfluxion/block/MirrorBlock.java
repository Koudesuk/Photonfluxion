package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Reflects beams that hit the front of its mirror plane (inside this cell); the back of the mirror blocks them.
 * Rays that miss the plane inside the cell pass by. The base attaches to the clicked face, like an amethyst
 * cluster: {@link #FACING} is where the mirror's top points (UP = standing on the floor, the original mirror).
 */
public class MirrorBlock extends MachineBlock<MirrorBlockEntity> implements BeamInteractor {
    public static final MapCodec<MirrorBlock> CODEC = simpleCodec(MirrorBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final VoxelShape SHAPE_Y = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);
    private static final VoxelShape SHAPE_Z = Block.box(1.0, 1.0, 0.0, 15.0, 15.0, 16.0);
    private static final VoxelShape SHAPE_X = Block.box(0.0, 1.0, 1.0, 16.0, 15.0, 15.0);

    public MirrorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<MirrorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<MirrorBlockEntity> blockEntityType() {
        return ModBlockEntities.MIRROR.get();
    }

    /** Number of beams bouncing off the mirror. */
    @Override
    protected boolean hasComparatorOutput() {
        return true;
    }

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
        return switch (state.getValue(FACING).getAxis()) {
            case X -> SHAPE_X;
            case Y -> SHAPE_Y;
            case Z -> SHAPE_Z;
        };
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
        super.setPlacedBy(level, pos, state, by, itemStack);
        // a mirror picked up with the Wrench keeps its saved angles
        if (!level.isClientSide() && by != null && !itemStack.has(DataComponents.BLOCK_ENTITY_DATA)
                && level.getBlockEntity(pos) instanceof MirrorBlockEntity mirror) {
            mirror.faceTowards(by.getDirection().getOpposite());
        }
    }

    /**
     * Dust connects to the sides of an axis that has a redstone step ({@code direction} goes from the dust to this
     * mirror). The block entity tells its neighbours when that changes.
     */
    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return direction != null && level.getBlockEntity(pos) instanceof MirrorBlockEntity mirror
                && mirror.connectsRedstone(direction.getOpposite());
    }

    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        if (!(level.getBlockEntity(pos) instanceof MirrorBlockEntity mirror)) {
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
        return facing < 0.0 ? BeamHit.reflect(point, pos, normal) : BeamHit.block(point, pos);
    }
}

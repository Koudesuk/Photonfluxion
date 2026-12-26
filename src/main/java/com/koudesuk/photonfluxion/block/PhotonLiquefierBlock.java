package com.koudesuk.photonfluxion.block;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Photons to Liquid Photon and back ({@link PhotonLiquefierBlockEntity}). The faces the player opens or closes turn with it. */
public class PhotonLiquefierBlock extends DirectionalMachineBlock<PhotonLiquefierBlockEntity> implements BeamInteractor {
    public static final MapCodec<PhotonLiquefierBlock> CODEC = simpleCodec(PhotonLiquefierBlock::new);
    /** The model; built with the readout to the north. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.boxZ(14.0, 0.0, 1.0, 1.0, 15.0), // seal, base and cap
            Block.boxZ(16.0, 1.0, 4.0, 1.0, 16.0),
            Block.boxZ(16.0, 13.0, 16.0, 1.0, 16.0),
            Block.boxZ(16.0, 4.0, 13.0, 1.0, 4.0), // frame, in front of the tank and behind it
            Block.boxZ(16.0, 4.0, 13.0, 13.0, 16.0),
            Block.boxZ(14.0, 4.0, 13.0, 4.0, 13.0), // tank, its panes set back in the frame
            Block.boxZ(10.0, 1.0, 13.0, 0.0, 1.0))); // readout and keypad

    public PhotonLiquefierBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<PhotonLiquefierBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<PhotonLiquefierBlockEntity> blockEntityType() {
        return ModBlockEntities.PHOTON_LIQUEFIER.get();
    }

    /** Tank fill, like a cauldron. */
    @Override
    protected boolean hasComparatorOutput() {
        return true;
    }

    /** The front faces the player. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /**
     * Buckets and other fluid containers fill or empty the tank instead of opening the GUI. Only the server knows what
     * the tank holds, so the client just swings and leaves it to the server.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PhotonLiquefierBlockEntity liquefier
                && liquefier.useContainer(player, hand)) {
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Buttons, levers and the like attach to the whole cell. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Takes beams through its input faces, but only while it liquefies them. */
    @Override
    public @Nullable BeamHit interact(Level level, BlockPos pos, BlockState state, BeamRay ray) {
        boolean taken = level.getBlockEntity(pos) instanceof PhotonLiquefierBlockEntity liquefier && liquefier.takesBeams(ray.entryFace(pos));
        return taken ? BeamHit.receive(ray.entry(pos), pos) : BeamHit.block(ray.entry(pos), pos);
    }
}

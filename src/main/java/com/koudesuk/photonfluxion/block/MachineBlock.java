package com.koudesuk.photonfluxion.block;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamInteractor;
import com.koudesuk.photonfluxion.blockentity.LoadedChunks;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.item.PhotonAnalyzerItem;
import com.koudesuk.photonfluxion.item.PhotonDetectorItem;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared behaviour of every Photonfluxion machine: ACTIVE state (animated textures), server ticker,
 * GUI on use, letting the Photon Detector act instead of the GUI, wrench handling and the owner record.
 */
public abstract class MachineBlock<T extends MachineBlockEntity> extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    protected MachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    protected abstract BlockEntityType<T> blockEntityType();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return blockEntityType().create(pos, state);
    }

    @Override
    public <E extends BlockEntity> @Nullable BlockEntityTicker<E> getTicker(Level level, BlockState state, BlockEntityType<E> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, blockEntityType(), (l, pos, s, machine) -> machine.serverTick((ServerLevel) l));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** The camera of a rider looks past the machines beams go through; walls still stop it. */
    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this instanceof BeamInteractor && PhotonRideEntity.carries(context) ? Shapes.empty() : super.getVisualShape(state, level, pos, context);
    }

    /**
     * Whether comparators read this machine. Off by default so a machine without a reading keeps behaving like a plain
     * block for comparators (they may still read through it, as before).
     */
    protected boolean hasComparatorOutput() {
        return false;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return hasComparatorOutput();
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return comparatorSignalAt(level, pos);
    }

    /** The reading of the machine at {@code pos}; chamber parts answer for their controller. */
    static int comparatorSignalAt(Level level, BlockPos pos) {
        MachineBlockEntity machine = MachineBlockEntity.at(level, pos);
        return machine != null ? machine.comparatorSignal() : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        neighbourChanged(level, pos);
    }

    /** Lets the machine at {@code pos} know that redstone may have changed. */
    static void neighbourChanged(Level level, BlockPos pos) {
        if (LoadedChunks.blockEntity(level, pos) instanceof MachineBlockEntity machine) {
            machine.onNeighbourChanged();
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return itemUse(stack, level, pos, player);
    }

    /**
     * Shared by machines and chamber parts: the Detector acts as an item, and so does the Photon Analyzer item where
     * it links (a chamber) or hands its link over (a placed analyzer); wrenches turn or pick up machines.
     */
    static InteractionResult itemUse(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (stack.getItem() instanceof PhotonDetectorItem || PhotonAnalyzerItem.linksAt(stack, level, pos)) {
            return InteractionResult.PASS;
        }
        return WrenchActions.isWrench(stack) ? WrenchActions.use(level, pos, player) : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
        super.setPlacedBy(level, pos, state, by, itemStack);
        if (!level.isClientSide() && by instanceof Player player && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.setOwner(player.getUUID());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openMachineMenu(level, pos, player);
    }

    /** Opens the GUI of the machine at {@code pos} (chamber parts resolve to their controller). */
    public static InteractionResult openMachineMenu(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide()) {
            MachineBlockEntity machine = MachineBlockEntity.at(level, pos);
            if (machine != null) {
                machine.openMenu(player);
            }
        }
        return InteractionResult.SUCCESS;
    }
}

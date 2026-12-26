package com.koudesuk.photonfluxion.block;

import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.common.Tags;

/**
 * What a wrench does to a Photonfluxion machine. Any item in {@code c:tools/wrench} counts, so other mods'
 * wrenches work here and ours works on their blocks. Chamber parts act on their controller.
 * <ul>
 * <li>use: turn the machine (the collector 90° clockwise, the condenser and releaser clockwise then up and down, the mirror
 * base to the next face);
 * machines that cannot turn open their GUI instead;</li>
 * <li>sneak-use: pick the machine up into the inventory, keeping its data (angles, energy, buffer).</li>
 * </ul>
 */
public final class WrenchActions {
    /** Condenser nozzle and Releaser: the familiar clockwise quarter turns, then straight up and straight down. */
    private static final List<Direction> SIX_WAY_TURNS =
            List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN);

    public static boolean isWrench(ItemStack stack) {
        return stack.is(Tags.Items.TOOLS_WRENCH);
    }

    public static InteractionResult use(Level level, BlockPos clicked, Player player) {
        BlockPos pos = MultiblockPartBlock.resolve(level, clicked);
        BlockState state = level.getBlockState(pos);
        if (player.isSecondaryUseActive()) {
            if (level instanceof ServerLevel server) {
                dismantle(server, pos, state, player);
            }
            return InteractionResult.SUCCESS;
        }
        return turn(level, pos) ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /**
     * Turns the machine at {@code pos} the way a wrench does (also used by the Photon Analyzer). Returns false when
     * it cannot turn; on the client it only answers whether it can.
     */
    public static boolean turn(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockState turned = turned(state);
        if (turned == state) {
            return false;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, turned, Block.UPDATE_ALL);
            // energy sides follow the facing
            level.invalidateCapabilities(pos);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return true;
    }

    /** Whether a wrench can turn this block (the Photon Analyzer offers its Turn button only then). */
    public static boolean canTurn(BlockState state) {
        return turned(state) != state;
    }

    /** The state one wrench turn gives (the same state when it cannot turn); the Photon Analyzer previews it. */
    public static BlockState turned(BlockState state) {
        if (state.getBlock() instanceof AbstractMirrorBlock<?>) {
            Direction[] all = Direction.values();
            return state.setValue(AbstractMirrorBlock.FACING, all[(state.getValue(AbstractMirrorBlock.FACING).ordinal() + 1) % all.length]);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            int next = (SIX_WAY_TURNS.indexOf(state.getValue(BlockStateProperties.FACING)) + 1) % SIX_WAY_TURNS.size();
            return state.setValue(BlockStateProperties.FACING, SIX_WAY_TURNS.get(next));
        }
        return state.rotate(Rotation.CLOCKWISE_90);
    }

    /** Same data copy as vanilla's creative pick-block with data, then removal without drops. */
    private static void dismantle(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        ItemStack stack = new ItemStack(state.getBlock());
        if (stack.isEmpty()) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) {
            try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(blockEntity.problemPath(), Photonfluxion.LOGGER)) {
                TagValueOutput output = TagValueOutput.createWithContext(reporter, level.registryAccess());
                blockEntity.saveCustomOnly(output);
                blockEntity.removeComponentsFromTag(output);
                BlockItem.setBlockEntityData(stack, blockEntity.getType(), output);
                stack.applyComponents(blockEntity.collectComponents());
            }
            // contents now travel with the item: emptied so the removal does not drop them a second time
            if (blockEntity instanceof Clearable clearable) {
                clearable.clearContent();
            }
        }
        // the chamber controller takes its parts with it, without drops
        level.removeBlock(pos, false);
        // The server answers a use right away with the clicked cell, but sends the rest of the change at the end of
        // the tick. Clicked on a chamber part, the client rebuilt the section while the controller (which draws the
        // whole model) was still there, and 26.1 could keep that stale mesh until the camera moved. The controller
        // goes first, so no state the client ever builds has the model without its chamber.
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundBlockUpdatePacket(level, pos));
        }
        level.playSound(null, pos, state.getSoundType().getBreakSound(), SoundSource.BLOCKS, 1.0F, 1.0F);
        player.getInventory().placeItemBackInInventory(stack);
    }

    private WrenchActions() {}
}

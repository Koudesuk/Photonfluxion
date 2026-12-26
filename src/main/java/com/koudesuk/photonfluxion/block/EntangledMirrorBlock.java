package com.koudesuk.photonfluxion.block;

import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.item.EntangledCrystalItem;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Takes in the beam that hits its front and lets it out of the mirror that holds the other crystal of the pair
 * ({@link EntangledMirrorBlockEntity}). Using a crystal on it puts that in; sneak-use with empty hands takes it out again.
 */
public class EntangledMirrorBlock extends AbstractMirrorBlock<EntangledMirrorBlockEntity> {
    public static final MapCodec<EntangledMirrorBlock> CODEC = simpleCodec(EntangledMirrorBlock::new);

    public EntangledMirrorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<EntangledMirrorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<EntangledMirrorBlockEntity> blockEntityType() {
        return ModBlockEntities.ENTANGLED_MIRROR.get();
    }

    /** Without the other mirror it is a wall, so that machines which only pay for a beam that is taken keep their photons. */
    @Override
    protected BeamHit atFront(Level level, BlockPos pos, Vec3 point, Vec3 normal) {
        return level.getBlockEntity(pos) instanceof EntangledMirrorBlockEntity mirror && mirror.isLinked()
                ? BeamHit.receive(point, pos) : BeamHit.block(point, pos);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (EntangledCrystalItem.pairOf(stack) == null || !(level.getBlockEntity(pos) instanceof EntangledMirrorBlockEntity mirror)
                || !mirror.crystal().isEmpty()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide()) {
            mirror.setCrystal(stack.consumeAndReturn(1, player));
            tell(level, pos, player, "crystal_in", mirror.crystal(), SoundEvents.ITEM_FRAME_ADD_ITEM);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive() || !(level.getBlockEntity(pos) instanceof EntangledMirrorBlockEntity mirror)
                || mirror.crystal().isEmpty()) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide()) {
            ItemStack crystal = mirror.crystal();
            mirror.setCrystal(ItemStack.EMPTY);
            tell(level, pos, player, "crystal_out", crystal, SoundEvents.ITEM_FRAME_REMOVE_ITEM);
            player.getInventory().placeItemBackInInventory(crystal);
        }
        return InteractionResult.SUCCESS;
    }

    private static void tell(Level level, BlockPos pos, Player player, String message, ItemStack crystal, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("photonfluxion.message." + message, EntangledCrystalItem.label(crystal)));
    }
}

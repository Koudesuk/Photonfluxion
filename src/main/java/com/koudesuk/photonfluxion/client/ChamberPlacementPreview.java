package com.koudesuk.photonfluxion.client;

import com.koudesuk.photonfluxion.item.CollisionChamberItem;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;

/**
 * While the local player holds a Collision Chamber and aims at a block: the 3x3x3 cube a right-click would place,
 * yellow when it fits, red when something is in the way. The answer comes from the item's own placement checks, so
 * the preview never disagrees with the placement. Drawn with vanilla gizmos, like the wrench's light links.
 */
public final class ChamberPlacementPreview {
    private static final int FITS = 0xFFFFD23C;
    private static final int BLOCKED = 0xFFFF4040;
    private static final int FILL_ALPHA = 0x40000000;
    private static final float LINE_WIDTH = 2.0F;

    public static void emit(ExtractLevelRenderStateEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || player.isSpectator() || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        // the hand a right-click would place from: the main hand first, as vanilla tries it
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof CollisionChamberItem item) {
                BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, hit);
                draw(event, CollisionChamberItem.controller(context), item.fits(context) ? FITS : BLOCKED);
                return;
            }
        }
    }

    private static void draw(ExtractLevelRenderStateEvent event, BlockPos controller, int color) {
        // the whole cube around the controller, slightly inflated against z-fighting with the blocks it touches
        AABB cube = new AABB(controller).inflate(1.002);
        // own scope on the frame's collection, the same way the light links are drawn
        try (Gizmos.TemporaryCollection ignored = event.getLevelRenderer().collectPerFrameGizmos()) {
            Gizmos.cuboid(cube, GizmoStyle.strokeAndFill(color, LINE_WIDTH, (color & 0x00FFFFFF) | FILL_ALPHA));
        }
    }

    private ChamberPlacementPreview() {}
}

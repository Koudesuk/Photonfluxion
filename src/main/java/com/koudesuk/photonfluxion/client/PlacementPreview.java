package com.koudesuk.photonfluxion.client;

import com.koudesuk.photonfluxion.item.MultiblockItem;

import net.minecraft.client.Minecraft;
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
 * While the local player holds a machine larger than one block and aims at a block: the room a right-click would
 * fill, yellow when it fits, red when something is in the way. The answer comes from the item's own placement checks, so
 * the preview never disagrees with the placement. Drawn with vanilla gizmos, like the wrench's light links.
 */
public final class PlacementPreview {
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
            if (stack.getItem() instanceof MultiblockItem item) {
                BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, hit);
                draw(event, item.room(item.controller(context)), item.fits(context) ? FITS : BLOCKED);
                return;
            }
        }
    }

    private static void draw(ExtractLevelRenderStateEvent event, AABB room, int color) {
        // slightly inflated against z-fighting with the blocks it touches
        AABB box = room.inflate(0.002);
        // own scope on the frame's collection, the same way the light links are drawn
        try (Gizmos.TemporaryCollection ignored = event.getLevelRenderer().collectPerFrameGizmos()) {
            Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, LINE_WIDTH, (color & 0x00FFFFFF) | FILL_ALPHA));
        }
    }

    private PlacementPreview() {}
}

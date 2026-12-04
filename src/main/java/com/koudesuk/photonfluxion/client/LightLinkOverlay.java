package com.koudesuk.photonfluxion.client;

import java.util.List;

import com.koudesuk.photonfluxion.item.WrenchItem;
import com.koudesuk.photonfluxion.network.LightLinksPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * While the local player holds a Photonfluxion Wrench: outlines every light source a Photon Collector draws from
 * and links it to those collectors, yellow for one collector, blue when the budget is shared. Drawn with vanilla
 * gizmos marked always-on-top, so lights behind walls show too.
 */
public final class LightLinkOverlay {
    private static final long STALE_TICKS = 40;
    private static final int SINGLE = 0xFFFFD23C;
    private static final int SHARED = 0xFF3C9CFF;
    private static final float LINE_WIDTH = 2.0F;

    private static List<LightLinksPayload.Source> sources = List.of();
    private static long receivedAt;

    public static void handle(LightLinksPayload payload, IPayloadContext context) {
        sources = payload.sources();
        ClientLevel level = Minecraft.getInstance().level;
        receivedAt = level == null ? 0L : level.getGameTime();
    }

    public static void emit(ExtractLevelRenderStateEvent event) {
        ClientLevel level = event.getLevel();
        Player player = Minecraft.getInstance().player;
        if (player == null || !WrenchItem.isHeldBy(player) || level.getGameTime() - receivedAt > STALE_TICKS || sources.isEmpty()) {
            return;
        }
        // own scope on the frame's collection: safe whoever posts the event, drained by this frame's render
        try (Gizmos.TemporaryCollection ignored = event.getLevelRenderer().collectPerFrameGizmos()) {
            for (LightLinksPayload.Source source : sources) {
                int color = source.shared() ? SHARED : SINGLE;
                AABB box = outline(level, source.pos());
                Gizmos.cuboid(box, GizmoStyle.stroke(color)).setAlwaysOnTop();
                Vec3 from = box.getCenter();
                for (BlockPos collector : source.collectors()) {
                    link(from, Vec3.atCenterOf(collector), color);
                }
            }
        }
    }

    /**
     * One link, drawn as pieces at most a block long. A gizmo line hands its whole length to the shader as the vertex
     * normal, which is packed into bytes clamped to [-1, 1] per axis: a long diagonal line arrives with a bent
     * direction, and shader packs that widen lines along it (Iris) lose the line. Pieces no longer than a block keep
     * every axis within range, like the edges of the outlines, so the direction stays exact.
     */
    private static void link(Vec3 from, Vec3 to, int color) {
        int pieces = Mth.ceil(from.distanceTo(to));
        for (int i = 0; i < pieces; i++) {
            Vec3 a = from.lerp(to, (double) i / pieces);
            Vec3 b = from.lerp(to, (double) (i + 1) / pieces);
            Gizmos.line(a, b, color, LINE_WIDTH).setAlwaysOnTop();
        }
    }

    /** The block's own outline (a lantern is drawn as a lantern), slightly inflated against z-fighting. */
    private static AABB outline(ClientLevel level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
        AABB box = shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
        return box.inflate(0.002);
    }

    private LightLinkOverlay() {}
}

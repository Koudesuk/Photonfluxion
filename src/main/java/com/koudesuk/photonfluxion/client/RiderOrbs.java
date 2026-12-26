package com.koudesuk.photonfluxion.client;

import java.util.ArrayList;
import java.util.List;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;
import com.koudesuk.photonfluxion.rider.RidePath;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Riders on a beam as balls of light. The body shrinks into its middle while the ball grows there. Everybody who set off
 * together flies on the same spot: each ball then has the size of one for all of them and its share of the light, so that
 * together they are that one ball, and come apart again on the other platform.
 * <p>
 * The balls are drawn with the beams and not by an entity renderer, because entities are left out wherever the terrain
 * around them is not ready yet, which at this speed is often.
 */
public final class RiderOrbs {
    private record Orb(Vec3 at, float radius, float light) {}

    private static final ContextKey<List<Orb>> ORBS = new ContextKey<>(Photonfluxion.id("rider_orbs"));
    /** Across, in blocks: the ball of one rider, and the largest there is. */
    private static final double SINGLE = 0.3;
    private static final double LARGEST = 1.0;
    /** Rides on the same way that are no more than this many ticks apart set off together. */
    private static final double TOGETHER = 5.0;

    /** Makes the body of a rider as large as there is still some of it, and takes everything else about them away. */
    public static void shrink(Avatar avatar, AvatarRenderState state) {
        if (!(avatar.getVehicle() instanceof PhotonRideEntity ride) || ride.path() == null) {
            return;
        }
        float body = (float) ride.path().body(ride.time(state.partialTick));
        state.scale *= body;
        state.y += state.boundingBoxHeight / 2.0 * (1.0 - body);
        state.nameTag = null;
        state.scoreText = null;
        state.displayFireAnimation = false;
        state.shadowPieces.clear();
    }

    public static void extract(ExtractLevelRenderStateEvent event) {
        float partialTick = event.getCamera().getCameraEntityPartialTicks(event.getDeltaTracker());
        List<PhotonRideEntity> rides = new ArrayList<>();
        for (AbstractClientPlayer player : event.getLevel().players()) {
            if (player.getVehicle() instanceof PhotonRideEntity ride && ride.path() != null) {
                rides.add(ride);
            }
        }
        if (!rides.isEmpty()) {
            event.getRenderState().setRenderData(ORBS, rides.stream()
                    .map(ride -> orb(ride.path(), ride.time(partialTick), ride.riders(), shares(rides, ride))).toList());
        }
    }

    /** Riders this client sees in the ball of that ride: far out it may know of nobody but its own player. */
    private static long shares(List<PhotonRideEntity> rides, PhotonRideEntity ride) {
        return rides.stream().filter(other -> Math.abs(other.time(0.0) - ride.time(0.0)) < TOGETHER
                && other.path().beam().equals(ride.path().beam())).count();
    }

    private static Orb orb(RidePath path, double time, int riders, long shares) {
        double merged = path.onBeam(time);
        double size = Mth.lerp(merged, SINGLE, Math.min(LARGEST, SINGLE * Math.sqrt(riders)));
        double grown = 1.0 - path.body(time);
        return new Orb(path.light(time), (float) (size / 2.0 * grown), (float) Mth.lerp(merged, 1.0, 1.0 / shares));
    }

    public static void submit(SubmitCustomGeometryEvent event) {
        List<Orb> orbs = event.getLevelRenderState().getRenderData(ORBS);
        if (orbs == null) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.lightning(), (pose, buffer) -> {
            for (Orb orb : orbs) {
                Vec3 at = orb.at().subtract(camera);
                // a camera pushed right up to it, in a narrow tunnel, looks through it instead of into the light
                float clear = Mth.clamp((float) (at.length() / Math.max(orb.radius(), 1.0E-3F) - 1.0) / 2.0F, 0.0F, 1.0F);
                if (orb.radius() > 0.0F && clear > 0.0F) {
                    BeamGlow.ball(pose, buffer, BeamGlow.CAMERA, at, orb.radius(), orb.light() * clear);
                }
            }
        });
    }

    private RiderOrbs() {}
}

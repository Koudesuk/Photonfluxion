package com.koudesuk.photonfluxion.client;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.client.sound.RideSound;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * How a ride on a beam looks and sounds to whoever takes it, and where riders are between two ticks. The rider sees their
 * own ball of light ({@link RiderOrbs}) from behind and looks around freely; at the end they are back in the perspective
 * they came with.
 */
public final class RiderView {
    /** How far behind the rider the camera starts, and how close it gets again at the end (blocks). */
    private static final double NEAR = 1.0;
    /** Blocks per second the camera moves away. It gives way to a wall at once, but returns like this, or every wall would make it jump. */
    private static final double PULL_BACK = 6.0;
    /** Blocks it comes closer in every tick before the end. */
    private static final double CLOSE_IN = 0.3;

    private static final Set<PhotonRideEntity> HEARD = Collections.newSetFromMap(new WeakHashMap<>());

    /** The local player's ride, and the perspective to go back to after it; null while they are not on one. */
    private static @Nullable PhotonRideEntity ride;
    private static @Nullable LocalPlayer rider;
    private static CameraType before = CameraType.FIRST_PERSON;
    /** How far behind the rider the camera is, and when that was (seconds). */
    private static double distance;
    private static double placed;

    /** Third person from the first tick of a ride, the player's own perspective again after it. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        goOn(minecraft);
        if (minecraft.player != null && minecraft.player.getVehicle() instanceof PhotonRideEntity now) {
            if (ride == null) {
                start(minecraft);
            } else if (now != ride && now.getId() == ride.getId()) {
                now.goOnFrom(ride);
                HEARD.add(now);
                hideHint(minecraft);
            }
            ride = now;
            rider = minecraft.player;
        } else if (ride != null) {
            // one that went on here is nothing the server would take away
            ride.discard();
            ride = null;
            rider = null;
            show(minecraft, before);
        }
        hear(minecraft);
    }

    /**
     * The server takes the ride away wherever this client has not got the terrain yet, which on a long way is nearly
     * everywhere, but the player is still on it: they go on here until it is sent again, or the server lets them get off.
     */
    private static void goOn(Minecraft minecraft) {
        if (ride == null || !ride.isRemoved() || ride.isOver() || ride.level() != minecraft.level || rider != minecraft.player
                || rider.isPassenger()) {
            return;
        }
        PhotonRideEntity again = ride.again();
        minecraft.level.addEntity(again);
        rider.startRiding(again, true, false);
        HEARD.add(again);
        ride = again;
    }

    private static void start(Minecraft minecraft) {
        before = minecraft.options.getCameraType();
        distance = before.isFirstPerson() ? NEAR : Double.MAX_VALUE;
        placed = seconds();
        show(minecraft, CameraType.THIRD_PERSON_BACK);
        hideHint(minecraft);
    }

    /** Vanilla's hint how to dismount, which does nothing here; it comes every time the server sends the ride. */
    private static void hideHint(Minecraft minecraft) {
        minecraft.gui.setOverlayMessage(Component.empty(), false);
    }

    /** What pressing the perspective key does. */
    private static void show(Minecraft minecraft, CameraType type) {
        minecraft.options.setCameraType(type);
        minecraft.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? minecraft.getCameraEntity() : null);
        minecraft.levelRenderer.needsUpdate();
    }

    /** Every ride is heard once, as it sets off; one that comes into view later is not. */
    private static void hear(Minecraft minecraft) {
        if (minecraft.level == null) {
            return;
        }
        for (AbstractClientPlayer player : minecraft.level.players()) {
            if (player.getVehicle() instanceof PhotonRideEntity other && other.path() != null && HEARD.add(other)
                    && other.time(1.0) < RideSound.TICKS && (ride == null || other == ride)) {
                minecraft.getSoundManager().play(new RideSound(other, other == ride));
            }
        }
    }

    // ---- camera ----------------------------------------------------------------------------------------------------------

    /**
     * Puts every rider exactly where the ride is in this frame. Moving from tick to tick in a straight line would cut the
     * corners at the mirrors. This event comes just before the camera is placed, and so before anybody is drawn.
     */
    public static void placeRiders(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        goOn(minecraft);
        for (AbstractClientPlayer player : minecraft.level.players()) {
            if (player.getVehicle() instanceof PhotonRideEntity other && other.path() != null) {
                player.setPos(other.path().feet(other.time(event.getPartialTick())));
                player.setOldPosAndRot(player.position(), player.yRotO, player.xRotO);
            }
        }
    }

    /** Out of the rider's head at the start of a ride and back into it at the end; vanilla then stops it at walls. */
    public static void placeCamera(CalculateDetachedCameraDistanceEvent event) {
        if (ride == null || ride.path() == null) {
            return;
        }
        double now = seconds();
        distance += PULL_BACK * (now - placed);
        placed = now;
        double most = event.getDistance();
        if (before.isFirstPerson()) {
            most = Math.min(most, NEAR + CLOSE_IN * Math.max(0.0, ride.path().ticks() - ride.time(1.0)));
        }
        distance = Mth.clamp(distance, 0.0, most);
        event.setDistance((float) distance);
    }

    /** After the camera is placed: where a wall really stopped it. */
    public static void cameraPlaced(Camera camera) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ride != null && minecraft.player != null) {
            distance = Math.min(distance, camera.position().distanceTo(minecraft.player.getEyePosition()));
        }
    }

    /** A camera inside a solid block sees nothing, instead of everything behind it. */
    public static void cover(RenderGuiEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ride != null && minecraft.level != null
                && minecraft.level.getBlockState(minecraft.gameRenderer.getMainCamera().blockPosition()).isSolidRender()) {
            event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), 0xFF000000);
        }
    }

    /** A ball of light has no hands. */
    public static void blockHands(InputEvent.InteractionKeyMappingTriggered event) {
        if (ride != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static double seconds() {
        return Util.getNanos() * 1.0E-9;
    }

    private RiderView() {}
}

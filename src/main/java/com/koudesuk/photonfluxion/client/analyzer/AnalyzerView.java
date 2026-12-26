package com.koudesuk.photonfluxion.client.analyzer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Orthographic camera of the Photon Analyzer view, in GUI coordinates. A point {@code p} of the scene (block
 * coordinates relative to the root of its tab) lands at
 * {@code viewport center + pan + zoom * R(p - center)}, Y pointing up, where {@code R} is pitch about X after yaw
 * about Y. The renderer applies the same transform, so picking and drawing always agree.
 */
public final class AnalyzerView {
    public static final float DEFAULT_YAW = 225.0F;
    public static final float DEFAULT_PITCH = 30.0F;
    private static final float MIN_ZOOM = 1.0F;
    private static final float MAX_ZOOM = 160.0F;
    private static final float DEGREES_PER_PIXEL = 0.6F;

    /** Immutable copy handed to the renderer for one frame. */
    public record Camera(float yaw, float pitch, float zoom, float panX, float panY, Vec3 center, double radius) {
        public Quaternionf rotation() {
            return new Quaternionf().rotationX(pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD);
        }
    }

    private int x;
    private int y;
    private int width = 1;
    private int height = 1;
    private float yaw = DEFAULT_YAW;
    private float pitch = DEFAULT_PITCH;
    private float zoom = 16.0F;
    private float panX;
    private float panY;
    private Vec3 center = Vec3.ZERO;
    private double radius = 1.0;

    public void setViewport(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public float zoom() {
        return zoom;
    }

    /** Looks at {@code target} from the default angle, as large as fits; {@code extent} is everything drawn. */
    public void fit(AABB target, AABB extent) {
        center = target.getCenter();
        yaw = DEFAULT_YAW;
        pitch = DEFAULT_PITCH;
        panX = 0.0F;
        panY = 0.0F;
        zoom = Mth.clamp((float) (0.92 * Math.min(width, height) / (2.0 * radiusAround(target))), MIN_ZOOM, MAX_ZOOM);
        setExtent(extent);
    }

    /** New scene extent (keeps the camera where it is); only the depth range depends on it. */
    public void setExtent(AABB extent) {
        radius = radiusAround(extent);
    }

    /** Radius of the sphere around the camera center that holds {@code box}. */
    private double radiusAround(AABB box) {
        double rx = Math.max(Math.abs(box.minX - center.x), Math.abs(box.maxX - center.x));
        double ry = Math.max(Math.abs(box.minY - center.y), Math.abs(box.maxY - center.y));
        double rz = Math.max(Math.abs(box.minZ - center.z), Math.abs(box.maxZ - center.z));
        return Math.max(1.0, Math.sqrt(rx * rx + ry * ry + rz * rz));
    }

    public void rotate(double dx, double dy) {
        yaw = Mth.wrapDegrees(yaw + (float) dx * DEGREES_PER_PIXEL);
        pitch = Mth.clamp(pitch + (float) dy * DEGREES_PER_PIXEL, -90.0F, 90.0F);
    }

    public void pan(double dx, double dy) {
        panX += (float) dx;
        panY += (float) dy;
    }

    /** Zooms by {@code steps} wheel notches, keeping the scene point under the mouse in place. */
    public void zoom(double steps, double mouseX, double mouseY) {
        float old = zoom;
        zoom = Mth.clamp(zoom * (float) Math.pow(1.15, steps), MIN_ZOOM, MAX_ZOOM);
        float factor = zoom / old;
        float mx = (float) (mouseX - centerX());
        float my = (float) (mouseY - centerY());
        panX = mx - (mx - panX) * factor;
        panY = my - (my - panY) * factor;
    }

    public Camera camera() {
        return new Camera(yaw, pitch, zoom, panX, panY, center, radius);
    }

    private float centerX() {
        return x + width / 2.0F;
    }

    private float centerY() {
        return y + height / 2.0F;
    }

    /** GUI position of a scene point: {x, y}. */
    public float[] toScreen(Vec3 point, Quaternionf rotation) {
        Vector3f v = rotation.transform(new Vector3f((float) (point.x - center.x), (float) (point.y - center.y), (float) (point.z - center.z)));
        return new float[] {centerX() + panX + v.x * zoom, centerY() + panY - v.y * zoom};
    }

    /**
     * The scene ray under a GUI position, from far in front of the scene to far behind it: {from, to}. The viewer
     * looks along -Z of the view.
     */
    public Vec3[] ray(double mouseX, double mouseY) {
        float vx = (float) ((mouseX - centerX() - panX) / zoom);
        float vy = (float) -((mouseY - centerY() - panY) / zoom);
        float depth = (float) (radius * 2.0 + 2.0);
        Quaternionf inverse = camera().rotation().conjugate();
        Vector3f near = inverse.transform(new Vector3f(vx, vy, depth));
        Vector3f far = inverse.transform(new Vector3f(vx, vy, -depth));
        return new Vec3[] {center.add(near.x, near.y, near.z), center.add(far.x, far.y, far.z)};
    }
}

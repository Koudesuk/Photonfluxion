package com.koudesuk.photonfluxion.rider;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One rider's way from {@code start} to {@code end} (their feet) along the {@code beam}, for a body {@code height} tall
 * with its eyes at {@code eyes}. In the first half of {@code morph} ticks they turn into a ball of light where they stand,
 * in the second half it glides onto the beam. There it speeds up from nothing to {@code speed} blocks per tick over
 * {@code acceleration} ticks and keeps that speed to the end of the beam, where the same {@code morph} runs backwards.
 * <p>
 * On the beam it is the eyes that are where the light is: the camera then starts from cells the beam goes through, never
 * from inside a wall. Server and clients work all of it out from the same numbers, so a ride needs no position packets.
 */
public record RidePath(Vec3 start, List<Vec3> beam, Vec3 end, double height, double eyes, int morph, int acceleration, double speed) {
    public static final Codec<RidePath> CODEC = RecordCodecBuilder.create(path -> path.group(
            Vec3.CODEC.fieldOf("start").forGetter(RidePath::start),
            Vec3.CODEC.listOf(1, Integer.MAX_VALUE).fieldOf("beam").forGetter(RidePath::beam),
            Vec3.CODEC.fieldOf("end").forGetter(RidePath::end),
            Codec.DOUBLE.fieldOf("height").forGetter(RidePath::height),
            Codec.DOUBLE.fieldOf("eyes").forGetter(RidePath::eyes),
            Codec.INT.fieldOf("morph").forGetter(RidePath::morph),
            Codec.INT.fieldOf("acceleration").forGetter(RidePath::acceleration),
            Codec.DOUBLE.fieldOf("speed").forGetter(RidePath::speed)).apply(path, RidePath::new));
    public static final StreamCodec<ByteBuf, RidePath> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** Length of the line through {@code points}. */
    public static double length(List<Vec3> points) {
        double length = 0.0;
        for (int i = 0; i + 1 < points.size(); i++) {
            length += points.get(i).distanceTo(points.get(i + 1));
        }
        return length;
    }

    // ---- time (ticks) ----------------------------------------------------------------------------------------------------

    /** When the light reaches the end of the beam. */
    public double offBeam() {
        double length = length(beam);
        double speedingUp = speed * acceleration / 2.0;
        return morph + (length < speedingUp ? Math.sqrt(2.0 * length * acceleration / speed) : length / speed + acceleration / 2.0);
    }

    /** When the rider stands on their feet again. */
    public int ticks() {
        return Mth.ceil(offBeam()) + morph;
    }

    /** Blocks travelled along the beam so far. */
    private double travelled(double ticks) {
        double time = ticks - morph;
        return time < acceleration ? speed * time * time / (2.0 * acceleration) : speed * (time - acceleration / 2.0);
    }

    // ---- what is where ---------------------------------------------------------------------------------------------------

    /** How much of the rider's body is there: 1 all of it, 0 nothing but light. */
    public double body(double ticks) {
        return ticks < morph ? 1.0 - smooth(2.0 * ticks / morph) : smooth(2.0 * (ticks - offBeam()) / morph - 1.0);
    }

    /** How far the light has left the platform for the beam: 0 where the rider stands, 1 on the beam. */
    public double onBeam(double ticks) {
        return ticks < morph ? smooth(2.0 * ticks / morph - 1.0) : 1.0 - smooth(2.0 * (ticks - offBeam()) / morph);
    }

    /** The middle of the ball of light. */
    public Vec3 light(double ticks) {
        return fromBody(ticks, height / 2.0);
    }

    /** The rider's feet. */
    public Vec3 feet(double ticks) {
        return fromBody(ticks, eyes).subtract(0.0, eyes, 0.0);
    }

    /** Somewhere between the beam and the point {@code up} blocks above the rider's feet. */
    private Vec3 fromBody(double ticks, double up) {
        Vec3 standing = ticks < offBeam() ? start : end;
        return standing.add(0.0, up, 0.0).lerp(alongBeam(ticks), onBeam(ticks));
    }

    private Vec3 alongBeam(double ticks) {
        double left = ticks < morph ? 0.0 : travelled(ticks);
        for (int i = 0; i + 1 < beam.size(); i++) {
            double leg = beam.get(i).distanceTo(beam.get(i + 1));
            if (left < leg) {
                return beam.get(i).lerp(beam.get(i + 1), left / leg);
            }
            left -= leg;
        }
        return beam.getLast();
    }

    private static double smooth(double progress) {
        double x = Mth.clamp(progress, 0.0, 1.0);
        return x * x * (3.0 - 2.0 * x);
    }
}

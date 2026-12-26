package com.koudesuk.photonfluxion.beam;

import java.util.Locale;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/** How a traced beam path terminated. */
public enum BeamEnd implements StringRepresentable {
    RECEIVED,
    BLOCKED,
    OUT_OF_RANGE,
    UNLOADED,
    TOO_MANY_REFLECTIONS,
    /** Annihilated by a condensed beam it met outside a Collision Chamber ({@link BeamCrossings}). */
    CROSSED;

    public static final Codec<BeamEnd> CODEC = StringRepresentable.fromEnum(BeamEnd::values);
    public static final StreamCodec<ByteBuf, BeamEnd> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(BeamEnd::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), BeamEnd::ordinal);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "photonfluxion.beam_end." + getSerializedName();
    }

    public Component component() {
        return Component.translatable(translationKey());
    }
}

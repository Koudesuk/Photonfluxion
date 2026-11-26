package com.koudesuk.photonfluxion.beam;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** How a traced beam path terminated. */
public enum BeamEnd {
    RECEIVED,
    BLOCKED,
    OUT_OF_RANGE,
    UNLOADED,
    TOO_MANY_REFLECTIONS,
    /** Annihilated by a condensed beam it met outside a Collision Chamber ({@link BeamCrossings}). */
    CROSSED;

    public String translationKey() {
        return "photonfluxion.beam_end." + name().toLowerCase(Locale.ROOT);
    }

    public Component component() {
        return Component.translatable(translationKey());
    }
}

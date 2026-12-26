package com.koudesuk.photonfluxion.machine;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** Unified diagnostic codes shown by GUIs and the Photon Detector (design spec §2.1). */
public enum MachineStatus {
    IDLE,
    COLLECTING,
    NO_LIGHT,
    BUFFER_FULL,
    NO_INPUT,
    FIRING,
    FIRING_POWERED,
    REDSTONE_DISABLED,
    REFLECTING,
    NO_BEAMS,
    WEAK_BEAMS_ONLY,
    NEED_TWO_BEAMS,
    UNALIGNED,
    GENERATING,
    OUTPUT_FULL,
    // Photon Activator (appended: menus sync statuses by ordinal)
    PROCESSING,
    NO_INGREDIENTS,
    RESULTS_FULL,
    NO_ENERGY,
    NO_PHOTONS,
    // Photon Analyzer (appended for the same reason)
    NOT_LINKED,
    CHAMBER_MISSING,
    ANALYZING,
    // Photon Liquefier and Photon Releaser (appended too)
    LIQUEFYING,
    RESTORING,
    TANK_FULL,
    NO_LIQUID,
    NO_RELEASER,
    RELEASERS_FULL,
    RELEASING,
    NO_RECEIVER,
    // Optical Shutter (appended too)
    SHUTTER_CLOSED,
    SHUTTER_OPEN,
    BEAM_PASSING,
    BEAM_TILTED,
    BEAM_OFF_CENTER,
    // Hard Light Projector (appended too)
    PROJECTING,

    // Photon Rider (appended too)
    RIDER_READY,
    RIDER_ARRIVAL,
    NO_OTHER_RIDER,
    NOT_ON_BEAM,
    // Photon Rider Controller (appended too)
    RIDER_NO_WAY,
    NO_PLATFORM,
    // Photon Condenser: lit from afar, through machines that are not loaded (appended too)
    UPSTREAM_ASLEEP,
    // Entangled Mirror (appended too)
    ENTANGLED,
    NO_CRYSTAL,
    NO_TWIN,
    TOO_MANY_TWINS,
    TWIN_ASLEEP,
    TOO_MANY_BEAMS;

    public String translationKey() {
        return "photonfluxion.status." + name().toLowerCase(Locale.ROOT);
    }

    public Component component() {
        return Component.translatable(translationKey());
    }

    public static MachineStatus byId(int id) {
        MachineStatus[] values = values();
        return id >= 0 && id < values.length ? values[id] : IDLE;
    }
}

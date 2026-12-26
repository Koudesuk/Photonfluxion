package com.koudesuk.photonfluxion.machine;

/** Identifies a machine for the shared menu; {@code valueCount} is the number of ints its menu syncs. */
public enum MachineKind {
    COLLECTOR(8),
    CONDENSER(13),
    MIRROR(8),
    CHAMBER(9),
    ACTIVATOR(17),
    /** Photon Analyzer: its own full-screen view, fed by a custom payload; status and link for the Detector. */
    ANALYZER(2),
    // appended: menus and the analyzer send kinds by ordinal
    LIQUEFIER(15),
    RELEASER(8),
    SHUTTER(5),
    PROJECTOR(12),
    RIDER(7),
    /** Its own screen, fed by a custom payload; only the status is a menu value. */
    RIDER_CONTROLLER(1),
    ENTANGLED_MIRROR(14);

    private final int valueCount;

    MachineKind(int valueCount) {
        this.valueCount = valueCount;
    }

    public int valueCount() {
        return valueCount;
    }
}

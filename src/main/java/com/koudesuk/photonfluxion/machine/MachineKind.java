package com.koudesuk.photonfluxion.machine;

/** Identifies a machine for the shared menu; {@code valueCount} is the number of ints its menu syncs. */
public enum MachineKind {
    COLLECTOR(8),
    CONDENSER(13),
    MIRROR(8),
    CHAMBER(9),
    ACTIVATOR(17),
    /** Photon Analyzer: its own full-screen view, fed by a custom payload; status and link for the Detector. */
    ANALYZER(2);

    private final int valueCount;

    MachineKind(int valueCount) {
        this.valueCount = valueCount;
    }

    public int valueCount() {
        return valueCount;
    }
}

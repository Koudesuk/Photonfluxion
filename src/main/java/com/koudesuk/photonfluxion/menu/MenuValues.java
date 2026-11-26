package com.koudesuk.photonfluxion.menu;

/**
 * The ints a machine shows in its screen ({@code MachineBlockEntity#menuValue} layout). A machine's own menu syncs
 * them through data slots; the Photon Analyzer receives the same values in its snapshot, so both screens can share
 * one table of rows per machine.
 */
@FunctionalInterface
public interface MenuValues {
    int value(int index);
}

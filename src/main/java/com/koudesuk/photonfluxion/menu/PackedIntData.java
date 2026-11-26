package com.koudesuk.photonfluxion.menu;

import java.util.function.IntUnaryOperator;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.inventory.ContainerData;

/**
 * Vanilla data slots travel as 16-bit shorts; this exposes {@code count} full ints as {@code 2 * count} slots
 * (high half, low half). The server side reads live values, the client side stores what arrives.
 */
public final class PackedIntData implements ContainerData {
    private final int count;
    private final @Nullable IntUnaryOperator source;
    private final int[] halves;

    private PackedIntData(int count, @Nullable IntUnaryOperator source) {
        this.count = count;
        this.source = source;
        this.halves = new int[count * 2];
    }

    public static PackedIntData server(int count, IntUnaryOperator source) {
        return new PackedIntData(count, source);
    }

    public static PackedIntData client(int count) {
        return new PackedIntData(count, null);
    }

    public int value(int index) {
        if (source != null) {
            return source.applyAsInt(index);
        }
        return (halves[index * 2] & 0xFFFF) << 16 | (halves[index * 2 + 1] & 0xFFFF);
    }

    @Override
    public int get(int slot) {
        int value = value(slot >> 1);
        return (slot & 1) == 0 ? value >>> 16 : value & 0xFFFF;
    }

    @Override
    public void set(int slot, int value) {
        halves[slot] = value;
    }

    @Override
    public int getCount() {
        return count * 2;
    }
}

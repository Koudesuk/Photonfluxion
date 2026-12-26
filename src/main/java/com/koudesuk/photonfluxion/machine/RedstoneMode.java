package com.koudesuk.photonfluxion.machine;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** How a machine reacts to redstone: whether it runs with a signal, without one, or either way. */
public enum RedstoneMode {
    IGNORED,
    ACTIVE_HIGH,
    ACTIVE_LOW;

    public boolean allows(boolean powered) {
        return switch (this) {
            case IGNORED -> true;
            case ACTIVE_HIGH -> powered;
            case ACTIVE_LOW -> !powered;
        };
    }

    public RedstoneMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public String translationKey() {
        return "photonfluxion.redstone." + name().toLowerCase(Locale.ROOT);
    }

    public Component component() {
        return Component.translatable(translationKey());
    }

    public static RedstoneMode byId(int id) {
        RedstoneMode[] values = values();
        return id >= 0 && id < values.length ? values[id] : IGNORED;
    }
}

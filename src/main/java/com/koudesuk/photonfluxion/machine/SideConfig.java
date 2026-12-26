package com.koudesuk.photonfluxion.machine;

import java.util.Arrays;
import java.util.Locale;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Mekanism-style face configuration: per face an item mode and whether it takes FE, plus auto-eject and auto-pull.
 * Faces are stored relative to the machine, so turning it keeps the layout. Left and right are seen from the front,
 * the way the GUI shows them: front in the middle, the other faces around it.
 * <p>
 * One face can be reserved for something else (the Photon Activator's beam input): it never carries items or FE,
 * its buttons do nothing, and older saves that had it set are cleared on load.
 */
public final class SideConfig {
    /** Faces relative to the machine; the ordinal is the index in every array, mask and button id. */
    public enum Face {
        FRONT, BACK, LEFT, RIGHT, TOP, BOTTOM;

        public static final Face[] ALL = values();

        /** Which face of a machine whose front points {@code facing} (horizontal) the world side {@code side} is. */
        public static Face of(Direction facing, Direction side) {
            if (side == Direction.UP) {
                return TOP;
            }
            if (side == Direction.DOWN) {
                return BOTTOM;
            }
            return side == facing ? FRONT
                    : side == facing.getOpposite() ? BACK
                    : side == facing.getClockWise() ? LEFT
                    : RIGHT;
        }

        public Component component() {
            return Component.translatable("photonfluxion.gui.face." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** What pipes may do with the items on a face: put ingredients in, take results out, both, or nothing. */
    public enum ItemMode {
        NONE, INPUT, OUTPUT, BOTH;

        public boolean inputs() {
            return this == INPUT || this == BOTH;
        }

        public boolean outputs() {
            return this == OUTPUT || this == BOTH;
        }

        public ItemMode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public Component component() {
            return Component.translatable("photonfluxion.gui.item_mode." + name().toLowerCase(Locale.ROOT));
        }

        public static ItemMode byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NONE;
        }
    }

    /**
     * Menu buttons: 0-5 cycle the item mode of a face, 6-11 toggle FE on a face, 12 toggles auto-eject, 13 toggles
     * auto-pull, 14 and 15 set the items and the FE of every face to none.
     */
    public static final int BUTTON_ITEMS = 0, BUTTON_ENERGY = 6, BUTTON_AUTO_EJECT = 12, BUTTON_AUTO_PULL = 13,
            BUTTON_CLEAR_ITEMS = 14, BUTTON_CLEAR_ENERGY = 15;

    private static final int BITS = 2;

    private final Face reserved;
    private final ItemMode[] items = new ItemMode[Face.ALL.length];
    private int energy;
    private boolean autoEject;
    private boolean autoPull;

    /** Ingredients in from the top, results out at the bottom, FE on the left and right sides; {@code reserved} stays empty. */
    public SideConfig(Face reserved) {
        this.reserved = reserved;
        reset();
    }

    private void reset() {
        Arrays.fill(items, ItemMode.NONE);
        items[Face.TOP.ordinal()] = ItemMode.INPUT;
        items[Face.BOTTOM.ordinal()] = ItemMode.OUTPUT;
        energy = 1 << Face.LEFT.ordinal() | 1 << Face.RIGHT.ordinal();
        autoEject = false;
        autoPull = false;
        clearReserved();
    }

    private void clearReserved() {
        items[reserved.ordinal()] = ItemMode.NONE;
        energy &= ~(1 << reserved.ordinal());
    }

    public Face reserved() {
        return reserved;
    }

    public ItemMode items(Face face) {
        return items[face.ordinal()];
    }

    public boolean energy(Face face) {
        return (energy & 1 << face.ordinal()) != 0;
    }

    public boolean autoEject() {
        return autoEject;
    }

    public boolean autoPull() {
        return autoPull;
    }

    /** Applies a menu button; returns whether it changed anything (the reserved face's buttons never do). */
    public boolean press(int id) {
        if (id >= BUTTON_ITEMS && id < BUTTON_ITEMS + Face.ALL.length) {
            if (id - BUTTON_ITEMS == reserved.ordinal()) {
                return false;
            }
            items[id - BUTTON_ITEMS] = items[id - BUTTON_ITEMS].next();
            return true;
        }
        if (id >= BUTTON_ENERGY && id < BUTTON_ENERGY + Face.ALL.length) {
            if (id - BUTTON_ENERGY == reserved.ordinal()) {
                return false;
            }
            energy ^= 1 << id - BUTTON_ENERGY;
            return true;
        }
        if (id == BUTTON_AUTO_EJECT) {
            autoEject = !autoEject;
            return true;
        }
        if (id == BUTTON_AUTO_PULL) {
            autoPull = !autoPull;
            return true;
        }
        if (id == BUTTON_CLEAR_ITEMS) {
            boolean changed = packedItems() != 0;
            Arrays.fill(items, ItemMode.NONE);
            return changed;
        }
        if (id == BUTTON_CLEAR_ENERGY) {
            boolean changed = energy != 0;
            energy = 0;
            return changed;
        }
        return false;
    }

    /** Item modes packed {@value #BITS} bits per face, for the menu. */
    public int packedItems() {
        int packed = 0;
        for (Face face : Face.ALL) {
            packed |= items[face.ordinal()].ordinal() << face.ordinal() * BITS;
        }
        return packed;
    }

    public int energyMask() {
        return energy;
    }

    public static ItemMode unpackItems(int packed, Face face) {
        return ItemMode.byId(packed >> face.ordinal() * BITS & (1 << BITS) - 1);
    }

    public static boolean unpackEnergy(int mask, Face face) {
        return (mask & 1 << face.ordinal()) != 0;
    }

    /** Also used for the client update tag: the client answers capability queries too (cable placement checks). */
    public void save(ValueOutput output) {
        output.putInt("item_sides", packedItems());
        output.putInt("energy_sides", energy);
        output.putBoolean("auto_eject", autoEject);
        output.putBoolean("auto_pull", autoPull);
    }

    /** Machines saved before a face configuration existed keep the defaults. */
    public void load(ValueInput input) {
        reset();
        int packed = input.getIntOr("item_sides", packedItems());
        for (Face face : Face.ALL) {
            items[face.ordinal()] = unpackItems(packed, face);
        }
        energy = input.getIntOr("energy_sides", energy) & (1 << Face.ALL.length) - 1;
        autoEject = input.getBooleanOr("auto_eject", false);
        autoPull = input.getBooleanOr("auto_pull", false);
        clearReserved();
    }
}

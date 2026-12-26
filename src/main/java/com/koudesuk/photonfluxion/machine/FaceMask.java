package com.koudesuk.photonfluxion.machine;

import com.koudesuk.photonfluxion.machine.SideConfig.Face;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The faces of a machine that let one thing in, such as FE. All but one can, and do until the player closes them. Faces
 * are relative to the machine, like those of {@link SideConfig}.
 */
public final class FaceMask {
    /** How many menu buttons it answers to: one for each face, which opens or closes it, then {@link #CLEAR}. */
    public static final int BUTTONS = Face.ALL.length + 1;
    /** The button that closes every face. */
    public static final int CLEAR = Face.ALL.length;

    private final int allowed;
    private int open;

    private FaceMask(int allowed) {
        this.allowed = allowed;
        this.open = allowed;
    }

    public static FaceMask allBut(Face never) {
        return new FaceMask((1 << Face.ALL.length) - 1 & ~(1 << never.ordinal()));
    }

    /** Reads one face out of a {@link #mask}, as synced to the menu. */
    public static boolean has(int mask, Face face) {
        return (mask & 1 << face.ordinal()) != 0;
    }

    public boolean has(Face face) {
        return has(open, face);
    }

    public int mask() {
        return open;
    }

    /** Applies one of its {@link #BUTTONS}, numbered from 0; returns whether that changed anything. */
    public boolean press(int button) {
        int before = open;
        if (button == CLEAR) {
            open = 0;
        } else if (button >= 0 && button < CLEAR) {
            open ^= 1 << button & allowed;
        }
        return open != before;
    }

    public void save(ValueOutput output, String key) {
        output.putInt(key, open);
    }

    public void load(ValueInput input, String key) {
        open = input.getIntOr(key, allowed) & allowed;
    }
}

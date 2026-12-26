package com.koudesuk.photonfluxion.machine;

import com.koudesuk.photonfluxion.machine.SideConfig.Face;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Which faces of a Photon Liquefier let in what its mode works on (beams or Liquid Photon), which ones let out what it
 * makes, and whether it pushes liquid out by itself. Faces are relative to the machine, like those of
 * {@link SideConfig}. A face can be both; the top and the bottom never take anything in.
 */
public final class PortConfig {
    /** Menu buttons: 0-5 toggle the input of a face, 6-11 its output, 12 auto-output, 13 and 14 close every input or output. */
    public static final int BUTTON_INPUT = 0, BUTTON_OUTPUT = 6, BUTTON_AUTO_OUTPUT = 12, BUTTON_CLEAR_INPUT = 13, BUTTON_CLEAR_OUTPUT = 14;

    private static final int ALL = (1 << Face.ALL.length) - 1;
    private static final int INPUTS = ALL & ~(bit(Face.TOP) | bit(Face.BOTTOM));

    /** Bit masks by {@link Face} ordinal; everything possible is open until the player closes it. */
    private int inputs = INPUTS;
    private int outputs = ALL;
    private boolean autoOutput;

    private static int bit(Face face) {
        return 1 << face.ordinal();
    }

    /** Whether {@code face} may be made an input at all. */
    public static boolean canInput(Face face) {
        return has(INPUTS, face);
    }

    /** Reads one face out of a mask, as synced to the menu. */
    public static boolean has(int mask, Face face) {
        return (mask & bit(face)) != 0;
    }

    public boolean input(Face face) {
        return has(inputs, face);
    }

    public boolean output(Face face) {
        return has(outputs, face);
    }

    public boolean autoOutput() {
        return autoOutput;
    }

    public int inputMask() {
        return inputs;
    }

    public int outputMask() {
        return outputs;
    }

    /** Applies a menu button; returns whether it changed anything (the inputs of the top and the bottom never do). */
    public boolean press(int id) {
        if (id >= BUTTON_INPUT && id < BUTTON_INPUT + Face.ALL.length) {
            int face = 1 << id - BUTTON_INPUT & INPUTS;
            inputs ^= face;
            return face != 0;
        }
        if (id >= BUTTON_OUTPUT && id < BUTTON_OUTPUT + Face.ALL.length) {
            outputs ^= 1 << id - BUTTON_OUTPUT;
            return true;
        }
        if (id == BUTTON_AUTO_OUTPUT) {
            autoOutput = !autoOutput;
            return true;
        }
        if (id == BUTTON_CLEAR_INPUT) {
            boolean changed = inputs != 0;
            inputs = 0;
            return changed;
        }
        if (id == BUTTON_CLEAR_OUTPUT) {
            boolean changed = outputs != 0;
            outputs = 0;
            return changed;
        }
        return false;
    }

    public void save(ValueOutput output) {
        output.putInt("input_ports", inputs);
        output.putInt("output_ports", outputs);
        output.putBoolean("auto_output", autoOutput);
    }

    public void load(ValueInput input) {
        inputs = input.getIntOr("input_ports", INPUTS) & INPUTS;
        outputs = input.getIntOr("output_ports", ALL) & ALL;
        autoOutput = input.getBooleanOr("auto_output", false);
    }
}

package com.koudesuk.photonfluxion.client.screen;

import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.AUTO_OUTPUT;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.ENERGY;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.ENERGY_CAPACITY;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.ENERGY_USE;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.INPUT_PORTS;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.LIQUID;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.LIQUID_CAPACITY;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.LIQUID_PHOTONS;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.OUTPUT_PORTS;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.RESTORING;
import static com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity.STATUS;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.PortConfig;
import com.koudesuk.photonfluxion.machine.SideConfig.Face;
import com.koudesuk.photonfluxion.menu.MachineMenu;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;

/**
 * Photon Liquefier screen, laid out like the {@link PhotonActivatorScreen} and with its parts: what the machine works on
 * in the middle, the FE gauge beside it, the status rows below and the faces on the right. The mode shows in its button,
 * the heading and the arrow between the photons (left) and the tank (right): cyan towards the tank while liquefying,
 * gold away from it while restoring.
 */
public class PhotonLiquefierScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int WIDTH = 248, HEIGHT = 164;
    private static final int LEFT = 8, RIGHT = 180;
    static final int LOCKED = 0xFF1E2A36;

    private static final int MODE_Y = 24, MODE_WIDTH = 85, BUTTON_HEIGHT = 16;
    private static final int WORK_Y = 46, WORK_HEIGHT = PhotonActivatorScreen.BAR_HEIGHT + 2;
    private static final int PHOTONS_WIDTH = 54, TANK_X = 101, TANK_WIDTH = 62, ENERGY_X = RIGHT - 1 - PhotonActivatorScreen.BAR_WIDTH;
    private static final int ARROW_X = 66, ARROW_WIDTH = 26, ARROW_HEIGHT = 8, ARROW_HEAD = ARROW_HEIGHT / 2 + 1;
    private static final int ROWS_Y = 109, ROW = 12;

    private static final int PANEL_X = 186, PANEL_WIDTH = 58, CROSS_X = 195;
    private static final int INPUT_LABEL_Y = 24, INPUT_Y = 35, OUTPUT_LABEL_Y = 80, OUTPUT_Y = 91, AUTO_Y = 138;

    /** One face button: which face, input or output cross. */
    private record FaceButton(SideButton button, Face face, boolean input) {}

    private final List<FaceButton> faceButtons = new ArrayList<>();
    private final List<ModeButton> modeButtons = new ArrayList<>();
    private Button autoButton;

    public PhotonLiquefierScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    private boolean restoring() {
        return menu.value(RESTORING) == 1;
    }

    /** A mode has the colour of what it takes in. */
    private static int modeColor(boolean restore) {
        return restore ? MachineScreen.LIQUID_FILL : PhotonActivatorScreen.PHOTON_FILL;
    }

    @Override
    protected void init() {
        super.init();
        modeButtons.clear();
        modeButtons.add(modeButton("liquefy", false, LEFT, PhotonLiquefierBlockEntity.BUTTON_LIQUEFY));
        modeButtons.add(modeButton("restore", true, RIGHT - MODE_WIDTH, PhotonLiquefierBlockEntity.BUTTON_RESTORE));
        faceButtons.clear();
        for (Face face : Face.ALL) {
            faceButtons.add(faceButton(face, true, INPUT_Y, PortConfig.BUTTON_INPUT, PortConfig.BUTTON_CLEAR_INPUT));
            faceButtons.add(faceButton(face, false, OUTPUT_Y, PortConfig.BUTTON_OUTPUT, PortConfig.BUTTON_CLEAR_OUTPUT));
        }
        autoButton = addRenderableWidget(RoundedButton.create(autoLabel(), b -> press(PortConfig.BUTTON_AUTO_OUTPUT),
                leftPos + PANEL_X, topPos + AUTO_Y, PANEL_WIDTH, BUTTON_HEIGHT));
    }

    private ModeButton modeButton(String key, boolean restore, int x, int id) {
        return addRenderableWidget((ModeButton) Button.builder(Component.translatable("photonfluxion.gui.button." + key), b -> press(id))
                .bounds(leftPos + x, topPos + MODE_Y, MODE_WIDTH, BUTTON_HEIGHT)
                .build(builder -> new ModeButton(builder, restore, () -> restoring() == restore)));
    }

    /** Nothing goes in through the top or the bottom, so those two are locked (the server ignores them as well). */
    private FaceButton faceButton(Face face, boolean input, int top, int firstId, int clearId) {
        int x = leftPos + CROSS_X + PhotonActivatorScreen.column(face) * PhotonActivatorScreen.CELL_STEP;
        int y = topPos + top + PhotonActivatorScreen.row(face) * PhotonActivatorScreen.CELL_STEP;
        boolean locked = input && !PortConfig.canInput(face);
        int color = input ? PhotonActivatorScreen.INPUT : PhotonActivatorScreen.OUTPUT;
        SideButton button = addRenderableWidget(SideButton.create(b -> press(PhotonActivatorScreen.faceId(face, firstId, clearId)),
                () -> locked ? LOCKED : open(face, input) ? color : PhotonActivatorScreen.NONE,
                x, y, PhotonActivatorScreen.CELL, PhotonActivatorScreen.CELL));
        button.active = !locked;
        return new FaceButton(button, face, input);
    }

    private boolean open(Face face, boolean input) {
        return PortConfig.has(menu.value(input ? INPUT_PORTS : OUTPUT_PORTS), face);
    }

    /** Switched on, the label turns green with a check mark, like the Activator's toggles. */
    private Component autoLabel() {
        Component label = Component.translatable("photonfluxion.gui.button.auto_output");
        return menu.value(AUTO_OUTPUT) == 1
                ? Component.translatable("photonfluxion.gui.button.toggle_on", label).withStyle(ChatFormatting.GREEN)
                : label;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        autoButton.setMessage(autoLabel());
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    // ---- drawing -----------------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, MachineScreen.BORDER);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, MachineScreen.BACKGROUND);
        graphics.fill(x + 6, y + 18, x + imageWidth - 6, y + 19, modeColor(restoring()));
        // face panel separator
        graphics.fill(x + PANEL_X - 4, y + 22, x + PANEL_X - 3, y + imageHeight - 6, MachineScreen.BORDER);
        MachineStatus status = MachineStatus.byId(menu.value(STATUS));
        boolean working = status == MachineStatus.LIQUEFYING || status == MachineStatus.RESTORING;
        extractPhotons(graphics, x + LEFT, y + WORK_Y, working);
        extractArrow(graphics, x + ARROW_X, y + WORK_Y + (WORK_HEIGHT - ARROW_HEIGHT) / 2, working);
        extractTank(graphics, x + TANK_X, y + WORK_Y);
        PhotonActivatorScreen.extractBar(graphics, x + ENERGY_X, y + WORK_Y + 1, menu.value(ENERGY), menu.value(ENERGY_CAPACITY),
                MachineScreen.TANK_FILL, MachineScreen.TANK_SHINE);
    }

    /** Three beams; while working, pulses run along them towards the tank or away from it. */
    private void extractPhotons(GuiGraphicsExtractor graphics, int x, int y, boolean working) {
        graphics.fill(x, y, x + PHOTONS_WIDTH, y + WORK_HEIGHT, MachineScreen.BORDER);
        graphics.fill(x + 1, y + 1, x + PHOTONS_WIDTH - 1, y + WORK_HEIGHT - 1, PhotonActivatorScreen.SLOT_FRAME);
        int length = PHOTONS_WIDTH - 2;
        for (int beam = 0; beam < 3; beam++) {
            int beamY = y + 12 + beam * 15;
            graphics.fill(x + 1, beamY, x + 1 + length, beamY + 2, working ? PhotonActivatorScreen.PHOTON_FILL : MachineScreen.TANK_EMPTY);
            if (working) {
                extractPulse(graphics, x + 1, beamY, length, 2, beam * 23, PhotonActivatorScreen.PHOTON_SHINE);
            }
        }
    }

    /** The Activator's arrow, pointing at what is being made; while working, a pulse runs along it. */
    private void extractArrow(GuiGraphicsExtractor graphics, int x, int y, boolean working) {
        boolean left = restoring();
        int shaft = left ? x + ARROW_HEAD : x;
        int color = working ? modeColor(left) : MachineScreen.TANK_EMPTY;
        graphics.fill(shaft, y + 2, shaft + ARROW_WIDTH, y + ARROW_HEIGHT - 2, color);
        if (working) {
            extractPulse(graphics, shaft, y + 2, ARROW_WIDTH, ARROW_HEIGHT - 4, 0, left ? MachineScreen.LIQUID_SHINE : PhotonActivatorScreen.PHOTON_SHINE);
        }
        for (int i = 0; i < ARROW_HEAD; i++) {
            int column = left ? x + ARROW_HEAD - 1 - i : x + ARROW_WIDTH + i;
            graphics.fill(column, y - 2 + i, column + 1, y + ARROW_HEIGHT + 2 - i, color);
        }
    }

    /** A short piece of light running along a horizontal line, the way the machine is working. */
    private void extractPulse(GuiGraphicsExtractor graphics, int x, int y, int length, int height, int offset, int color) {
        int run = (int) ((Util.getMillis() / 25 + offset) % length);
        int middle = restoring() ? length - run : run;
        graphics.fill(x + Math.max(0, middle - 4), y, x + Math.min(length, middle + 4), y + height, color);
    }

    /** Liquid Photon, drawn like the narrow gauges. */
    private void extractTank(GuiGraphicsExtractor graphics, int x, int y) {
        int right = x + TANK_WIDTH - 1;
        int bottom = y + WORK_HEIGHT - 1;
        int height = WORK_HEIGHT - 2;
        graphics.fill(x, y, right + 1, bottom + 1, MachineScreen.BORDER);
        graphics.fill(x + 1, y + 1, right, bottom, MachineScreen.TANK_EMPTY);
        int filled = (int) Math.round(height * Math.clamp((double) menu.value(LIQUID) / Math.max(1, menu.value(LIQUID_CAPACITY)), 0.0, 1.0));
        if (filled > 0) {
            graphics.fill(x + 1, bottom - filled, right, bottom, MachineScreen.LIQUID_FILL);
            graphics.fill(x + 2, bottom - filled, x + 4, bottom, MachineScreen.LIQUID_SHINE);
        }
        for (int quarter = 1; quarter < 4; quarter++) {
            int markY = bottom - height * quarter / 4;
            graphics.fill(right - 8, markY, right, markY + 1, MachineScreen.BORDER);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, LEFT, 7, modeColor(restoring()), false);
        int y = ROWS_Y;
        for (MachineScreen.Row row : MachineScreen.rows(MachineKind.LIQUEFIER)) {
            if (!shown(row.label())) {
                continue;
            }
            Component value = row.value().apply(menu);
            graphics.text(font, Component.translatable("photonfluxion.gui." + row.label()), LEFT, y, MachineScreen.LABEL, false);
            graphics.text(font, value, RIGHT - font.width(value), y, MachineScreen.VALUE, false);
            y += ROW;
        }
        graphics.text(font, Component.translatable("photonfluxion.gui.input"), PANEL_X, INPUT_LABEL_Y, MachineScreen.LABEL, false);
        graphics.text(font, Component.translatable("photonfluxion.gui.output"), PANEL_X, OUTPUT_LABEL_Y, MachineScreen.LABEL, false);
    }

    /** The buttons already say the mode; beams only matter while liquefying, Releasers only while restoring. */
    private boolean shown(String row) {
        return switch (row) {
            case "mode" -> false;
            case "input" -> !restoring();
            case "releasers" -> restoring();
            default -> true;
        };
    }

    // ---- tooltips ----------------------------------------------------------------------------------------------------

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        List<Component> lines = hoveredLines(mouseX, mouseY);
        if (!lines.isEmpty()) {
            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
        }
    }

    private List<Component> hoveredLines(int mouseX, int mouseY) {
        for (ModeButton button : modeButtons) {
            if (button.isHovered()) {
                return List.of(PhotonLiquefierBlockEntity.modeComponent(button.restore), gray("photonfluxion.gui.mode_hint"));
            }
        }
        for (FaceButton face : faceButtons) {
            if (face.button().isHovered()) {
                return faceTooltip(face.face(), face.input());
            }
        }
        if (autoButton != null && autoButton.isHovered()) {
            return List.of(Component.translatable("photonfluxion.gui.port.auto_output", onOff(menu.value(AUTO_OUTPUT) == 1)),
                    gray("photonfluxion.gui.port.auto_output_hint"));
        }
        if (isHovering(TANK_X, WORK_Y, TANK_WIDTH, WORK_HEIGHT, mouseX, mouseY)) {
            return List.of(Component.translatable("photonfluxion.gui.liquid").withStyle(ChatFormatting.AQUA),
                    MachineScreen.unit("mb_stored", menu.value(LIQUID), menu.value(LIQUID_CAPACITY)),
                    gray("photonfluxion.gui.tank.percent", String.format(Locale.ROOT, "%.1f", 100.0 * menu.value(LIQUID) / Math.max(1, menu.value(LIQUID_CAPACITY)))),
                    gray("photonfluxion.gui.tank.liquid_photons", menu.value(LIQUID_PHOTONS)));
        }
        if (isHovering(ENERGY_X - 1, WORK_Y, PhotonActivatorScreen.BAR_WIDTH + 2, WORK_HEIGHT, mouseX, mouseY)) {
            return List.of(Component.translatable("photonfluxion.gui.energy").withStyle(ChatFormatting.AQUA),
                    MachineScreen.unit("fe_stored", menu.value(ENERGY), menu.value(ENERGY_CAPACITY)),
                    gray("photonfluxion.gui.tank.liquefier_use", menu.value(ENERGY_USE)));
        }
        return List.of();
    }

    /** Says what the face does in the current mode, not just that it is open. */
    private List<Component> faceTooltip(Face face, boolean input) {
        Component name = face == Face.FRONT ? Component.translatable("photonfluxion.gui.port.front") : face.component();
        if (input && !PortConfig.canInput(face)) {
            return List.of(Component.translatable("photonfluxion.gui.port.input_locked", name));
        }
        String use = input ? restoring() ? "input_liquid" : "input_beams" : restoring() ? "output_photons" : "output_liquid";
        return List.of(Component.translatable("photonfluxion.gui.port." + (input ? "input" : "output"), name, onOff(open(face, input))),
                gray("photonfluxion.gui.port." + use), gray("photonfluxion.gui.side.click"));
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "options.on" : "options.off");
    }

    private static Component gray(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.GRAY);
    }

    /** Half of the mode switch: a {@link RoundedButton} filled with the colour of its mode while that is on. */
    private static final class ModeButton extends RoundedButton {
        private final boolean restore;
        private final BooleanSupplier selected;

        private ModeButton(Builder builder, boolean restore, BooleanSupplier selected) {
            super(builder);
            this.restore = restore;
            this.selected = selected;
        }

        @Override
        protected void extractInside(GuiGraphicsExtractor graphics) {
            if (selected.getAsBoolean()) {
                graphics.fill(getX() + 3, getY() + 3, getX() + getWidth() - 3, getY() + getHeight() - 2, ARGB.scaleRGB(modeColor(restore), 0.6F));
            }
        }
    }
}

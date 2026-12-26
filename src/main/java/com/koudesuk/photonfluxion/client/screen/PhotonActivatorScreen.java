package com.koudesuk.photonfluxion.client.screen;

import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.AUTO_EJECT;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.AUTO_PULL;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.BATCH;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.BEAM;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.BEAM_STATE;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.COST;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.ENERGY;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.ENERGY_CAPACITY;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.ENERGY_SIDES;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.ENERGY_USE;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.ITEM_SIDES;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.MIN_BEAM;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.PHOTONS;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.PHOTON_CAPACITY;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.PROGRESS;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.RATE;
import static com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity.STATUS;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.SideConfig;
import com.koudesuk.photonfluxion.machine.SideConfig.Face;
import com.koudesuk.photonfluxion.machine.SideConfig.ItemMode;
import com.koudesuk.photonfluxion.menu.PhotonActivatorMenu;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Photon Activator screen, drawn like {@link MachineScreen} with its palette: ingredients, progress arrow,
 * results, photon buffer and FE tank, three status rows, the inventory, and on the right the face configuration
 * (Mekanism style): an item cross and an FE cross with the front in the middle, plus the auto-eject toggle.
 */
public class PhotonActivatorScreen extends AbstractContainerScreen<PhotonActivatorMenu> {
    private static final int WIDTH = 236;
    private static final int HEIGHT = 210;
    static final int SLOT_FRAME = 0xFF0F2236;
    static final int PHOTON_FILL = 0xFF4AE8F2;
    static final int PHOTON_SHINE = 0xFFC5FFFF;

    private static final int ARROW_X = 66, ARROW_Y = 47, ARROW_WIDTH = 26, ARROW_HEIGHT = 8;
    private static final int BAR_Y = PhotonActivatorMenu.SLOTS_Y;
    static final int BAR_HEIGHT = 54, BAR_WIDTH = 8;
    private static final int PHOTON_X = 160, ENERGY_X = 172;
    private static final int ROWS_Y = 86, ROW = 10, VALUE_RIGHT = 180;

    private static final int PANEL_X = 190;
    static final int CELL = 12, CELL_STEP = 14;
    private static final int ITEMS_LABEL_Y = 24, ITEMS_Y = 35, ENERGY_LABEL_Y = 80, ENERGY_Y = 91, EJECT_Y = 138, PULL_Y = 156;
    /** Same height as the rounded buttons of the other machine screens. */
    private static final int TOGGLE_WIDTH = 3 * CELL_STEP + 6, TOGGLE_HEIGHT = 16;

    static final int NONE = 0xFF3A4048, INPUT = 0xFFD04545, OUTPUT = 0xFF3F72D8;
    private static final int BOTH = 0xFF9A4FD0;
    private static final int ENERGY_ON = MachineScreen.TANK_FILL;
    /** The beam face, in both crosses: locked, in the beam's color. */
    private static final int BEAM_COLOR = PHOTON_FILL;

    /** One face button: which face, item or FE cross, where. */
    private record FaceButton(SideButton button, Face face, boolean energy) {}

    private final List<FaceButton> faceButtons = new ArrayList<>();
    private Button ejectButton;
    private Button pullButton;

    public PhotonActivatorScreen(PhotonActivatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.inventoryLabelX = PhotonActivatorMenu.INVENTORY_X;
        this.inventoryLabelY = PhotonActivatorMenu.INVENTORY_Y - 11;
    }

    /** Cross layout as Mekanism draws it: top above the front, left and right beside it, bottom below, back bottom-right. */
    static int column(Face face) {
        return switch (face) {
            case LEFT -> 0;
            case FRONT, TOP, BOTTOM -> 1;
            case RIGHT, BACK -> 2;
        };
    }

    static int row(Face face) {
        return switch (face) {
            case TOP -> 0;
            case LEFT, FRONT, RIGHT -> 1;
            case BOTTOM, BACK -> 2;
        };
    }

    @Override
    protected void init() {
        super.init();
        faceButtons.clear();
        for (Face face : Face.ALL) {
            faceButtons.add(faceButton(face, false, ITEMS_Y, SideConfig.BUTTON_ITEMS, SideConfig.BUTTON_CLEAR_ITEMS));
            faceButtons.add(faceButton(face, true, ENERGY_Y, SideConfig.BUTTON_ENERGY, SideConfig.BUTTON_CLEAR_ENERGY));
        }
        ejectButton = addRenderableWidget(RoundedButton.create(toggleLabel("auto_eject", AUTO_EJECT),
                b -> press(SideConfig.BUTTON_AUTO_EJECT), leftPos + PANEL_X - 4, topPos + EJECT_Y, TOGGLE_WIDTH, TOGGLE_HEIGHT));
        pullButton = addRenderableWidget(RoundedButton.create(toggleLabel("auto_pull", AUTO_PULL),
                b -> press(SideConfig.BUTTON_AUTO_PULL), leftPos + PANEL_X - 4, topPos + PULL_Y, TOGGLE_WIDTH, TOGGLE_HEIGHT));
    }

    /** The toggles follow the synced values: switched on, the label turns green with a check mark. */
    @Override
    protected void containerTick() {
        super.containerTick();
        ejectButton.setMessage(toggleLabel("auto_eject", AUTO_EJECT));
        pullButton.setMessage(toggleLabel("auto_pull", AUTO_PULL));
    }

    private Component toggleLabel(String key, int value) {
        Component label = Component.translatable("photonfluxion.gui.button." + key);
        return menu.value(value) == 1
                ? Component.translatable("photonfluxion.gui.button.toggle_on", label).withStyle(ChatFormatting.GREEN)
                : label;
    }

    /** The beam face takes neither items nor FE, so its buttons are locked (the server ignores them as well). */
    private FaceButton faceButton(Face face, boolean energy, int top, int firstId, int clearId) {
        int x = leftPos + PANEL_X + column(face) * CELL_STEP;
        int y = topPos + top + row(face) * CELL_STEP;
        boolean beam = face == PhotonActivatorBlockEntity.BEAM_FACE;
        SideButton button = addRenderableWidget(SideButton.create(b -> press(faceId(face, firstId, clearId)),
                () -> beam ? BEAM_COLOR : energy ? energyColor(face) : itemColor(face), x, y, CELL, CELL));
        button.active = !beam;
        return new FaceButton(button, face, energy);
    }

    static int faceId(Face face, int firstId, int clearId) {
        return face == Face.FRONT && Minecraft.getInstance().hasShiftDown() ? clearId : firstId + face.ordinal();
    }

    private int itemColor(Face face) {
        return switch (SideConfig.unpackItems(menu.value(ITEM_SIDES), face)) {
            case NONE -> NONE;
            case INPUT -> INPUT;
            case OUTPUT -> OUTPUT;
            case BOTH -> BOTH;
        };
    }

    private int energyColor(Face face) {
        return SideConfig.unpackEnergy(menu.value(ENERGY_SIDES), face) ? ENERGY_ON : NONE;
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, MachineScreen.BORDER);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, MachineScreen.BACKGROUND);
        graphics.fill(x + 6, y + 18, x + imageWidth - 6, y + 19, MachineScreen.ACCENT);
        // face panel separator
        graphics.fill(x + PANEL_X - 8, y + 22, x + PANEL_X - 7, y + imageHeight - 6, MachineScreen.BORDER);
        for (Slot slot : menu.slots) {
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, MachineScreen.BORDER);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, SLOT_FRAME);
        }
        extractArrow(graphics, x + ARROW_X, y + ARROW_Y);
        extractBar(graphics, x + PHOTON_X, y + BAR_Y, menu.value(PHOTONS), menu.value(PHOTON_CAPACITY), PHOTON_FILL, PHOTON_SHINE);
        extractBar(graphics, x + ENERGY_X, y + BAR_Y, menu.value(ENERGY), menu.value(ENERGY_CAPACITY),
                MachineScreen.TANK_FILL, MachineScreen.TANK_SHINE);
    }

    /** Progress arrow: a shaft filling left to right, and a head that lights up when the batch is done. */
    private void extractArrow(GuiGraphicsExtractor graphics, int x, int y) {
        int cost = Math.max(1, menu.value(COST));
        int filled = (int) Math.round((double) ARROW_WIDTH * Math.clamp(menu.value(PROGRESS), 0, cost) / cost);
        graphics.fill(x, y + 2, x + ARROW_WIDTH, y + ARROW_HEIGHT - 2, MachineScreen.TANK_EMPTY);
        if (filled > 0) {
            graphics.fill(x, y + 2, x + filled, y + ARROW_HEIGHT - 2, PHOTON_FILL);
        }
        int head = filled >= ARROW_WIDTH ? PHOTON_FILL : MachineScreen.TANK_EMPTY;
        for (int i = 0; i < ARROW_HEIGHT / 2 + 1; i++) {
            graphics.fill(x + ARROW_WIDTH + i, y - 2 + i, x + ARROW_WIDTH + i + 1, y + ARROW_HEIGHT + 2 - i, head);
        }
    }

    /** Vertical gauge like the machine screen's tank, with quarter marks. */
    static void extractBar(GuiGraphicsExtractor graphics, int x0, int y0, int amount, int capacity, int fill, int shine) {
        int x1 = x0 + BAR_WIDTH;
        int y1 = y0 + BAR_HEIGHT;
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, MachineScreen.BORDER);
        graphics.fill(x0, y0, x1, y1, MachineScreen.TANK_EMPTY);
        int filled = capacity <= 0 ? 0 : (int) Math.round((double) BAR_HEIGHT * Math.clamp(amount, 0, capacity) / capacity);
        if (filled > 0) {
            graphics.fill(x0, y1 - filled, x1, y1, fill);
            graphics.fill(x0 + 1, y1 - filled, x0 + 2, y1, shine);
        }
        for (int quarter = 1; quarter < 4; quarter++) {
            int markY = y1 - BAR_HEIGHT * quarter / 4;
            graphics.fill(x1 - 3, markY, x1, markY + 1, MachineScreen.BORDER);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, 8, 7, MachineScreen.ACCENT, false);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MachineScreen.LABEL, false);
        infoRow(graphics, 0, "status", MachineStatus.byId(menu.value(STATUS)).component());
        infoRow(graphics, 1, "beam", PhotonActivatorBlockEntity.beamComponent(menu.value(BEAM_STATE), menu.value(BEAM), menu.value(MIN_BEAM)));
        int rate = menu.value(RATE);
        infoRow(graphics, 2, "operation", rate > 0
                ? Component.translatable("photonfluxion.gui.value.operation",
                        PhotonActivatorBlockEntity.operationSeconds(menu.value(COST), rate), menu.value(BATCH))
                : Component.translatable("photonfluxion.gui.value.none"));
        graphics.text(font, Component.translatable("photonfluxion.gui.side.items_title"), PANEL_X - 4, ITEMS_LABEL_Y, MachineScreen.LABEL, false);
        graphics.text(font, Component.translatable("photonfluxion.gui.side.energy_title"), PANEL_X - 4, ENERGY_LABEL_Y, MachineScreen.LABEL, false);
    }

    private void infoRow(GuiGraphicsExtractor graphics, int index, String label, Component value) {
        int y = ROWS_Y + index * ROW;
        graphics.text(font, Component.translatable("photonfluxion.gui." + label), 8, y, MachineScreen.LABEL, false);
        graphics.text(font, value, VALUE_RIGHT - font.width(value), y, MachineScreen.VALUE, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        List<Component> lines = hoveredLines(mouseX, mouseY);
        if (!lines.isEmpty()) {
            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
        }
    }

    private List<Component> hoveredLines(int mouseX, int mouseY) {
        for (FaceButton face : faceButtons) {
            if (face.button().isHovered()) {
                return faceTooltip(face);
            }
        }
        if (ejectButton != null && ejectButton.isHovered()) {
            return List.of(Component.translatable("photonfluxion.gui.side.auto_eject", onOff(menu.value(AUTO_EJECT))),
                    gray("photonfluxion.gui.side.auto_eject_hint"));
        }
        if (pullButton != null && pullButton.isHovered()) {
            return List.of(Component.translatable("photonfluxion.gui.side.auto_pull", onOff(menu.value(AUTO_PULL))),
                    gray("photonfluxion.gui.side.auto_pull_hint"));
        }
        if (isHovering(ARROW_X, ARROW_Y - 2, ARROW_WIDTH + ARROW_HEIGHT / 2 + 1, ARROW_HEIGHT + 4, mouseX, mouseY)) {
            int cost = Math.max(1, menu.value(COST));
            return List.of(Component.translatable("photonfluxion.gui.progress"),
                    gray("photonfluxion.gui.unit.photons_stored", menu.value(PROGRESS), cost),
                    gray("photonfluxion.gui.tank.percent", String.format(Locale.ROOT, "%.1f", 100.0 * menu.value(PROGRESS) / cost)));
        }
        if (isHovering(PHOTON_X - 1, BAR_Y - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2, mouseX, mouseY)) {
            return List.of(Component.translatable("photonfluxion.gui.photon_buffer").withStyle(ChatFormatting.AQUA),
                    Component.translatable("photonfluxion.gui.unit.photons_stored", menu.value(PHOTONS), menu.value(PHOTON_CAPACITY)),
                    gray("photonfluxion.gui.tank.activator_buffer", menu.value(MIN_BEAM)));
        }
        if (isHovering(ENERGY_X - 1, BAR_Y - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2, mouseX, mouseY)) {
            return List.of(Component.translatable("photonfluxion.gui.energy").withStyle(ChatFormatting.AQUA),
                    Component.translatable("photonfluxion.gui.unit.fe_stored", menu.value(ENERGY), menu.value(ENERGY_CAPACITY)),
                    gray("photonfluxion.gui.tank.activator_use", menu.value(ENERGY_USE)));
        }
        return List.of();
    }

    private List<Component> faceTooltip(FaceButton face) {
        if (face.face() == PhotonActivatorBlockEntity.BEAM_FACE) {
            return List.of(Component.translatable("photonfluxion.gui.side.beam", face.face().component()),
                    gray("photonfluxion.gui.side.beam_locked"));
        }
        List<Component> lines = new ArrayList<>();
        if (face.energy()) {
            boolean on = SideConfig.unpackEnergy(menu.value(ENERGY_SIDES), face.face());
            lines.add(Component.translatable("photonfluxion.gui.side.energy", face.face().component(),
                    Component.translatable(on ? "photonfluxion.gui.side.energy_on" : "photonfluxion.gui.side.energy_off")));
        } else {
            ItemMode mode = SideConfig.unpackItems(menu.value(ITEM_SIDES), face.face());
            lines.add(Component.translatable("photonfluxion.gui.side.items", face.face().component(), mode.component()));
        }
        lines.add(gray("photonfluxion.gui.side.click"));
        return lines;
    }

    private static Component onOff(int value) {
        return Component.translatable(value == 1 ? "options.on" : "options.off");
    }

    private static Component gray(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.GRAY);
    }
}

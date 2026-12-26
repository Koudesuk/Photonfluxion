package com.koudesuk.photonfluxion.client.screen;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.network.RiderArrangePayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload.Station;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Puts the stations of the {@link RiderControllerScreen} in any order, by dragging them or with the arrows at their ends. The
 * order holds for every controller of the level, so the station it is opened at is in the list as well. Every move goes to the
 * server at once. Closing it leads back to the controller's screen.
 */
class StationOrderScreen extends StationListScreen {
    private static final int HINT_Y = 23, LIST_Y = 34, VISIBLE = 11;
    private static final int BUTTON_Y = LIST_Y + listHeight(VISIBLE) + 3, BUTTON_HEIGHT = 16, BUTTON_WIDTH = (RIGHT - LEFT - 4) / 2;
    private static final int HEIGHT = BUTTON_Y + BUTTON_HEIGHT + 8;
    /** The field of an arrow; there are two of them, up and down, at the end of every entry. */
    private static final int ARROW = 11;
    private static final int ARROW_OFF = 0xFF35516B;

    private final RiderControllerScreen parent;
    private List<Station> stations = List.of();
    /** The station in the player's hand. */
    private @Nullable Station dragged;
    private double dragY;
    private boolean moved;

    StationOrderScreen(RiderControllerScreen parent, Inventory inventory) {
        super(parent.getMenu(), inventory, Component.translatable("photonfluxion.gui.sort_stations"), HEIGHT, LIST_Y, VISIBLE);
        this.parent = parent;
        show(parent.shown());
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(RoundedButton.create(Component.translatable("photonfluxion.gui.button.nearest_first"),
                b -> ClientPacketDistributor.sendToServer(new RiderArrangePayload(menu.containerId, List.of())),
                leftPos + LEFT, topPos + BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT));
        addRenderableWidget(RoundedButton.create(CommonComponents.GUI_DONE, b -> onClose(),
                leftPos + RIGHT - BUTTON_WIDTH, topPos + BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT));
    }

    @Override
    void accept(RiderStationsPayload payload) {
        parent.accept(payload);
        if (dragged == null) {
            show(payload);
        }
    }

    /** The stations with this one among them, but not a destination that no beams lead to. */
    private void show(@Nullable RiderStationsPayload payload) {
        List<Station> shown = new ArrayList<>();
        if (payload != null) {
            shown.addAll(payload.stations());
            payload.here().ifPresent(here -> shown.add(Math.min(here.place(), shown.size()), new Station(here.pos(), payload.name(), 0)));
            shown.removeIf(station -> station.distance() == RiderStationsPayload.OUT_OF_REACH);
        }
        stations = shown;
        scroll(scroll());
    }

    @Override
    public void onClose() {
        drop();
        minecraft.setScreen(parent);
    }

    // ---- moving ----------------------------------------------------------------------------------------------------------

    private boolean move(int from, int to) {
        if (from < 0 || from == to || to < 0 || to >= stations.size()) {
            return false;
        }
        stations.add(to, stations.remove(from));
        return true;
    }

    private void send() {
        List<BlockPos> order = stations.stream().map(Station::pos).toList();
        ClientPacketDistributor.sendToServer(new RiderArrangePayload(menu.containerId, order));
    }

    /** The dragged station goes to the row under the mouse, or to the closest one in view. */
    private void drag() {
        int row = Mth.clamp(rowAt(dragY), 0, visible() - 1);
        moved |= move(stations.indexOf(dragged), Math.min(scroll() + row, stations.size() - 1));
    }

    /** Lets go of the dragged station. What came from the server in the meantime was left out of the list. */
    private void drop() {
        if (dragged == null) {
            return;
        }
        dragged = null;
        if (moved) {
            send();
        } else {
            show(parent.shown());
        }
    }

    /** -1 on the up arrow of an entry, 1 on the down arrow, else 0. */
    private int arrowAt(double mouseX) {
        double fromRight = leftPos + entryRight() - mouseX;
        return fromRight <= 0.0 || fromRight > 2 * ARROW ? 0 : fromRight <= ARROW ? 1 : -1;
    }

    // ---- input -----------------------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int entry = entryAt(event.x(), event.y());
        if (entry < 0 || event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        int arrow = arrowAt(event.x());
        if (arrow == 0) {
            dragged = stations.get(entry);
            dragY = event.y();
            moved = false;
        } else if (move(entry, entry + arrow)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            send();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragged == null) {
            return super.mouseDragged(event, dx, dy);
        }
        dragY = event.y();
        drag();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragged == null) {
            return super.mouseReleased(event);
        }
        drop();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        boolean scrolled = super.mouseScrolled(x, y, scrollX, scrollY);
        if (dragged != null) {
            drag();
        }
        return scrolled;
    }

    /** Held above or below the list, a station pulls the list along. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (dragged != null) {
            int row = rowAt(dragY);
            scroll(scroll() + (row < 0 ? -1 : row >= visible() ? 1 : 0));
            drag();
        }
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------------

    @Override
    int entries() {
        return stations.size();
    }

    @Override
    @Nullable Station station(int entry) {
        return dragged != null || entry < 0 ? null : stations.get(entry);
    }

    @Override
    int background(int entry, boolean hovered) {
        return stations.get(entry) == dragged ? CHOSEN : hovered && dragged == null ? HOVERED : 0;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(font, Component.translatable("photonfluxion.gui.sort_stations.hint"), LEFT, HINT_Y, MachineScreen.LABEL, false);
        int entry = dragged == null ? entryAt(mouseX, mouseY) : -1;
        int arrow = entry < 0 ? 0 : arrowAt(mouseX);
        for (int row = 0; row < visible() && scroll() + row < entries(); row++) {
            int at = scroll() + row;
            int y = LIST_Y + 1 + row * ENTRY;
            extractArrow(graphics, entryRight() - 2 * ARROW, y, -1, at > 0, at == entry && arrow < 0);
            extractArrow(graphics, entryRight() - ARROW, y, 1, at < entries() - 1, at == entry && arrow > 0);
        }
    }

    /** A triangle of four rows, in the middle of its field. */
    private static void extractArrow(GuiGraphicsExtractor graphics, int x, int y, int direction, boolean usable, boolean hovered) {
        int color = !usable ? ARROW_OFF : hovered ? MachineScreen.ACCENT : MachineScreen.LABEL;
        int middle = x + ARROW / 2;
        for (int i = 0; i < 4; i++) {
            int line = y + 4 + (direction < 0 ? i : 3 - i);
            graphics.fill(middle - i, line, middle + i + 1, line + 1, color);
        }
    }

    @Override
    void extractEntry(GuiGraphicsExtractor graphics, int entry, int end, int y) {
        Station station = stations.get(entry);
        boolean here = station.distance() == 0;
        Component distance = here ? Component.translatable("photonfluxion.gui.this_station") : distance(station);
        String number = Integer.toString(entry + 1);
        int numbers = font.width(Integer.toString(entries()));
        int left = LEFT + 4 + numbers + 5;
        int right = end - 2 * ARROW - 4 - font.width(distance);
        String label = PhotonRiderBlockEntity.label(station.name(), station.pos()).getString();
        graphics.text(font, number, LEFT + 4 + numbers - font.width(number), y, MachineScreen.LABEL, false);
        graphics.text(font, fitted(label, right - 6 - left), left, y, here || station == dragged ? MachineScreen.ACCENT : MachineScreen.VALUE, false);
        graphics.text(font, distance, right, y, MachineScreen.LABEL, false);
    }
}

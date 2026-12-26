package com.koudesuk.photonfluxion.client.screen;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.menu.RiderControllerMenu;
import com.koudesuk.photonfluxion.network.RiderOrderPayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload.Station;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Photon Rider Controller screen: the station's name, every station its beams lead to with the distance, the status and the
 * button that sends everybody off. What is picked and typed goes to the server at once; the server answers with a new
 * {@link RiderStationsPayload}. The stations are put in another order in the {@link StationOrderScreen}.
 */
public class RiderControllerScreen extends StationListScreen {
    private static final int NAME_X = 66, NAME_Y = 23, NAME_HEIGHT = 14;
    private static final int SORT_Y = 39, SORT_WIDTH = 48, SORT_HEIGHT = 13;
    private static final int HEADING_Y = 43, LIST_Y = 54, VISIBLE = 7;
    private static final int STATUS_Y = LIST_Y + listHeight(VISIBLE) + 6, RIDERS_Y = STATUS_Y + 12, DEPART_Y = RIDERS_Y + 13, DEPART_HEIGHT = 16;
    private static final int HEIGHT = DEPART_Y + DEPART_HEIGHT + 8;
    private static final int UNREACHABLE = 0xFFE06C6C;

    private final Inventory inventory;

    private @Nullable RiderStationsPayload shown;
    private @Nullable EditBox name;
    private @Nullable Button depart;
    private @Nullable Button sort;

    public RiderControllerScreen(RiderControllerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HEIGHT, LIST_Y, VISIBLE);
        this.inventory = inventory;
    }

    /** The stations from the server, for this screen or the one that sorts them. */
    public static void handle(RiderStationsPayload payload, IPayloadContext context) {
        if (Minecraft.getInstance().screen instanceof StationListScreen screen && screen.getMenu().containerId == payload.containerId()) {
            screen.accept(payload);
        }
    }

    /** What the server last said. */
    @Nullable RiderStationsPayload shown() {
        return shown;
    }

    @Override
    void accept(RiderStationsPayload payload) {
        boolean first = shown == null;
        shown = payload;
        if (name != null && !name.isFocused() && !name.getValue().equals(payload.name())) {
            name.setValue(payload.name());
        }
        scroll(first ? chosen() - VISIBLE / 2 : scroll());
        updateWidgets();
    }

    @Override
    protected void init() {
        super.init();
        // the previous box keeps what was typed when the window changes its size
        name = addRenderableWidget(new EditBox(font, leftPos + NAME_X + 4, topPos + NAME_Y + 3, RIGHT - NAME_X - 8, 10, name,
                Component.translatable("photonfluxion.gui.station")));
        name.setBordered(false);
        name.setMaxLength(PhotonRiderBlockEntity.NAME_LENGTH);
        name.setTextColor(MachineScreen.VALUE);
        name.setHint(Component.translatable("photonfluxion.gui.station.unnamed"));
        depart = addRenderableWidget(RoundedButton.create(Component.translatable("photonfluxion.gui.button.depart"),
                b -> order(destination(), true), leftPos + LEFT, topPos + DEPART_Y, RIGHT - LEFT, DEPART_HEIGHT));
        sort = addRenderableWidget(RoundedButton.create(Component.translatable("photonfluxion.gui.button.sort_stations"),
                b -> minecraft.setScreen(new StationOrderScreen(this, inventory)), leftPos + RIGHT - SORT_WIDTH, topPos + SORT_Y, SORT_WIDTH, SORT_HEIGHT));
        updateWidgets();
    }

    private void updateWidgets() {
        if (name != null && depart != null && sort != null) {
            sort.active = shown != null && shown.here().isPresent() && !shown.stations().isEmpty();
            name.setEditable(shown != null && shown.status() != MachineStatus.NO_PLATFORM);
            depart.active = shown != null && shown.status() == MachineStatus.RIDER_READY && shown.riders() > 0;
        }
    }

    // ---- what is set -----------------------------------------------------------------------------------------------------

    private Optional<BlockPos> destination() {
        return shown == null ? Optional.empty() : shown.destination();
    }

    /** Sends the name as it stands with it, so nothing typed gets lost. */
    private void order(Optional<BlockPos> destination, boolean leave) {
        if (shown != null && name != null) {
            ClientPacketDistributor.sendToServer(new RiderOrderPayload(menu.containerId, name.getValue(), destination, leave));
        }
    }

    private void finishName() {
        setFocused(null);
        if (shown != null && name != null && !name.getValue().equals(shown.name())) {
            order(destination(), false);
        }
    }

    // ---- entries ---------------------------------------------------------------------------------------------------------

    /** Entry 0 is "the next station", the others are the stations in order. */
    @Override
    int entries() {
        return shown == null ? 0 : shown.stations().size() + 1;
    }

    @Override
    @Nullable Station station(int entry) {
        return shown == null || entry < 1 || entry > shown.stations().size() ? null : shown.stations().get(entry - 1);
    }

    /** The entry riders go to. */
    private int chosen() {
        for (int entry = 1; entry < entries(); entry++) {
            if (destination().equals(Optional.of(station(entry).pos()))) {
                return entry;
            }
        }
        return 0;
    }

    // ---- input -----------------------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (name != null && name.isFocused() && !name.isMouseOver(event.x(), event.y())) {
            finishName();
        }
        int entry = entryAt(event.x(), event.y());
        if (entry < 0) {
            return super.mouseClicked(event, doubleClick);
        }
        Station station = station(entry);
        order(station == null ? Optional.empty() : Optional.of(station.pos()), false);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        return true;
    }

    /** While a name is being typed, no key but Escape does anything else. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (name == null || !name.isFocused() || event.isEscape()) {
            return super.keyPressed(event);
        }
        if (event.isConfirmation()) {
            finishName();
        } else {
            name.keyPressed(event);
        }
        return true;
    }

    @Override
    public void onClose() {
        finishName();
        super.onClose();
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        extractBox(graphics, leftPos + NAME_X, topPos + NAME_Y, leftPos + RIGHT, topPos + NAME_Y + NAME_HEIGHT);
    }

    @Override
    int background(int entry, boolean hovered) {
        return entry == chosen() ? CHOSEN : hovered ? HOVERED : 0;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(font, Component.translatable("photonfluxion.gui.station"), LEFT, NAME_Y + 3, MachineScreen.LABEL, false);
        graphics.text(font, Component.translatable("photonfluxion.gui.destination"), LEFT, HEADING_Y, MachineScreen.LABEL, false);
        if (shown != null) {
            extractRow(graphics, "status", shown.status().component(), STATUS_Y);
            extractRow(graphics, "riders", Component.literal(Integer.toString(shown.riders())), RIDERS_Y);
        }
    }

    @Override
    void extractEntry(GuiGraphicsExtractor graphics, int entry, int end, int y) {
        Station station = station(entry);
        boolean reachable = station == null || station.distance() != RiderStationsPayload.OUT_OF_REACH;
        Component distance = station == null ? Component.empty() : distance(station);
        int right = end - 3 - font.width(distance);
        Component label = station == null ? Component.translatable("photonfluxion.gui.next_station")
                : PhotonRiderBlockEntity.label(station.name(), station.pos());
        int color = !reachable ? UNREACHABLE : entry == chosen() ? MachineScreen.ACCENT : MachineScreen.VALUE;
        graphics.text(font, fitted(label.getString(), right - 6 - LEFT - 4), LEFT + 4, y, color, false);
        graphics.text(font, distance, right, y, reachable ? MachineScreen.LABEL : UNREACHABLE, false);
    }

    private void extractRow(GuiGraphicsExtractor graphics, String label, Component value, int y) {
        graphics.text(font, Component.translatable("photonfluxion.gui." + label), LEFT, y, MachineScreen.LABEL, false);
        graphics.text(font, value, RIGHT - font.width(value), y, MachineScreen.VALUE, false);
    }
}

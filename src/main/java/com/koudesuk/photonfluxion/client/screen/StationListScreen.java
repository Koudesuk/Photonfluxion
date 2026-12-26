package com.koudesuk.photonfluxion.client.screen;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.menu.RiderControllerMenu;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.network.RiderStationsPayload.Station;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** What the two screens of the Photon Rider Controller share: the frame of the {@link MachineScreen} and a list that scrolls. */
abstract class StationListScreen extends AbstractContainerScreen<RiderControllerMenu> {
    static final int LEFT = 8, WIDTH = 232, RIGHT = WIDTH - LEFT;
    static final int ENTRY = 12;
    static final int CHOSEN = 0xFF2A5F86;
    static final int HOVERED = 0xFF1E4163;
    private static final int LIST = 0xFF12263A;
    private static final int SCROLL_WIDTH = 4;

    private final int listY;
    private final int visible;
    /** The first entry in view. */
    private int scroll;

    StationListScreen(RiderControllerMenu menu, Inventory inventory, Component title, int height, int listY, int visible) {
        super(menu, inventory, title, WIDTH, height);
        this.listY = listY;
        this.visible = visible;
    }

    static int listHeight(int visible) {
        return visible * ENTRY + 2;
    }

    /** The stations from the server. */
    abstract void accept(RiderStationsPayload payload);

    abstract int entries();

    /** The station of an entry, for its tooltip; null where there is none to show. */
    abstract @Nullable Station station(int entry);

    /** The colour behind an entry, or 0 for none. */
    abstract int background(int entry, boolean hovered);

    /** Draws an entry that ends at {@code right}. */
    abstract void extractEntry(GuiGraphicsExtractor graphics, int entry, int right, int y);

    // ---- the list --------------------------------------------------------------------------------------------------------

    final int scroll() {
        return scroll;
    }

    final int visible() {
        return visible;
    }

    final void scroll(int to) {
        scroll = Mth.clamp(to, 0, Math.max(0, entries() - visible));
    }

    /** Which row of the list is at that height; below 0 above the list, and {@link #visible} or more below it. */
    final int rowAt(double mouseY) {
        return Mth.floor((mouseY - topPos - listY - 1) / ENTRY);
    }

    /** The entry under the mouse, or -1. */
    final int entryAt(double mouseX, double mouseY) {
        int row = rowAt(mouseY);
        boolean inside = mouseX >= leftPos + LEFT && mouseX < leftPos + RIGHT && row >= 0 && row < visible;
        return inside && scroll + row < entries() ? scroll + row : -1;
    }

    /** Where the entries end, from the left edge of the screen: before the scroll bar if there is one. */
    final int entryRight() {
        return RIGHT - 1 - (scrolls() ? SCROLL_WIDTH + 1 : 0);
    }

    private boolean scrolls() {
        return entries() > visible;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY != 0.0 && x >= leftPos && x < leftPos + imageWidth && y >= topPos && y < topPos + imageHeight) {
            scroll(scroll - (int) Math.signum(scrollY));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, MachineScreen.BORDER);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, MachineScreen.BACKGROUND);
        graphics.fill(x + 6, y + 18, x + imageWidth - 6, y + 19, MachineScreen.ACCENT);
        extractBox(graphics, x + LEFT, y + listY, x + RIGHT, y + listY + listHeight(visible));
        int hovered = entryAt(mouseX, mouseY);
        for (int row = 0; row < visible && scroll + row < entries(); row++) {
            int color = background(scroll + row, scroll + row == hovered);
            int top = y + listY + 1 + row * ENTRY;
            if (color != 0) {
                graphics.fill(x + LEFT + 1, top, x + entryRight(), top + ENTRY, color);
            }
        }
        if (scrolls()) {
            int height = visible * ENTRY;
            int bar = Math.max(8, height * visible / entries());
            int top = y + listY + 1 + (height - bar) * scroll / (entries() - visible);
            graphics.fill(x + entryRight() + 1, top, x + entryRight() + 1 + SCROLL_WIDTH, top + bar, MachineScreen.BORDER);
        }
    }

    static void extractBox(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, MachineScreen.BORDER);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, LIST);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, LEFT, 7, MachineScreen.ACCENT, false);
        for (int row = 0; row < visible && scroll + row < entries(); row++) {
            extractEntry(graphics, scroll + row, entryRight(), listY + 3 + row * ENTRY);
        }
    }

    /** Where a station is, which its name does not say. */
    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        Station station = station(entryAt(mouseX, mouseY));
        if (station != null) {
            graphics.setTooltipForNextFrame(font, List.of(PhotonRiderBlockEntity.label(station.name(), station.pos()),
                    Component.literal(station.pos().toShortString()).withStyle(ChatFormatting.GRAY)), Optional.empty(), mouseX, mouseY);
        }
    }

    static Component distance(Station station) {
        return station.distance() == RiderStationsPayload.OUT_OF_REACH ? Component.translatable("photonfluxion.gui.out_of_reach")
                : MachineScreen.unit("blocks", String.format(Locale.ROOT, "%,d", station.distance()));
    }

    final String fitted(String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }
}

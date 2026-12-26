package com.koudesuk.photonfluxion.client.screen;

import java.util.List;

import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Tab;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The row of tabs over the Photon Analyzer's view, like a web browser's: the open one runs into the view below it. They share
 * the width of the view; when that leaves too little for each, they keep their least width and the wheel moves the row.
 * There is no row as long as the chamber's own tab is the only one.
 */
final class AnalyzerTabs {
    static final int HEIGHT = 15;
    private static final int WIDEST = 130;
    private static final int NARROWEST = 46;
    private static final int PADDING = 5;
    private static final int CLOSED = 0xFF212427;
    private static final int HOVERED = 0xFF2E3237;

    private List<Tab> tabs = List.of();
    private int open;
    private int x;
    private int y;
    private int width = 1;
    private int scroll;

    void set(List<Tab> tabs, int open) {
        this.tabs = tabs;
        this.open = open;
        scrollTo(scroll);
    }

    void place(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = width;
        scrollTo(scroll);
    }

    boolean shown() {
        return tabs.size() > 1;
    }

    /** Moves the row so that the open tab is in sight. */
    void reveal() {
        scrollTo(Mth.clamp(scroll, (open + 1) * tabWidth() - width, open * tabWidth()));
    }

    private int tabWidth() {
        return Mth.clamp(width / Math.max(1, tabs.size()), NARROWEST, WIDEST);
    }

    private void scrollTo(int to) {
        scroll = Mth.clamp(to, 0, Math.max(0, tabs.size() * tabWidth() - width));
    }

    /** The tab under the mouse, -1 for none. */
    int at(double mouseX, double mouseY) {
        if (!shown() || mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + HEIGHT) {
            return -1;
        }
        int tab = (int) (mouseX - x + scroll) / tabWidth();
        return tab < tabs.size() ? tab : -1;
    }

    /** One turn of the wheel; false when the mouse is not on a tab. */
    boolean scroll(double mouseX, double mouseY, double notches) {
        if (at(mouseX, mouseY) < 0) {
            return false;
        }
        scrollTo(scroll - (int) Math.round(notches * NARROWEST));
        return true;
    }

    void extract(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        int hovered = at(mouseX, mouseY);
        // one more for the frame of the view, which the open tab breaks through
        graphics.enableScissor(x, y, x + width, y + HEIGHT + 1);
        for (int i = 0; i < tabs.size(); i++) {
            int left = x + i * tabWidth() - scroll;
            extractTab(graphics, font, i, left, left + tabWidth() - 1, i == hovered);
        }
        graphics.disableScissor();
    }

    private void extractTab(GuiGraphicsExtractor graphics, Font font, int index, int left, int right, boolean hovered) {
        Tab tab = tabs.get(index);
        boolean isOpen = index == open;
        int bottom = y + HEIGHT + (isOpen ? 1 : 0);
        graphics.fill(left + 1, y, right - 1, y + 1, isOpen ? MachineScreen.ACCENT : PhotonAnalyzerScreen.FRAME);
        graphics.fill(left, y + 1, right, bottom, PhotonAnalyzerScreen.FRAME);
        graphics.fill(left + 1, y + 1, right - 1, bottom, isOpen ? PhotonAnalyzerScreen.VIEW_BACKGROUND : hovered ? HOVERED : CLOSED);
        int color = asleep(tab) ? PhotonAnalyzerScreen.WARNING : isOpen ? MachineScreen.VALUE : PhotonAnalyzerScreen.MUTED;
        graphics.text(font, fitted(font, label(tab).getString(), right - left - 2 * PADDING), left + PADDING, y + 4, color, false);
    }

    private static String fitted(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }

    static boolean asleep(Tab tab) {
        return tab.status() == MachineStatus.TWIN_ASLEEP.ordinal();
    }

    private static Component label(Tab tab) {
        return tab.exit() == null ? Component.translatable("photonfluxion.gui.analyzer.tab.main") : place(tab.root());
    }

    /** What a tab is, in full, for when the mouse is on it. */
    static List<Component> tooltip(Tab tab) {
        Component root = place(tab.root()).withStyle(tab.exit() == null ? ChatFormatting.GRAY : ChatFormatting.AQUA);
        return tab.exit() == null ? List.of(label(tab).copy().withStyle(ChatFormatting.AQUA), root)
                : List.of(root, Component.translatable("photonfluxion.gui.analyzer.tab.joined", place(tab.exit())).withStyle(ChatFormatting.GRAY),
                        MachineStatus.byId(tab.status()).component());
    }

    /** A dimension by its common translation key, else by its id, the way NeoForge names them. */
    static Component dimension(GlobalPos pos) {
        Identifier id = pos.dimension().identifier();
        return Component.translatableWithFallback(id.toLanguageKey("dimension"), id.toString());
    }

    static MutableComponent place(GlobalPos pos) {
        return Component.translatable("photonfluxion.gui.analyzer.value.place", dimension(pos), pos.pos().toShortString());
    }
}

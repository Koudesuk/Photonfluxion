package com.koudesuk.photonfluxion.client.screen;

import java.util.function.IntSupplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Flat colored face button of the face configuration (Mekanism style): the fill says what the face does, the screen
 * shows the details as a tooltip. Toggles and other labelled buttons use {@link RoundedButton}.
 */
public class SideButton extends Button {
    private static final int HOVER = 0xFFFFFFFF;

    private final IntSupplier color;

    public static SideButton create(OnPress onPress, IntSupplier color, int x, int y, int width, int height) {
        return (SideButton) Button.builder(Component.empty(), onPress).bounds(x, y, width, height).build(builder -> new SideButton(builder, color));
    }

    protected SideButton(Builder builder, IntSupplier color) {
        super(builder);
        this.color = color;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        int x = getX();
        int y = getY();
        graphics.fill(x, y, x + getWidth(), y + getHeight(), isHoveredOrFocused() ? HOVER : MachineScreen.BORDER);
        graphics.fill(x + 1, y + 1, x + getWidth() - 1, y + getHeight() - 1, color.getAsInt());
    }
}

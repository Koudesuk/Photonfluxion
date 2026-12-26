package com.koudesuk.photonfluxion.client.screen;

import com.koudesuk.photonfluxion.Photonfluxion;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Button drawn with the mod's nine-slice sprite (textures/gui/sprites/button/rounded_button.png). One sprite
 * serves every state: hover shows it at full brightness, idle slightly dimmed, disabled dark.
 */
public class RoundedButton extends Button {
    private static final Identifier SPRITE = Photonfluxion.id("button/rounded_button");
    private static final int IDLE = 0xC8D2DC;
    private static final int HOVER = 0xFFFFFF;
    private static final int DISABLED = 0x5A6570;

    public static Button create(Component label, OnPress onPress, int x, int y, int width, int height) {
        return Button.builder(label, onPress).bounds(x, y, width, height).build(RoundedButton::new);
    }

    protected RoundedButton(Builder builder) {
        super(builder);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        int tint = !active ? DISABLED : isHoveredOrFocused() ? HOVER : IDLE;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE, getX(), getY(), getWidth(), getHeight(), ARGB.color(alpha, tint));
        extractInside(graphics);
        extractDefaultLabel(graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }

    /** Drawn between the frame and the label. */
    protected void extractInside(GuiGraphicsExtractor graphics) {}
}

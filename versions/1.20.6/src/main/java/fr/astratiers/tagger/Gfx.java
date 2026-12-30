package fr.astratiers.tagger;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;

public record Gfx(GuiGraphics raw) {
    public void fill(int x1, int y1, int x2, int y2, int color) {
        raw.fill(x1, y1, x2, y2, color);
    }

    public void text(Font font, String text, int x, int y, int color) {
        raw.drawString(font, text, x, y, color);
    }

    public void text(Font font, Component text, int x, int y, int color) {
        raw.drawString(font, text, x, y, color);
    }

    public void centeredText(Font font, String text, int cx, int y, int color) {
        raw.drawCenteredString(font, text, cx, y, color);
    }

    public void face(Compat.SkinHandle skin, int x, int y, int size) {
        PlayerFaceRenderer.draw(raw, skin.raw(), x, y, size);
    }

    /** Draws a widget cut to the given rectangle, without any mouse input. */
    public void clipped(AbstractWidget widget, float delta, int x1, int y1, int x2, int y2) {
        raw.enableScissor(x1, y1, x2, y2);
        widget.render(raw, -1, -1, delta);
        raw.disableScissor();
    }

    public void scaledText(Font font, String text, int x, int y, float scale) {
        raw.pose().pushPose();
        raw.pose().translate(x, y, 0);
        raw.pose().scale(scale, scale, 1);
        raw.drawString(font, text, 0, 0, 0xFFFFFFFF);
        raw.pose().popPose();
    }

    public void flatText(Font font, Component text, int x, int y, int color) {
        raw.drawString(font, text, x, y, color, false);
    }
}

package fr.astratiers.tagger;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.network.chat.Component;

public record Gfx(GuiGraphicsExtractor raw) {
    public void fill(int x1, int y1, int x2, int y2, int color) {
        raw.fill(x1, y1, x2, y2, color);
    }

    public void text(Font font, String text, int x, int y, int color) {
        raw.text(font, text, x, y, color);
    }

    public void text(Font font, Component text, int x, int y, int color) {
        raw.text(font, text, x, y, color);
    }

    public void centeredText(Font font, String text, int cx, int y, int color) {
        raw.centeredText(font, text, cx, y, color);
    }

    public void face(Compat.SkinHandle skin, int x, int y, int size) {
        PlayerFaceExtractor.extractRenderState(raw, skin.raw(), x, y, size);
    }

    /** Draws a widget cut to the given rectangle, without any mouse input. */
    public void clipped(AbstractWidget widget, float delta, int x1, int y1, int x2, int y2) {
        raw.enableScissor(x1, y1, x2, y2);
        widget.extractRenderState(raw, -1, -1, delta);
        raw.disableScissor();
    }

    public void scaledText(Font font, String text, int x, int y, float scale) {
        raw.pose().pushMatrix();
        raw.pose().translate(x, y);
        raw.pose().scale(scale, scale);
        raw.text(font, text, 0, 0, 0xFFFFFFFF);
        raw.pose().popMatrix();
    }

    public void flatText(Font font, Component text, int x, int y, int color) {
        raw.text(font, text, x, y, color, false);
    }
}

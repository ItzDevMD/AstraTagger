package fr.astratiers.tagger;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

public abstract class AScreen extends Screen {
    protected AScreen(Component title) {
        super(title);
    }

    /** True while the screen waits for the new menu key. */
    protected boolean waitingKey = false;

    protected void beforeRender() {}

    /** Drawn above the vanilla background and under the widgets. */
    protected void drawBackground(@NotNull Gfx g) {}

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        this.drawBackground(new Gfx(graphics));
    }

    protected abstract void draw(@NotNull Gfx g, int mouseX, int mouseY, float delta);

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        this.beforeRender();
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        this.draw(new Gfx(graphics), mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        if (!this.waitingKey) return super.keyPressed(event);
        this.waitingKey = false;
        if (!event.isEscape()) Compat.setOpenKey(event);
        this.rebuildWidgets();
        return true;
    }
}

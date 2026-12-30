package fr.astratiers.tagger;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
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
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.renderBackground(graphics, mouseX, mouseY, delta);
        this.drawBackground(new Gfx(graphics));
    }

    protected abstract void draw(@NotNull Gfx g, int mouseX, int mouseY, float delta);

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.beforeRender();
        super.render(graphics, mouseX, mouseY, delta);
        this.draw(new Gfx(graphics), mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!this.waitingKey) return super.keyPressed(key, scan, modifiers);
        this.waitingKey = false;
        if (key != 256) Compat.setOpenKey(key, scan);
        this.rebuildWidgets();
        return true;
    }
}

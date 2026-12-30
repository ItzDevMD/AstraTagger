package fr.astratiers.tagger.tierlist;

import fr.astratiers.tagger.Compat;
import fr.astratiers.tagger.Gfx;
import fr.astratiers.tagger.TierTagger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class TabBar {
    public static final int RANKING = 0;
    public static final int SETTINGS = 1;
    public static final int STYLE = 2;

    @Deprecated public static final int GENERAL = SETTINGS;
    @Deprecated public static final int DISPLAY = SETTINGS;
    @Deprecated public static final int TAB_LIST = SETTINGS;

    private static final int TAB_W = 72;
    private static final int TAB_H = 22;
    private static final int GAP = 2;

    private TabBar() {}

    private static String[] names() {
        return new String[]{
                TierTagger.tr("Classement", "Ranking"),
                TierTagger.tr("Paramètres", "Settings"),
                TierTagger.tr("Style", "Style")
        };
    }

    private static int tabWidth(Screen screen) {
        return Math.min(TAB_W, (screen.width - 16) / 3);
    }

    private static int left(Screen screen, int w) {
        return (screen.width - (3 * w + 2 * GAP)) / 2;
    }

    public static void add(Screen screen, Consumer<Button> adder, int active, @Nullable Screen root) {
        int w = tabWidth(screen);
        int x = left(screen, w);

        for (int i = 0; i < 3; i++) {
            final int tab = i;
            Button b = Button.builder(Component.empty(), btn -> Compat.setScreen(create(tab, root)))
                    .bounds(x + i * (w + GAP), 0, w, TAB_H)
                    .build();
            b.setAlpha(0f);
            b.active = i != active;
            adder.accept(b);
        }
    }

    public static void render(Screen screen, Gfx g, int mouseX, int mouseY, int active) {
        Minecraft mc = Minecraft.getInstance();
        String[] names = names();
        int w = tabWidth(screen);
        int x = left(screen, w);

        for (int i = 0; i < 3; i++) {
            int tx = x + i * (w + GAP);
            boolean sel = i == active;
            boolean hover = mouseX >= tx && mouseX < tx + w && mouseY >= 0 && mouseY < TAB_H;

            if (sel) {
                g.fill(tx, 0, tx + w, TAB_H, 0x40000000);
                g.fill(tx + 2, TAB_H - 2, tx + w - 2, TAB_H, 0xFFFFFFFF);
            } else {
                g.fill(tx, 0, tx + w, TAB_H, hover ? 0xFF202020 : 0xFF000000);
            }

            int color = sel ? 0xFFFFFFFF : (hover ? 0xFFFFFFFF : 0xFFA0A0A0);
            g.text(mc.font, names[i], tx + (w - mc.font.width(names[i])) / 2, 7, color);
        }

        // AstraTiers logo (font glyph from default.json), top right
        if (active != STYLE) g.text(mc.font, "\ue900", screen.width - 25, 1, 0xFFFFFFFF);
    }

    private static Screen create(int tab, @Nullable Screen root) {
        return tab == RANKING ? new RankingScreen(root) : new SettingsScreen(root, tab);
    }
}
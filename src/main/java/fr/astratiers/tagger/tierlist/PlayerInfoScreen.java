package fr.astratiers.tagger.tierlist;

import fr.astratiers.tagger.AScreen;
import fr.astratiers.tagger.Compat;
import fr.astratiers.tagger.Gfx;
import fr.astratiers.tagger.TierCache;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.model.GameMode;
import fr.astratiers.tagger.model.PlayerInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class PlayerInfoScreen extends AScreen {
    private static final int GOLD = 0xFFD34E;
    private static final int PANEL_W = 260;
    private static final int PANEL_H = 219;
    private static final int PER_ROW = 6;
    private static final int STEP_X = 40;
    private static final int STEP_Y = 38;
    private static final int PANEL = 0xFF000000;
    private static final int CARD = 0xFF151418;
    private static final int DOT = 0xFF2C2C33;
    private final Screen parent;
    private final PlayerInfo info;
    private final PlayerSkinWidget skin;

    public static void open(Screen parent, String username, Runnable onUnknown) {
        Minecraft mc = Minecraft.getInstance();
        CompletableFuture<PlayerSkinWidget> skinFuture = CompletableFuture.supplyAsync(() -> Compat.createSkinWidget(parent, username));
        TierCache.searchPlayer(username)
                .thenCombine(skinFuture, (info, skin) -> new PlayerInfoScreen(parent, info, skin))
                .thenAccept(screen -> mc.execute(() -> Compat.setScreen(screen)))
                .exceptionally(t -> { mc.execute(onUnknown); return null; });
    }

    public PlayerInfoScreen(Screen parent, PlayerInfo info, PlayerSkinWidget skin) {
        super(Component.literal(TierTagger.tr("Profil joueur", "Player profile")));
        this.parent = parent;
        this.info = info;
        this.skin = skin;
    }

    @Override
    public void onClose() { Compat.setScreen(this.parent); }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(Component.literal("\u00d7"), button -> this.onClose())
                .bounds(this.panelX() + PANEL_W - 18, this.panelY() + 4, 14, 14).build());
        // The skin is not added as a widget: it is only drawn, so it cannot be dragged.
        this.skin.setWidth(80);
        this.skin.setPosition(this.width / 2 - 40, this.panelY() + 4);

        List<Slot> slots = this.slots();
        for (int i = 0; i < slots.size(); i++) {
            PlayerInfo.Ranking r = slots.get(i).ranking();
            String details = "";
            if (r != null) {
                if (r.attained() > 0) details = "\nObtenu le : " + DateTimeFormatter.ISO_LOCAL_DATE
                        .withZone(ZoneOffset.UTC).format(Instant.ofEpochSecond(r.attained()));
                details += "\nPoints : " + this.points(r);
            }
            Button hover = Button.builder(Component.empty(), b -> {})
                    .bounds(this.slotX(i), this.slotY(i), 24, 30).build();
            hover.setAlpha(0f);
            hover.setTooltip(Tooltip.create(Component.empty().append(slots.get(i).mode().asStyled(false))
                    .append(Component.literal(details).withStyle(ChatFormatting.GRAY))));
            this.addRenderableWidget(hover);
        }
    }

    /** One entry per game mode; ranking is null when the player has no tier in it. */
    private record Slot(GameMode mode, PlayerInfo.Ranking ranking) {}

    private List<Slot> slots() {
        List<Slot> slots = new ArrayList<>();
        Set<String> ranked = new HashSet<>();
        for (PlayerInfo.NamedRanking nr : this.info.getSortedTiers()) {
            slots.add(new Slot(nr.mode(), nr.ranking()));
            ranked.add(nr.mode().id());
        }
        for (GameMode mode : TierCache.getGamemodes()) {
            if (!mode.isNone() && !ranked.contains(mode.id())) slots.add(new Slot(mode, null));
        }
        return slots.subList(0, Math.min(12, slots.size()));
    }

    private int panelX() { return (this.width - PANEL_W) / 2; }
    private int panelY() { return Math.max(14, (this.height - PANEL_H) / 2 + 6); }
    private int slotX(int i) { return this.width / 2 - 112 + (i % PER_ROW) * STEP_X; }
    private int slotY(int i) { return this.panelY() + 142 + (i / PER_ROW) * STEP_Y; }

    @Override
    protected void drawBackground(@NotNull Gfx g) {
        int x = this.panelX(), y = this.panelY();
        g.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, 0xFF2A2A30);
        g.fill(x, y, x + PANEL_W, y + PANEL_H, PANEL);
        round(g, x + 8, y + 102, PANEL_W - 16, 20, 4, CARD);
        round(g, x + 8, y + 137, PANEL_W - 16, 78, 4, CARD);
        // A few dim dots on each side of the skin, so that the black area is not bare.
        int[][] dots = {{24, 18}, {52, 44}, {30, 70}, {66, 14}, {70, 76}, {18, 48}};
        for (int[] d : dots) {
            g.fill(x + d[0], y + d[1], x + d[0] + 2, y + d[1] + 2, DOT);
            g.fill(x + PANEL_W - d[0] - 2, y + d[1], x + PANEL_W - d[0], y + d[1] + 2, DOT);
        }
    }

    @Override
    protected void draw(@NotNull Gfx g, int mouseX, int mouseY, float delta) {
        int x = this.panelX(), y = this.panelY(), cx = this.width / 2;
        g.centeredText(this.font, this.title.getString(), cx, y - 12, 0xFFFFFFFF);
        g.clipped(this.skin, delta, cx - 40, y + 4, cx + 40, y + 90);

        g.text(this.font, "\u00a7lPosition", x + 9, y + 92, 0xFFFFFFFF);
        String pos = "\u00a7l#" + (this.info.position() > 0 ? this.info.position() : "-");
        g.text(this.font, pos, x + 16, y + 108, 0xFF000000 | GOLD);
        int tx = x + 16 + this.font.width(pos) + 6;
        trophy(g, tx, y + 108);
        g.text(this.font, "\u00a7lOverall", tx + 15, y + 108, 0xFFFFFFFF);
        g.text(this.font, this.info.points() + " points", tx + 21 + this.font.width("\u00a7lOverall"), y + 108, 0xFF8E8E96);

        g.text(this.font, "\u00a7lTiers", x + 9, y + 127, 0xFFFFFFFF);
        List<Slot> slots = this.slots();
        for (int i = 0; i < slots.size(); i++) this.slot(g, slots.get(i), this.slotX(i), this.slotY(i));
    }

    private void slot(Gfx g, Slot slot, int x, int y) {
        PlayerInfo.Ranking r = slot.ranking();
        int cx = x + 12;
        if (r == null) {
            for (int a = 0; a < 360; a += 30) {
                for (int b = a; b < a + 16; b += 4) {
                    int px = cx + (int) Math.floor(10.5 * Math.cos(Math.toRadians(b)));
                    int py = y + 11 + (int) Math.floor(10.5 * Math.sin(Math.toRadians(b)));
                    g.fill(px, py, px + 1, py + 1, 0xFF4A4A52);
                }
            }
            round(g, x + 1, y + 20, 22, 11, 4, 0xFF2A292F);
            g.centeredText(this.font, "-", cx, y + 22, 0xFF77767E);
            return;
        }
        int color = badgeColor(r);
        disc(g, cx, y + 11, 11, shade(color, 14));
        disc(g, cx, y + 11, 10, 0xFF0C0C10);
        slot.mode().icon().ifPresent(ic -> g.scaledText(this.font, String.valueOf(ic), x + 5, y + 4, 2f));
        round(g, x, y + 20, 24, 11, 4, shade(color, 9));
        Component label = Component.literal(r.label()).withStyle(s -> s.withBold(true));
        g.flatText(this.font, label, cx - this.font.width(label) / 2, y + 22, color);
    }

    private static void round(Gfx g, int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < h; i++) {
            int edge = Math.min(i, h - 1 - i);
            int inset = edge >= r ? 0 : r - half(r, edge - r);
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
        }
    }

    private static int half(int radius, int dy) {
        return (int) Math.round(Math.sqrt(radius * radius - (dy + 0.5) * (dy + 0.5)));
    }

    private static void disc(Gfx g, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy < radius; dy++) {
            int h = half(radius, dy);
            g.fill(cx - h, cy + dy, cx + h, cy + dy + 1, color);
        }
    }

    /** A tier colour darkened to n twentieths. */
    private static int shade(int c, int n) {
        return 0xFF000000 | (((c >> 16 & 255) * n / 20) << 16) | (((c >> 8 & 255) * n / 20) << 8) | ((c & 255) * n / 20);
    }

    private static int badgeColor(PlayerInfo.Ranking r) {
        if (r.retired()) return 0xFF9CA3AF;
        return switch (r.tier()) {
            case 1 -> 0xFFFBBF24; case 2 -> 0xFFCFD6E4; case 3 -> 0xFFF5A066; default -> 0xFFA5AEC2;
        };
    }

    private static void trophy(Gfx g, int x, int y) {
        int c = 0xFF000000 | GOLD;
        g.fill(x + 2, y, x + 7, y + 4, c);        // cup
        g.fill(x, y + 1, x + 2, y + 2, c);        // handles
        g.fill(x + 7, y + 1, x + 9, y + 2, c);
        g.fill(x + 3, y + 4, x + 6, y + 5, c);
        g.fill(x + 4, y + 5, x + 5, y + 7, c);    // stem
        g.fill(x + 2, y + 7, x + 7, y + 8, c);    // base
    }

    private int points(PlayerInfo.Ranking ranking) {
        boolean high = ranking.pos() == 0;
        return switch (ranking.tier()) {
            case 1 -> high ? 60 : 45; case 2 -> high ? 30 : 20; case 3 -> high ? 10 : 6;
            case 4 -> high ? 4 : 3; case 5 -> high ? 2 : 1; default -> 0;
        };
    }
}
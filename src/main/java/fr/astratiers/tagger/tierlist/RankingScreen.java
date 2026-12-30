package fr.astratiers.tagger.tierlist;

import fr.astratiers.tagger.AScreen;
import fr.astratiers.tagger.Compat;
import fr.astratiers.tagger.Gfx;
import fr.astratiers.tagger.TierCache;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.model.GameMode;
import fr.astratiers.tagger.model.PlayerInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class RankingScreen extends AScreen {
    private static final String OVERALL = "overall";
    private static final int ICON_BAR_Y = 28;
    private static final int ICON_BAR_H = 22;

    private final Screen parent;
    private EditBox searchBox;
    private Button retryButton;
    private Button[] modeButtons = new Button[0];
    private Button[] rowButtons = new Button[0];
    private PlayerInfo[] rowPlayers = new PlayerInfo[0];
    private List<String> modeIds = List.of();

    private String selected = OVERALL;
    private List<PlayerInfo> base = List.of();
    private String baseKey = "";
    private List<PlayerInfo> view = List.of();
    private int scroll = 0;
    private int rows = 1;
    private int rowLeft, rowWidth, rowTop;
    private long seenSuccess = -1L;
    private Component status = Component.empty();

    public RankingScreen(@Nullable Screen parent) {
        super(Component.literal("AstraTiers"));
        this.parent = parent;
    }

    @Override
    public void onClose() { Compat.setScreen(this.parent); }

    private GameMode selectedMode() { return OVERALL.equals(this.selected) ? null : TierCache.findModeOrUgly(this.selected); }
    private String modeName(String id) { return OVERALL.equals(id) ? TierTagger.tr("Global", "Overall") : TierCache.findModeOrUgly(id).title(); }
    private String modeIcon(String id) {
        if (OVERALL.equals(id)) return String.valueOf(GameMode.OVERALL_ICON);
        return TierCache.findModeOrUgly(id).icon().map(String::valueOf).orElse("•");
    }

    private static int rankColor(int rank) {
        return switch (rank) { case 1 -> 0xFFFFD83A; case 2 -> 0xFFFFFFFF; case 3 -> 0xFFF08A24; default -> 0xFF9A9A9A; };
    }

    private int maxScroll() { return Math.max(0, this.view.size() - this.rows); }
    private void scrollBy(int delta) { this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll + delta)); this.refreshRows(); }

    private void refreshList() {
        String key = this.selected + "|" + TierCache.getLastSuccess();
        if (!key.equals(this.baseKey)) {
            this.baseKey = key;
            List<PlayerInfo> list = new ArrayList<>(TierCache.getPlayers());
            if (!OVERALL.equals(this.selected)) {
                list.removeIf(p -> !p.rankings().containsKey(this.selected));
                list.sort((a, b) -> {
                    PlayerInfo.Ranking ra = a.rankings().get(this.selected), rb = b.rankings().get(this.selected);
                    int c = Boolean.compare(ra.retired(), rb.retired());
                    if (c != 0) return c;
                    c = Integer.compare(ra.comparableTier(), rb.comparableTier());
                    if (c != 0) return c;
                    return Integer.compare(b.points(), a.points());
                });
            }
            this.base = list;
        }

        String q = this.searchBox == null ? "" : this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) { this.view = this.base; }
        else {
            List<PlayerInfo> filtered = new ArrayList<>();
            for (PlayerInfo p : this.base) if (p.username().toLowerCase(Locale.ROOT).contains(q)) filtered.add(p);
            this.view = filtered;
        }
        this.seenSuccess = TierCache.getLastSuccess();
        this.refreshRows();
    }

    private void refreshRows() {
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        for (int i = 0; i < this.rowButtons.length; i++) {
            int idx = this.scroll + i;
            Button b = this.rowButtons[i];
            if (idx >= this.view.size()) { this.rowPlayers[i] = null; b.visible = false; }
            else { this.rowPlayers[i] = this.view.get(idx); b.visible = true; }
        }
        this.retryButton.visible = TierCache.getPlayerCount() == 0 && TierCache.getStatus() == TierCache.Status.ERROR;
    }

    @Override
    protected void init() {
        TierCache.reloadIfStale();
        String prevSearch = this.searchBox != null ? this.searchBox.getValue() : "";
        List<String> ids = new ArrayList<>();
        ids.add(OVERALL);
        TierCache.getGamemodes().forEach(m -> ids.add(m.id()));
        this.modeIds = ids;

        this.rowWidth = Math.min(360, this.width - 40);
        this.rowLeft = (this.width - this.rowWidth) / 2;

        this.modeButtons = new Button[ids.size()];
        int iw = this.rowWidth / ids.size();
        int barLeft = this.width / 2 - iw * ids.size() / 2;
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            this.modeButtons[i] = Button.builder(Component.empty(), button -> {
                this.selected = id; this.scroll = 0; this.refreshList();
            }).bounds(barLeft + i * iw, ICON_BAR_Y, iw, ICON_BAR_H).build();
            this.modeButtons[i].setAlpha(0.0f);
            this.modeButtons[i].setTooltip(Tooltip.create(Component.literal(this.modeName(id))));
        }

        this.searchBox = new EditBox(this.font, this.rowLeft, 54, this.rowWidth, 20, Component.literal(TierTagger.tr("Rechercher", "Search")));
        this.searchBox.setMaxLength(16);
        this.searchBox.setHint(Component.literal(TierTagger.tr("Rechercher un joueur...", "Search for a player...")).withStyle(ChatFormatting.GRAY));
        this.searchBox.setValue(prevSearch);
        this.searchBox.setResponder(value -> { this.scroll = 0; this.refreshList(); });

        this.rowTop = 92;
        this.rows = Math.max(1, (this.height - this.rowTop - 38) / 22);
        this.rowButtons = new Button[this.rows];
        this.rowPlayers = new PlayerInfo[this.rows];
        for (int i = 0; i < this.rows; i++) {
            int idx = i;
            this.rowButtons[i] = Button.builder(Component.empty(), button -> {
                PlayerInfo p = this.rowPlayers[idx];
                if (p == null) return;
                this.status = Component.empty();
                PlayerInfoScreen.open(this, p.username(), () ->
                        this.status = Component.literal(TierTagger.tr("Joueur inconnu", "Unknown player")).withStyle(ChatFormatting.RED));
            }).bounds(this.rowLeft, this.rowTop + i * 22, this.rowWidth, 20).build();
            this.rowButtons[i].setAlpha(0.0f);
        }

        this.retryButton = Button.builder(Component.literal(TierTagger.tr("Réessayer", "Retry")), button -> {
            TierCache.reload();
            this.status = Component.literal(TierTagger.tr("Chargement...", "Loading...")).withStyle(ChatFormatting.GRAY);
        }).bounds(this.width / 2 - 50, this.rowTop + 30, 100, 20).build();

        int by = this.height - 28;
        Button done = Button.builder(Component.literal(TierTagger.tr("Terminé", "Done")), button -> this.onClose())
                .bounds(this.width / 2 - 100, by, 200, 20).build();

        TabBar.add(this, this::addRenderableWidget, TabBar.RANKING, this.parent);
        for (Button b : this.modeButtons) this.addRenderableWidget(b);
        this.addRenderableWidget(this.searchBox);
        for (Button b : this.rowButtons) this.addRenderableWidget(b);
        this.addRenderableWidget(this.retryButton);
        this.addRenderableWidget(done);
        this.refreshList();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.view.size() > this.rows) { this.scrollBy(scrollY > 0 ? -3 : 3); return true; }
        return false;
    }

    private void centered(Gfx g, Component c, int cx, int y, int color) {
        g.text(this.font, c, cx - this.font.width(c) / 2, y, color);
    }

    @Override
    protected void beforeRender() {
        if (this.seenSuccess != TierCache.getLastSuccess()) this.refreshList();
    }

    @Override
    protected void draw(@NotNull Gfx g, int mouseX, int mouseY, float delta) {
        TabBar.render(this, g, mouseX, mouseY, TabBar.RANKING);
        int cx = this.width / 2;
        int count = this.modeIds.size();
        int iw = this.rowWidth / count;
        int barLeft = this.width / 2 - iw * count / 2;

        for (int i = 0; i < count; i++) {
            String id = this.modeIds.get(i);
            boolean sel = id.equals(this.selected);
            int bx = barLeft + i * iw;
            g.fill(bx, ICON_BAR_Y, bx + iw, ICON_BAR_Y + ICON_BAR_H, sel ? 0x60000000 : 0xFF000000);
            if (sel) g.fill(bx + 2, ICON_BAR_Y + ICON_BAR_H - 2, bx + iw - 2, ICON_BAR_Y + ICON_BAR_H, 0xFFFFFFFF);
            String icon = this.modeIcon(id);
            g.text(this.font, icon, bx + (iw - this.font.width(icon)) / 2, 35, sel ? 0xFFFFFFFF : 0xFFB0B0B0);
        }

        g.text(this.font, this.modeName(this.selected), this.rowLeft, this.rowTop - 12, 0xFFFFFFFF);

        for (int i = 0; i < this.rowButtons.length; i++) {
            PlayerInfo p = this.rowPlayers[i];
            if (p == null) continue;
            int y = this.rowTop + i * 22;
            int rank = this.scroll + i + 1;
            int color = rankColor(rank);

            g.fill(this.rowLeft, y, this.rowLeft + this.rowWidth, y + 20, 0x60000000);
            Supplier<Compat.SkinHandle> skin = HeadCache.get(p.username());
            if (skin != null) g.face(skin.get(), this.rowLeft + 2, y + 2, 16);
            else g.fill(this.rowLeft + 2, y + 2, this.rowLeft + 18, y + 18, 0xFF2A2A2A);

            int ty = y + 6;
            int right = this.rowLeft + this.rowWidth - 6;
            if (OVERALL.equals(this.selected)) {
                g.text(this.font, "#" + rank, this.rowLeft + 26, ty, color);
                g.text(this.font, p.username(), this.rowLeft + 56, ty, 0xFFFFFFFF);
                String pts = p.points() + " pts";
                g.text(this.font, pts, right - this.font.width(pts), ty, color);
            } else {
                g.text(this.font, p.username(), this.rowLeft + 26, ty, 0xFFFFFFFF);
                PlayerInfo.Ranking r = p.rankings().get(this.selected);
                if (r == null) continue;
                MutableComponent tag = Component.empty();
                this.selectedMode().icon().ifPresent(ic -> tag.append(Component.literal(ic + " ")));
                tag.append(TierTagger.getRankingText(r));
                g.text(this.font, tag, right - this.font.width(tag), ty, 0xFFFFFFFF);
            }
        }

        if (this.view.size() > this.rows) {
            int trackH = this.rows * 22 - 2;
            int thumbH = Math.max(10, trackH * this.rows / this.view.size());
            int thumbY = this.rowTop + (trackH - thumbH) * this.scroll / this.maxScroll();
            int bx = this.rowLeft + this.rowWidth + 2;
            g.fill(bx, this.rowTop, bx + 3, this.rowTop + trackH, 0x80000000);
            g.fill(bx, thumbY, bx + 3, thumbY + thumbH, 0xFFAAAAAA);
        }

        boolean noData = TierCache.getPlayerCount() == 0;
        int midY = this.rowTop + 8;
        if (noData && (TierCache.isLoading() || TierCache.getStatus() == TierCache.Status.LOADING)) {
            String dots = ".".repeat((int) (System.currentTimeMillis() / 400L % 4L));
            this.centered(g, Component.literal(TierTagger.tr("Chargement", "Loading") + dots), cx, midY, 0xFFAAAAAA);
        } else if (noData && TierCache.getStatus() == TierCache.Status.ERROR) {
            this.centered(g, Component.literal(TierTagger.tr("Impossible de charger les données", "Unable to load data")).withStyle(ChatFormatting.RED), cx, midY, 0xFFFFFFFF);
        } else if (this.view.isEmpty()) {
            this.centered(g, Component.literal(TierTagger.tr("Aucun joueur trouvé", "No players found")), cx, midY, 0xFFAAAAAA);
        }
        this.centered(g, this.status, cx, this.height - 42, 0xFFFFFFFF);
    }
}
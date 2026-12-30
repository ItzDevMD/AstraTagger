package fr.astratiers.tagger.tierlist;

import fr.astratiers.tagger.AScreen;
import fr.astratiers.tagger.Compat;
import fr.astratiers.tagger.Gfx;
import fr.astratiers.tagger.TierCache;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.config.TierTaggerConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class SettingsScreen extends AScreen {
    private static final String[] TIER_KEYS = {"T1", "T2", "T3", "T4", "T5", "RETIRED"};
    private static final int TOP = 40;
    private static final int BOTTOM = 34;
    private static final int ROW_TOP = 84;
    private static final int ROW_STEP = 19;
    private static final String[] SEPARATORS = {"•", "|", "-", "»"};

    private final Screen parent;
    private final int tab;
    private final List<EditBox> colorBoxes = new ArrayList<>();

    public SettingsScreen(@Nullable Screen parent, int tab) {
        super(Component.literal("AstraTiers"));
        this.parent = parent;
        this.tab = tab;
    }

    private TierTaggerConfig cfg() { return TierTagger.getManager().getConfig(); }
    private void save() { TierTagger.getManager().saveConfig(); }

    @Override
    public void onClose() {
        this.save();
        Compat.setScreen(this.parent);
    }

    private record Item(Supplier<Component> text, Runnable click, Supplier<Boolean> active) {
        Item(Supplier<Component> text, Runnable click) { this(text, click, () -> true); }
    }

    private static Component label(String fr, String en, String value) {
        return Component.literal(TierTagger.tr(fr, en) + " : " + value);
    }

    private static String onOff(boolean value) {
        return value ? TierTagger.tr("OUI", "ON") : TierTagger.tr("NON", "OFF");
    }

    private Item toggle(String fr, String en, Supplier<Boolean> get, Consumer<Boolean> set) {
        return new Item(() -> label(fr, en, onOff(get.get())), () -> set.accept(!get.get()));
    }

    private static int next(int[] values, int current) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) return values[(i + 1) % values.length];
        }
        return values[0];
    }

    private Item cycle(String fr, String en, Supplier<String> value, Runnable click) {
        return new Item(() -> label(fr, en, value.get()), click);
    }

    private List<Item> itemsForTab() {
        if (this.tab == TabBar.STYLE) return List.of();
        TierTaggerConfig c = cfg();
        List<Item> items = new ArrayList<>();
        items.add(toggle("Activé", "Enabled", c::isEnabled, c::setEnabled));
        items.add(new Item(() -> Component.literal(TierTagger.tr("Tier affiché", "Shown tier") + " : ")
                .append(TierTagger.tierModeComponent()), TierTagger::cycleTierMode));
        items.add(toggle("Afficher sur les pseudos", "Show on nametags", c::isShowNameplate, c::setShowNameplate));
        items.add(toggle("Afficher dans le TAB", "Show in TAB list", c::isPlayerList, c::setPlayerList));
        items.add(toggle("Afficher dans le chat", "Show in chat", c::isShowChat, c::setShowChat));
        items.add(toggle("Tiers retirés", "Retired tiers", c::isShowRetired, c::setShowRetired));
        items.add(new Item(() -> Component.literal("Touche du menu : ")
                .append(this.waitingKey ? Component.literal("appuie...") : Compat.openKeyName()),
                () -> this.waitingKey = true));
        return items;
    }

    private static String hex(int color) { return String.format("#%06X", color & 0xFFFFFF); }
    private static boolean validHex(String s) {
        String h = s.startsWith("#") ? s.substring(1) : s;
        return h.length() == 6 && h.chars().allMatch(c -> Character.digit(c, 16) >= 0);
    }
    private static int parseHex(String s) { return Integer.parseInt(s.startsWith("#") ? s.substring(1) : s, 16); }

    private int colorOf(int i) {
        String k = TIER_KEYS[i];
        return k.equals("RETIRED") ? cfg().getRetiredColor() : cfg().getTierColors().getOrDefault("H" + k, 0xD3D3D3);
    }

    private void setColor(int i, int color) {
        String k = TIER_KEYS[i];
        if (k.equals("RETIRED")) { cfg().setRetiredColor(color); }
        else { cfg().getTierColors().put("H" + k, color); cfg().getTierColors().put("L" + k, color); }
    }

    private String tierLabel(int i) {
        String k = TIER_KEYS[i];
        return k.equals("RETIRED") ? TierTagger.tr("Retiré", "Retired") : "Tier " + k.substring(1);
    }

    /** Vertical offset that keeps the 240px-high Style layout centred. */
    private int styleOffset() { return Math.max(0, (this.height - 240) / 2); }

    private void styleButton(int x, int y, int w, Component text, Runnable click) {
        this.addRenderableWidget(Button.builder(text, b -> {
            click.run();
            this.save();
            this.rebuildWidgets();
        }).bounds(x, y, w, 20).build());
    }

    private static String nextSeparator(String current) {
        for (int i = 0; i < SEPARATORS.length; i++) {
            if (SEPARATORS[i].equals(current)) return SEPARATORS[(i + 1) % SEPARATORS.length];
        }
        return SEPARATORS[0];
    }

    /** Cycles Normal, Bold, Small caps. */
    private static void nextFont(TierTaggerConfig c) {
        if (c.isSmallCapsTiers()) {
            c.setSmallCapsTiers(false);
        } else if (c.isBoldTiers()) {
            c.setBoldTiers(false);
            c.setSmallCapsTiers(true);
        } else {
            c.setBoldTiers(true);
        }
    }

    private void initStyle(int cx) {
        int off = this.styleOffset();
        for (int i = 0; i < TIER_KEYS.length; i++) {
            int idx = i;
            EditBox edit = new EditBox(this.font, cx - 54, off + ROW_TOP + i * ROW_STEP + 1, 50, 10,
                    Component.literal(this.tierLabel(i)));
            edit.setBordered(false);
            edit.setMaxLength(7);
            edit.setValue(hex(this.colorOf(i)));
            edit.setResponder(value -> {
                if (validHex(value)) {
                    this.setColor(idx, parseHex(value));
                    this.save();
                }
            });
            this.colorBoxes.add(this.addRenderableWidget(edit));
        }

        TierTaggerConfig c = cfg();
        this.styleButton(cx - 108, off + 30, 105,
                label("Icônes", "Icons", c.isShowIcons() ? TierTagger.tr("Oui", "Yes") : TierTagger.tr("Non", "No")),
                () -> c.setShowIcons(!c.isShowIcons()));
        this.styleButton(cx + 3, off + 30, 105,
                label("Séparateur", "Separator", c.getSeparator()),
                () -> c.setSeparator(nextSeparator(c.getSeparator())));
        this.styleButton(cx - 108, off + 56, 105,
                label("Position", "Position", c.isTierOnRight() ? TierTagger.tr("Droite", "Right") : TierTagger.tr("Gauche", "Left")),
                () -> c.setTierOnRight(!c.isTierOnRight()));
        String font = c.isSmallCapsTiers() ? TierTagger.smallCaps("Petite")
                : c.isBoldTiers() ? TierTagger.tr("Grasse", "Bold") : TierTagger.tr("Normale", "Normal");
        this.styleButton(cx + 3, off + 56, 105, label("Police", "Font", font), () -> nextFont(c));
        this.addRenderableWidget(Button.builder(Component.literal(TierTagger.tr("Terminé", "Done")), b -> this.onClose())
                .bounds(cx - 100, this.height - 28, 200, 20).build());
    }

    private void drawStyle(Gfx g, int cx) {
        int off = this.styleOffset();
        for (int i = 0; i < this.colorBoxes.size(); i++) {
            String value = this.colorBoxes.get(i).getValue();
            int rgb = validHex(value) ? parseHex(value) : 0x444444;
            int y = off + ROW_TOP + i * ROW_STEP;
            g.text(this.font, this.tierLabel(i), cx - 110, y + 1, 0xFFFFFFFF);
            g.fill(cx - 70, y, cx - 60, y + 10, 0xFFFFFFFF);
            g.fill(cx - 69, y + 1, cx - 61, y + 9, 0xFF000000 | rgb);
        }

        // Preview panel
        int left = cx + 8, top = off + 83;
        g.fill(left, top, left + 120, top + 112, 0xFFAAAAAA);
        g.fill(left + 1, top + 1, left + 119, top + 111, 0xFF11101F);

        int mid = left + 60;
        Component tag = TierTagger.previewTag(Minecraft.getInstance().getUser().getName());
        g.text(this.font, tag, mid - this.font.width(tag) / 2, top + 9, 0xFFFFFFFF);

        g.fill(mid - 16, top + 28, mid + 16, top + 37, 0xFF412A1E);  // hair
        g.fill(mid - 16, top + 37, mid + 16, top + 60, 0xFFC99A75);  // face
        g.fill(mid - 10, top + 43, mid - 5, top + 47, 0xFF2F3A68);   // eyes
        g.fill(mid + 5, top + 43, mid + 10, top + 47, 0xFF2F3A68);
        g.fill(mid - 16, top + 61, mid + 16, top + 104, 0xFF2F8F8B); // body
        g.fill(mid - 28, top + 61, mid - 17, top + 104, 0xFF287572); // arms
        g.fill(mid + 17, top + 61, mid + 28, top + 104, 0xFF287572);
    }

    @Override
    protected void drawBackground(@NotNull Gfx g) {
        if (this.tab == TabBar.STYLE) g.fill(0, 0, this.width, this.height, 0xFF1B1A33);
    }

    private void settingButton(Item item, int x, int y, int w) {
        Button button = Button.builder(item.text().get(), btn -> {
            item.click().run();
            this.save();
            this.rebuildWidgets();
        }).bounds(x, y, w, 20).build();
        button.active = item.active().get();
        this.addRenderableWidget(button);
    }

    private void arrowButton(String arrow, int step, int x, int y) {
        this.addRenderableWidget(Button.builder(Component.literal(arrow), btn -> {
            TierTagger.cycleTierMode(step);
            this.save();
            this.rebuildWidgets();
        }).bounds(x, y, 20, 20).build());
    }

    @Override
    protected void init() {
        this.colorBoxes.clear();
        int cx = this.width / 2;
        TabBar.add(this, this::addRenderableWidget, this.tab, this.parent);

        if (this.tab == TabBar.STYLE) {
            this.initStyle(cx);
            return;
        }

        // "Enabled" and "Shown tier" use a full row, the other settings keep two columns
        List<Item> items = this.itemsForTab();
        this.settingButton(items.get(0), cx - 158, TOP, 316);
        this.arrowButton("<", -1, cx - 158, TOP + 26);
        this.settingButton(items.get(1), cx - 136, TOP + 26, 272);
        this.arrowButton(">", 1, cx + 138, TOP + 26);

        for (int i = 2; i < items.size(); i++) {
            int slot = i - 2;
            int x = i == items.size() - 1 && slot % 2 == 0 ? cx - 78 : slot % 2 == 0 ? cx - 158 : cx + 2;
            this.settingButton(items.get(i), x, TOP + 52 + (slot / 2) * 26, 156);
        }

        this.addRenderableWidget(Button.builder(Component.literal(TierTagger.tr("Terminé", "Done")), b -> this.onClose())
                .bounds(cx - 100, this.height - 28, 200, 20).build());
    }

    @Override
    protected void draw(@NotNull Gfx g, int mouseX, int mouseY, float delta) {
        TabBar.render(this, g, mouseX, mouseY, this.tab);
        if (this.tab == TabBar.STYLE) this.drawStyle(g, this.width / 2);
    }
}

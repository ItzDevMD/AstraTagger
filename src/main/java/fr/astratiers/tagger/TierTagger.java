package fr.astratiers.tagger;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.astratiers.tagger.config.ConfigManager;
import fr.astratiers.tagger.config.TierTaggerConfig;
import fr.astratiers.tagger.model.GameMode;
import fr.astratiers.tagger.model.PlayerInfo;
import fr.astratiers.tagger.tierlist.AstraTiersScreen;
import lombok.Getter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class TierTagger {
    public static final String MOD_ID = "astratiers";
    private static final String LEGACY_CONFIG = "tiertagger";

    public static final String BEST = "best";
    public static final String OVERALL = "overall";

    public static final Gson GSON = new GsonBuilder().create();

    @Getter
    private static ConfigManager<TierTaggerConfig> manager;
    @Getter
    private static final Logger logger = LoggerFactory.getLogger(TierTagger.class);
    @Getter
    private static final HttpClient client = HttpClient.newHttpClient();

    public static void onInitialize(Path configDir, BiConsumer<String, Consumer<Minecraft>> keybinds) {
        manager = new ConfigManager<>(TierTaggerConfig.class, configDir, MOD_ID, LEGACY_CONFIG);
        TierTaggerConfig fixed = manager.getConfig();
        fixed.setMinTierLevel(5);
        fixed.setShowOwnTier(true);
        fixed.setRefreshMinutes(5);
        fixed.setShowTextDisplays(true);
        fixed.setUseTierColors(true);
        fixed.migrateStyle();
        fixed.migrateDefaults();
        manager.saveConfig();
        TierCache.init();

        keybinds.accept("astratiers.keybind.gamemode", mc -> {
            cycleTierMode();
            manager.saveConfig();
            Compat.sendOverlay(mc, Component.literal(tr("Tier affiché : ", "Displayed tier: ")).append(tierModeComponent()));
        });

        keybinds.accept("astratiers.keybind.toggle", mc -> {
            boolean enabled = !manager.getConfig().isEnabled();
            manager.getConfig().setEnabled(enabled);
            manager.saveConfig();
            Compat.sendOverlay(mc, Component.literal("AstraTiers : " + (enabled ? tr("activé", "enabled") : tr("désactivé", "disabled"))));
        });

        keybinds.accept("astratiers.keybind.open",
                mc -> Compat.setScreen(new AstraTiersScreen(Compat.currentScreen())));
    }

    /** The mod is French only: the English argument is kept so call sites stay unchanged. */
    public static String tr(String fr, String en) {
        return fr;
    }

    public static String currentTierMode() {
        TierTaggerConfig cfg = manager.getConfig();
        if (cfg.getTierSource() == TierTaggerConfig.TierSource.OVERALL) return OVERALL;
        if (cfg.getHighestMode() == TierTaggerConfig.HighestMode.ALWAYS) return BEST;
        return cfg.getGameMode().id();
    }

    public static void cycleTierMode() { cycleTierMode(1); }

    /** step = 1 goes to the next mode, step = -1 to the previous one. */
    public static void cycleTierMode(int step) {
        TierTaggerConfig cfg = manager.getConfig();
        List<String> values = new ArrayList<>();
        values.add(BEST);
        values.add(OVERALL);
        TierCache.getGamemodes().forEach(m -> values.add(m.id()));

        int index = Math.max(0, values.indexOf(currentTierMode()));
        String next = values.get(Math.floorMod(index + step, values.size()));
        switch (next) {
            case BEST -> {
                cfg.setTierSource(TierTaggerConfig.TierSource.GAMEMODE);
                cfg.setHighestMode(TierTaggerConfig.HighestMode.ALWAYS);
            }
            case OVERALL -> cfg.setTierSource(TierTaggerConfig.TierSource.OVERALL);
            default -> {
                cfg.setTierSource(TierTaggerConfig.TierSource.GAMEMODE);
                cfg.setGameMode(next);
                if (cfg.getHighestMode() == TierTaggerConfig.HighestMode.ALWAYS) {
                    cfg.setHighestMode(TierTaggerConfig.HighestMode.NOT_FOUND);
                }
            }
        }
    }

    public static Component tierModeComponent() {
        String mode = currentTierMode();
        if (BEST.equals(mode)) return Component.literal(tr("Meilleur", "Best"));
        if (OVERALL.equals(mode)) return Component.literal(GameMode.OVERALL_ICON + " " + tr("Global", "Overall"));
        return TierCache.findModeOrUgly(mode).asStyled(false);
    }

    public static Component styledText(FormattedCharSequence seq) {
        MutableComponent out = Component.empty();
        StringBuilder sb = new StringBuilder();
        Style[] current = {Style.EMPTY};

        seq.accept((index, style, codePoint) -> {
            if (!style.equals(current[0]) && !sb.isEmpty()) {
                out.append(Component.literal(sb.toString()).withStyle(current[0]));
                sb.setLength(0);
            }
            current[0] = style;
            sb.appendCodePoint(codePoint);
            return true;
        });

        if (!sb.isEmpty()) out.append(Component.literal(sb.toString()).withStyle(current[0]));
        return out;
    }

    public static Component appendTier(String playerName, Component text) {
        if (isHiddenFor(playerName)) return text;
        return getPlayerTier(playerName)
                .map(entry -> join(tierWithIcon(entry.mode(), entry.ranking().label()), text))
                .orElse(text);
    }

    /** Sample name tag (Sword HT1) shown on the Style tab. */
    public static Component previewTag(String playerName) {
        GameMode sword = new GameMode("sword", "Sword");
        return join(tierWithIcon(sword, "HT1"), Component.literal(playerName));
    }

    private static Component tierWithIcon(GameMode mode, String tier) {
        TierTaggerConfig cfg = manager.getConfig();
        MutableComponent tag = Component.empty();

        if (mode != null && !mode.isNone()) {
            Optional<Character> icon = cfg.isShowIcons() ? mode.icon() : Optional.empty();
            if (icon.isPresent()) {
                tag.append(Component.literal(icon.get() + " "));
            }
        }
        return tag.append(getDisplayTierText(tier));
    }

    private static Component join(Component tier, Component text) {
        TierTaggerConfig cfg = manager.getConfig();
        Component separator = Component.literal(" " + cfg.getSeparator() + " ").withStyle(ChatFormatting.GRAY);
        MutableComponent out = Component.empty();
        return cfg.isTierOnRight()
                ? out.append(text).append(separator).append(tier)
                : out.append(tier).append(separator).append(text);
    }

    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    /** Replaces the Latin letters with their small capital form, digits are kept. */
    public static String smallCaps(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char ch : text.toCharArray()) {
            char low = Character.toLowerCase(ch);
            out.append(low >= 'a' && low <= 'z' ? SMALL_CAPS.charAt(low - 'a') : ch);
        }
        return out.toString();
    }

    private static Component getDisplayTierText(String tier) {
        TierTaggerConfig cfg = manager.getConfig();
        MutableComponent text = Component.literal(cfg.isSmallCapsTiers() ? smallCaps(tier) : tier);
        boolean bold = cfg.isBoldTiers();
        if (cfg.isUseTierColors()) {
            int color = getTierColor(tier);
            text = text.withStyle(s -> s.withColor(color).withBold(bold));
        } else if (bold) {
            text = text.withStyle(s -> s.withBold(true));
        }
        return text;
    }

    public static Component getRankingText(PlayerInfo.Ranking ranking) {
        int color = getTierColor(ranking.label());
        return Component.literal(ranking.label()).withStyle(s -> s.withColor(color).withBold(true));
    }

    public static int getTierColor(String tier) {
        TierTaggerConfig cfg = manager.getConfig();
        if (tier.startsWith("R")) return cfg.getRetiredColor();
        return cfg.getTierColors().getOrDefault(tier, 0xD3D3D3);
    }

    private static boolean isHiddenFor(String playerName) {
        if (manager.getConfig().isShowOwnTier() || playerName == null) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && playerName.equalsIgnoreCase(mc.player.getScoreboardName());
    }

    private static boolean passesFilter(PlayerInfo.Ranking ranking) {
        TierTaggerConfig cfg = manager.getConfig();
        if (ranking.retired() && !cfg.isShowRetired()) return false;
        return ranking.tier() <= cfg.getMinTierLevel();
    }

    public static Optional<PlayerInfo.NamedRanking> getPlayerTier(String playerName) {
        TierTaggerConfig cfg = manager.getConfig();
        if (cfg.getTierSource() == TierTaggerConfig.TierSource.OVERALL) {
            return TierCache.getPlayer(playerName)
                    .flatMap(PlayerInfo::overall)
                    .filter(TierTagger::passesFilter)
                    .map(r -> r.asNamed(GameMode.NONE));
        }

        GameMode mode = cfg.getGameMode();
        return TierCache.getPlayerRankings(playerName)
                .map(rankings -> {
                    PlayerInfo.Ranking ranking = rankings.get(mode.id());
                    Optional<PlayerInfo.NamedRanking> highest = PlayerInfo.getHighestRanking(rankings);
                    TierTaggerConfig.HighestMode highestMode = cfg.getHighestMode();

                    if (ranking == null) {
                        return highestMode != TierTaggerConfig.HighestMode.NEVER && highest.isPresent() ? highest.get() : null;
                    }
                    if (highestMode == TierTaggerConfig.HighestMode.ALWAYS && highest.isPresent()) {
                        return highest.get();
                    }
                    return ranking.asNamed(mode);
                })
                .filter(nr -> passesFilter(nr.ranking()));
    }
}
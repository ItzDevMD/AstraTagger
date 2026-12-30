package fr.astratiers.tagger.config;

import fr.astratiers.tagger.TierCache;
import fr.astratiers.tagger.model.GameMode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Optional;

@Getter
@Setter
@NoArgsConstructor
public class TierTaggerConfig implements Serializable {
    private boolean enabled = true;
    private String language = "fr";
    private String gameMode = "vanilla";
    private TierSource tierSource = TierSource.GAMEMODE;
    private HighestMode highestMode = HighestMode.ALWAYS;
    private int minTierLevel = 5;
    private boolean showRetired = true;
    private boolean showOwnTier = true;

    private boolean showNameplate = true;
    private boolean showTextDisplays = true;
    private boolean showChat = false;
    private boolean showIcons = true;
    private boolean tierOnRight = false;
    private boolean useTierColors = true;
    private boolean boldTiers = false;
    private boolean smallCapsTiers = true;
    private String separator = "|";
    private int configVersion = 0;

    private boolean playerList = false;
    private int refreshMinutes = 5;
    private int retiredColor = 0x9CA3AF;
    private LinkedHashMap<String, Integer> tierColors = defaultColors();
    private String apiUrl = "https://astratiers.xyz/api/v1";

    /** Saved configs may still hold the old domain: move them to the new API. */
    public String getApiUrl() {
        if (this.apiUrl.contains("astratier.artaun.fr")) this.apiUrl = "https://astratiers.xyz/api/v1";
        return this.apiUrl;
    }

    public GameMode getGameMode() {
        Optional<GameMode> opt = TierCache.findMode(this.gameMode);
        if (opt.isPresent()) return opt.get();
        GameMode first = TierCache.getGamemodes().getFirst();
        if (!first.isNone()) this.gameMode = first.id();
        return first;
    }

    public static LinkedHashMap<String, Integer> defaultColors() {
        LinkedHashMap<String, Integer> colors = new LinkedHashMap<>();
        colors.put("HT1", 0xFBBF24);
        colors.put("LT1", 0xFBBF24);
        colors.put("HT2", 0xA78BFA);
        colors.put("LT2", 0xA78BFA);
        colors.put("HT3", 0xFB923C);
        colors.put("LT3", 0xFB923C);
        colors.put("HT4", 0x34D399);
        colors.put("LT4", 0x34D399);
        colors.put("HT5", 0x94A3B8);
        colors.put("LT5", 0x94A3B8);
        return colors;
    }

    /** Moves saved configs to the Style look once; custom colors are kept. */
    public void migrateStyle() {
        if (this.configVersion >= 2) return;
        int[][] old = {{0xFFD34E}, {0xD9DDE6, 0xD9DEE6}, {0xCD7F32}, {0x9CA3AF}, {0x9CA3AF}};
        LinkedHashMap<String, Integer> fresh = defaultColors();
        for (int i = 0; i < old.length; i++) {
            for (String p : new String[]{"H", "L"}) {
                String key = p + "T" + (i + 1);
                Integer current = this.tierColors.get(key);
                for (int color : old[i]) {
                    if (current != null && current == color) this.tierColors.put(key, fresh.get(key));
                }
            }
        }
        if (this.retiredColor == 0xA2D6FF) this.retiredColor = 0x9CA3AF;
        this.boldTiers = false;
        this.configVersion = 2;
    }

    /** Applies the new default look once, also to configs saved by an older build. */
    public void migrateDefaults() {
        if (this.configVersion >= 3) return;
        this.separator = "|";
        this.smallCapsTiers = true;
        this.boldTiers = false;
        this.tierOnRight = false;
        this.configVersion = 3;
    }

    public enum TierSource { GAMEMODE, OVERALL }
    public enum HighestMode { NEVER, NOT_FOUND, ALWAYS }
}
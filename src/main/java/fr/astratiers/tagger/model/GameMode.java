package fr.astratiers.tagger.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.astratiers.tagger.TierTagger;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public record GameMode(String id, String title) {
    public static final char OVERALL_ICON = '\ue810';
    public static final GameMode NONE = new GameMode("annoying_long_id_that_no_one_will_ever_use_just_to_make_sure", "§cNone§r");

    public static final List<GameMode> DEFAULTS = List.of(
            new GameMode("vanilla", "Vanilla"),
            new GameMode("sword", "Sword"),
            new GameMode("nethpot", "NethPot"),
            new GameMode("pot", "Pot"),
            new GameMode("uhc", "UHC"),
            new GameMode("smp", "SMP"),
            new GameMode("axe", "Axe"),
            new GameMode("diamondsmp", "Diamond SMP"),
            new GameMode("mace", "Mace"),
            new GameMode("spear", "Spear Mace"),
            new GameMode("cart", "Cart")
    );

    public static String canonical(String id) {
        String k = id.toLowerCase(Locale.ROOT);
        return switch (k) {
            case "minecart" -> "cart";
            case "nethop", "neth_pot" -> "nethpot";
            case "dia_smp" -> "diamondsmp";
            case "spear_mace" -> "spear";
            default -> k;
        };
    }

    public static CompletableFuture<List<GameMode>> fetchGamemodes(HttpClient client) {
        String endpoint = TierTagger.getManager().getConfig().getApiUrl() + "/gamemodes";
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(8)).header("Accept", "application/json").GET().build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
            JsonObject root = TierTagger.GSON.fromJson(r.body(), JsonObject.class);
            JsonArray array = root.getAsJsonArray("gamemodes");

            List<GameMode> modes = new ArrayList<>();
            for (JsonElement e : array) {
                JsonObject o = e.getAsJsonObject();
                String id = canonical(o.get("id").getAsString());
                String name = o.has("name") ? o.get("name").getAsString() : id;
                modes.add(new GameMode(id, name));
            }
            return modes;
        });
    }

    public boolean isNone() {
        return this.id.equals(NONE.id);
    }

    private Pair<Character, TextColor> iconAndColor() {
        return switch (this.id) {
            case "axe" -> Pair.of('\ue701', TextColor.fromLegacyFormat(ChatFormatting.GREEN));
            case "mace" -> Pair.of('\ue702', TextColor.fromLegacyFormat(ChatFormatting.GRAY));
            case "nethpot" -> Pair.of('\ue703', TextColor.fromRgb(8211008));
            case "pot" -> Pair.of('\ue704', TextColor.fromRgb(0xFF0000));
            case "smp" -> Pair.of('\ue705', TextColor.fromRgb(15518533));
            case "sword" -> Pair.of('\ue706', TextColor.fromRgb(10812912));
            case "uhc" -> Pair.of('\ue707', TextColor.fromLegacyFormat(ChatFormatting.RED));
            case "vanilla" -> Pair.of('\ue708', TextColor.fromLegacyFormat(ChatFormatting.LIGHT_PURPLE));
            case "spear" -> Pair.of('\ue70b', TextColor.fromRgb(6990048));
            case "diamondsmp" -> Pair.of('\ue806', TextColor.fromRgb(9201291));
            case "cart" -> Pair.of('\ue70a', TextColor.fromLegacyFormat(ChatFormatting.GRAY));
            default -> Pair.of('•', TextColor.fromLegacyFormat(ChatFormatting.WHITE));
        };
    }

    public Optional<Character> icon() {
        Pair<Character, TextColor> pair = this.iconAndColor();
        return pair.right().getValue() == 0xFFFFFF ? Optional.empty() : Optional.of(pair.left());
    }

    public Component asStyled(boolean withDefaultDot) {
        Pair<Character, TextColor> pair = this.iconAndColor();
        if (pair.right().getValue() == 0xFFFFFF && !withDefaultDot) {
            return Component.literal(this.title);
        } else {
            Component name = Component.literal(this.title).withStyle(s -> s.withColor(pair.right()));
            return Component.literal(pair.left() + " ").append(name);
        }
    }
}
package fr.astratiers.tagger.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.astratiers.tagger.TierCache;
import fr.astratiers.tagger.TierTagger;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public record PlayerInfo(String id, String username, int points, String overallTier, int position,
                         Map<String, Ranking> rankings) {

    public static class PlayerNotFoundException extends RuntimeException {
        public PlayerNotFoundException(String name) {
            super("player_not_found: " + name);
        }
    }

    public record Ranking(int tier, int pos, boolean retired, long attained) {
        public static Ranking parse(String value, long attained) {
            if (value == null) return null;
            String t = value.trim().toUpperCase(Locale.ROOT);
            boolean retired = t.startsWith("R");
            if (retired) t = t.substring(1);
            if (t.length() != 3 || t.charAt(1) != 'T') return null;

            int pos = switch (t.charAt(0)) {
                case 'H' -> 0;
                case 'L' -> 1;
                default -> -1;
            };
            int tier = Character.digit(t.charAt(2), 10);
            if (pos < 0 || tier < 1 || tier > 5) return null;
            return new Ranking(tier, pos, retired, attained);
        }

        public int comparableTier() { return tier * 2 + pos; }
        public String label() { return (retired ? "R" : "") + (pos == 0 ? "H" : "L") + "T" + tier; }
        public NamedRanking asNamed(GameMode mode) { return new NamedRanking(mode, this); }
    }

    public record NamedRanking(GameMode mode, Ranking ranking) {}

    private static HttpRequest request(String name) {
        String endpoint = TierTagger.getManager().getConfig().getApiUrl()
                + "/players/" + URLEncoder.encode(name, StandardCharsets.UTF_8);
        return HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .GET().build();
    }

    public static CompletableFuture<PlayerInfo> fetch(HttpClient client, String name) {
        return client.sendAsync(request(name), HttpResponse.BodyHandlers.ofString())
                .thenApply(r -> {
                    if (r.statusCode() == 404) throw new PlayerNotFoundException(name);
                    if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
                    return parse(r.body(), name);
                });
    }

    public static PlayerInfo fetchBlocking(HttpClient client, String name) throws Exception {
        HttpResponse<String> r = client.send(request(name), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() == 404) throw new PlayerNotFoundException(name);
        if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
        return parse(r.body(), name);
    }

    static PlayerInfo parse(String body, String requestedName) {
        JsonObject o = TierTagger.GSON.fromJson(body, JsonObject.class);
        if (o == null || o.has("error")) throw new PlayerNotFoundException(requestedName);
        JsonArray tests = o.has("tests") && o.get("tests").isJsonArray() ? o.getAsJsonArray("tests") : new JsonArray();
        return fromJson(o, requestedName, tests, 0);
    }

    public static PlayerInfo fromJson(JsonObject o, String fallbackName, JsonArray tests, int position) {
        Map<String, Ranking> rankings = new LinkedHashMap<>();
        if (o.has("modes") && o.get("modes").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("modes").entrySet()) {
                if (!e.getValue().isJsonPrimitive()) continue;
                String mode = GameMode.canonical(e.getKey());
                Ranking r = Ranking.parse(e.getValue().getAsString(), latestDate(tests, mode));
                if (r != null) rankings.put(mode, r);
            }
        }

        return new PlayerInfo(
                str(o, "id", fallbackName.toLowerCase(Locale.ROOT)),
                str(o, "username", fallbackName),
                o.has("points") && o.get("points").isJsonPrimitive() ? o.get("points").getAsInt() : 0,
                str(o, "tier", ""),
                o.has("position") && o.get("position").isJsonPrimitive() ? o.get("position").getAsInt() : position,
                rankings);
    }

    private static String str(JsonObject o, String key, String fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : fallback;
    }

    public static long latestDate(JsonArray history, String mode) {
        long latest = 0L;
        for (JsonElement el : history) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            if (!o.has("mode") || !o.has("date")) continue;
            if (!GameMode.canonical(o.get("mode").getAsString()).equals(mode)) continue;
            try {
                latest = Math.max(latest, Instant.parse(o.get("date").getAsString()).getEpochSecond());
            } catch (Exception ignored) {}
        }
        return latest;
    }

    public Optional<Ranking> overall() { return Optional.ofNullable(Ranking.parse(this.overallTier, 0)); }

    private static int sortKey(Ranking r) { return (r.retired() ? 100 : 0) + r.comparableTier(); }

    public static Optional<NamedRanking> getHighestRanking(Map<String, Ranking> rankings) {
        return rankings.entrySet().stream()
                .filter(e -> TierCache.isKnownMode(e.getKey()))
                .min(Comparator.comparingInt(e -> sortKey(e.getValue())))
                .map(e -> e.getValue().asNamed(TierCache.findModeOrUgly(e.getKey())));
    }

    public List<NamedRanking> getSortedTiers() {
        List<NamedRanking> tiers = new ArrayList<>(this.rankings.entrySet().stream()
                .filter(e -> TierCache.isKnownMode(e.getKey()))
                .map(e -> e.getValue().asNamed(TierCache.findModeOrUgly(e.getKey())))
                .toList());
        tiers.sort(Comparator.comparingInt(a -> sortKey(a.ranking())));
        return tiers;
    }
}
package fr.astratiers.tagger;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.astratiers.tagger.config.TierTaggerConfig;
import fr.astratiers.tagger.model.GameMode;
import fr.astratiers.tagger.model.PlayerInfo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public class TierCache {
    public enum Status {LOADING, OK, ERROR}

    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final long RETRY_MS = 30_000L;
    private static final long MAX_MISSING_TTL_MS = TimeUnit.MINUTES.toMillis(5);

    private static volatile List<GameMode> GAMEMODES = new CopyOnWriteArrayList<>(GameMode.DEFAULTS);
    private static final long GAMEMODES_REFRESH_MINUTES = 5;
    private static final ScheduledExecutorService MODES_SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "AstraTiers-modes");
        t.setDaemon(true);
        return t;
    });

    private static volatile Map<String, PlayerInfo> bulk = Map.of();
    private static volatile long lastLoad = 0L;
    private static volatile long lastSuccess = 0L;
    private static volatile Status status = Status.LOADING;
    private static final AtomicBoolean loading = new AtomicBoolean(false);
    private static final List<Consumer<Boolean>> waiters = new CopyOnWriteArrayList<>();

    private record Entry(Optional<PlayerInfo> info, long fetchedAt) {
        boolean expired() {
            long ttl = TimeUnit.MINUTES.toMillis(Math.max(1, cfg().getRefreshMinutes()));
            if (info.isEmpty()) ttl = Math.min(ttl, MAX_MISSING_TTL_MS);
            return System.currentTimeMillis() - fetchedAt > ttl;
        }
    }

    private static final Map<String, Entry> PLAYERS = new ConcurrentHashMap<>();
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
    private static final ExecutorService WORKERS = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "AstraTiers-fetch");
        t.setDaemon(true);
        return t;
    });

    private static TierTaggerConfig cfg() { return TierTagger.getManager().getConfig(); }
    private static long refreshMs() { return Math.max(1, cfg().getRefreshMinutes()) * 60_000L; }

    public static void init() {
        loadGamemodes();
        MODES_SCHEDULER.scheduleWithFixedDelay(() -> {
            try { loadGamemodes(); } catch (Throwable t) { TierTagger.getLogger().warn("Gamemode refresh failed: {}", t.toString()); }
        }, GAMEMODES_REFRESH_MINUTES, GAMEMODES_REFRESH_MINUTES, TimeUnit.MINUTES);
        reload();
    }

    private static void loadGamemodes() {
        GameMode.fetchGamemodes(TierTagger.getClient()).thenAccept(modes -> {
            if (modes.isEmpty()) return;
            GAMEMODES = new CopyOnWriteArrayList<>(modes);
        }).exceptionally(t -> {
            TierTagger.getLogger().warn("Could not load gamemodes, using built-in list: {}", t.toString());
            return null;
        });
    }

    public static void reload() { reload(null); }

    public static void reload(Consumer<Boolean> onDone) {
        if (onDone != null) waiters.add(onDone);
        if (!loading.compareAndSet(false, true)) return;

        try {
            CompletableFuture.supplyAsync(TierCache::fetchBulk, WORKERS)
                    .whenComplete((map, t) -> {
                        if (t != null || map == null) {
                            TierTagger.getLogger().warn("Failed to load AstraTiers data", t);
                            finish(false);
                        } else {
                            bulk = map;
                            lastSuccess = lastLoad = System.currentTimeMillis();
                            finish(true);
                        }
                    });
        } catch (Exception e) {
            finish(false);
        }
    }

    private static void finish(boolean ok) {
        if (!ok) lastLoad = System.currentTimeMillis() - refreshMs() + RETRY_MS;
        status = ok ? Status.OK : Status.ERROR;
        loading.set(false);
        for (Consumer<Boolean> w : waiters) {
            waiters.remove(w);
            try { w.accept(ok); } catch (Exception ignored) {}
        }
    }

    /** Reloads the ranking when the cached data is older than the refresh delay. */
    public static void reloadIfStale() {
        if (System.currentTimeMillis() - lastLoad > refreshMs()) reload();
    }

    public static Status getStatus() { return status; }
    public static boolean isLoading() { return loading.get(); }
    public static long getLastSuccess() { return lastSuccess; }
    public static int getPlayerCount() { return bulk.size(); }

    public static List<PlayerInfo> getPlayers() {
        List<PlayerInfo> list = new ArrayList<>(bulk.values());
        list.sort(Comparator.comparingInt(PlayerInfo::position));
        return list;
    }

    private static final int PAGE_SIZE = 50;
    private static final int MAX_PAGES = 200;

    private static Map<String, PlayerInfo> fetchBulk() {
        Map<String, PlayerInfo> out = new HashMap<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            URI uri = URI.create(cfg().getApiUrl() + "/players?limit=" + PAGE_SIZE + "&page=" + page);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(8)).header("Accept", "application/json").GET().build();
            HttpResponse<String> r;
            try {
                r = TierTagger.getClient().send(request, HttpResponse.BodyHandlers.ofString());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());

            JsonObject root = JsonParser.parseString(r.body()).getAsJsonObject();
            JsonArray items = root.getAsJsonArray("items");
            for (JsonElement el : items) {
                JsonObject o = el.getAsJsonObject();
                PlayerInfo info = PlayerInfo.fromJson(o, o.get("username").getAsString(), new JsonArray(), 0);
                out.put(info.username().toLowerCase(Locale.ROOT), info);
            }
            if (items.isEmpty() || page * PAGE_SIZE >= root.get("total").getAsInt()) return out;
        }
        return out;
    }

    public static Optional<PlayerInfo> getPlayer(String name) {
        if (name == null) return Optional.empty();
        String key = name.toLowerCase(Locale.ROOT);
        if (System.currentTimeMillis() - lastLoad > refreshMs()) reload();
        if (lastSuccess > 0) return Optional.ofNullable(bulk.get(key));
        if (status == Status.LOADING) return Optional.empty();
        return fetchPlayer(name, key);
    }

    private static Optional<PlayerInfo> fetchPlayer(String name, String key) {
        if (!VALID_NAME.matcher(name).matches()) return Optional.empty();
        Entry entry = PLAYERS.get(key);
        if ((entry == null || entry.expired()) && PENDING.add(key)) {
            WORKERS.execute(() -> {
                try {
                    PlayerInfo info = PlayerInfo.fetchBlocking(TierTagger.getClient(), name);
                    PLAYERS.put(key, new Entry(Optional.of(info), System.currentTimeMillis()));
                } catch (PlayerInfo.PlayerNotFoundException e) {
                    PLAYERS.put(key, new Entry(Optional.empty(), System.currentTimeMillis()));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception e) {
                    Entry old = PLAYERS.get(key);
                    PLAYERS.put(key, new Entry(old == null ? Optional.empty() : old.info(), System.currentTimeMillis()));
                } finally {
                    PENDING.remove(key);
                }
            });
        }
        return entry == null ? Optional.empty() : entry.info();
    }

    public static Optional<Map<String, PlayerInfo.Ranking>> getPlayerRankings(String name) {
        return getPlayer(name).map(PlayerInfo::rankings);
    }

    public static CompletableFuture<PlayerInfo> searchPlayer(String query) {
        String key = query.toLowerCase(Locale.ROOT);
        if (lastSuccess > 0) {
            PlayerInfo info = bulk.get(key);
            if (info != null) return CompletableFuture.completedFuture(info);
        }
        return PlayerInfo.fetch(TierTagger.getClient(), query).thenApply(p -> {
            Entry entry = new Entry(Optional.of(p), System.currentTimeMillis());
            PLAYERS.put(key, entry);
            PLAYERS.put(p.username().toLowerCase(Locale.ROOT), entry);
            return p;
        });
    }

    public static void clearCache() {
        PLAYERS.clear();
        reload();
    }

    public static List<GameMode> getGamemodes() {
        return GAMEMODES.isEmpty() ? Collections.singletonList(GameMode.NONE) : GAMEMODES;
    }

    public static GameMode findNextMode(GameMode current) {
        List<GameMode> modes = getGamemodes();
        return modes.get((modes.indexOf(current) + 1) % modes.size());
    }

    public static Optional<GameMode> findMode(String id) {
        return GAMEMODES.stream().filter(m -> m.id().equalsIgnoreCase(GameMode.canonical(id))).findFirst();
    }

    public static boolean isKnownMode(String id) { return findMode(id).isPresent(); }
    public static GameMode findModeOrUgly(String id) { return findMode(id).orElseGet(() -> new GameMode(id, id)); }

    private TierCache() {}
}
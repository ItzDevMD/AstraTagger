package fr.astratiers.tagger.tierlist;

import fr.astratiers.tagger.Compat;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public final class HeadCache {
    private static final Map<String, Supplier<Compat.SkinHandle>> SKINS = new ConcurrentHashMap<>();
    private static final Set<String> REQUESTED = ConcurrentHashMap.newKeySet();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "AstraTiers-skins");
        t.setDaemon(true);
        return t;
    });

    private HeadCache() {}

    @Nullable
    public static Supplier<Compat.SkinHandle> get(String name) {
        if (name == null || name.isEmpty()) return null;
        Supplier<Compat.SkinHandle> skin = SKINS.get(name);
        if (skin != null) return skin;

        if (REQUESTED.add(name)) {
            POOL.execute(() -> {
                try {
                    SKINS.put(name, Compat.fetchSkin(name));
                } catch (Exception ignored) {
                }
            });
        }
        return null;
    }
}
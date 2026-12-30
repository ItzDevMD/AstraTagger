package fr.astratiers.tagger.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class ConfigManager<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigManager.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Class<T> type;
    private final Path file;
    private T config;

    public ConfigManager(Class<T> type, Path configDir, String name, String legacyName) {
        this.type = type;
        this.file = configDir.resolve(name + ".json");
        Path legacy = legacyName == null ? null : configDir.resolve(legacyName + ".json");
        this.config = load(legacy != null && !Files.exists(file) && Files.exists(legacy) ? legacy : file);
    }

    public T getConfig() {
        return config;
    }

    private T load(Path source) {
        if (Files.exists(source)) {
            try {
                T loaded = GSON.fromJson(Files.readString(source, StandardCharsets.UTF_8), type);
                if (loaded != null) {
                    this.config = loaded;
                    if (!source.equals(file)) saveConfig();
                    return loaded;
                }
            } catch (Exception e) {
                LOGGER.warn("Could not read {}, using defaults", source, e);
            }
        }
        T fresh = create();
        this.config = fresh;
        saveConfig();
        return fresh;
    }

    private T create() {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Config class needs a public no-arg constructor: " + type, e);
        }
    }

    public void saveConfig() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(config), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not save {}", file, e);
        }
    }
}
package io.github.brainage04.telekinesis.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.github.brainage04.brainagelib.storage.JsonFile;
import io.github.brainage04.telekinesis.Telekinesis;
import java.nio.file.Path;

/**
 * The server-wide {@code telekinesis.json}. A file that fails to load keeps the current setting and
 * is not overwritten until a later reload succeeds; changes made meanwhile apply for the session
 * only.
 */
public final class TelekinesisConfigManager {
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static JsonFile<TelekinesisConfig> file;
    private static TelekinesisConfig config = new TelekinesisConfig();

    private TelekinesisConfigManager() {}

    public static synchronized void initialize(final Path configDirectory) {
        file =
                JsonFile.builder(
                                configDirectory.resolve("telekinesis.json"),
                                GSON,
                                TelekinesisConfig.class)
                        .decoder(TelekinesisConfigManager::decode)
                        .description("Telekinesis configuration")
                        .logger(Telekinesis.LOGGER)
                        .build();
        if (file.load()
                instanceof
                JsonFile.ILoadResult.Loaded<TelekinesisConfig>(TelekinesisConfig loaded)) {
            config = loaded;
        } else if (file.lastLoad() instanceof JsonFile.ILoadResult.Missing<TelekinesisConfig>) {
            save();
        }
    }

    public static synchronized TelekinesisConfig config() {
        return config;
    }

    public static synchronized boolean setEnabled(final boolean enabled) {
        config.setEnabled(enabled);
        return save();
    }

    public static synchronized boolean reload() {
        if (file.load()
                instanceof
                JsonFile.ILoadResult.Loaded<TelekinesisConfig>(TelekinesisConfig loaded)) {
            config = loaded;
            return true;
        }
        return false;
    }

    /** Gson alone reads {@code "yes"} as false. */
    private static TelekinesisConfig decode(final JsonElement document) {
        if (!(document instanceof JsonObject object)) {
            throw new JsonParseException("Expected a JSON object");
        }
        final JsonElement enabled = object.get("enabled");
        if (enabled != null
                && !(enabled.isJsonPrimitive() && enabled.getAsJsonPrimitive().isBoolean())) {
            throw new JsonParseException("enabled must be true or false");
        }
        return GSON.fromJson(object, TelekinesisConfig.class);
    }

    private static boolean save() {
        return file.save(config).saved();
    }
}

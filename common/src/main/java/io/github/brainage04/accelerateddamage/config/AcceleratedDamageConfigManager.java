package io.github.brainage04.accelerateddamage.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.brainagelib.storage.ConfigFile;
import java.nio.file.Path;
import java.util.Map;

/**
 * The global {@code accelerateddamage.json}. A file that fails to load keeps the settings in effect
 * and is not overwritten until a later reload succeeds, so changes made meanwhile apply for the
 * session only.
 */
public final class AcceleratedDamageConfigManager {
    public static final String FILE_NAME = "accelerateddamage.json";

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static ConfigFile<AcceleratedDamageConfig> file;
    private static volatile AcceleratedDamageConfig current = new AcceleratedDamageConfig();

    private AcceleratedDamageConfigManager() {}

    public static synchronized void initialize(final Path configDirectory) {
        file =
                ConfigFile.builder(
                                configDirectory.resolve(FILE_NAME),
                                GSON,
                                AcceleratedDamageConfig.class,
                                new AcceleratedDamageConfig())
                        .decoder(AcceleratedDamageConfigManager::decode)
                        .description("Accelerated Damage configuration")
                        .logger(AcceleratedDamage.LOGGER)
                        .build();
        file.loadOrCreate();
        current = file.value();
    }

    /** The settings in effect. Read it on every use: a reload replaces the instance. */
    public static AcceleratedDamageConfig config() {
        return current;
    }

    /** Changes one setting and saves it. Returns false when the save failed. */
    public static synchronized boolean set(
            final EnumAcceleratedDamageSetting setting, final boolean value) {
        setting.set(current, value);
        return file.save();
    }

    /** Re-reads the file. Returns false, keeping the settings in effect, when it fails to load. */
    public static synchronized boolean reload() {
        final boolean loaded = file.reload();
        current = file.value();
        return loaded;
    }

    static AcceleratedDamageConfig decode(final JsonElement document) {
        if (!document.isJsonObject()) {
            throw new JsonParseException("The document must be a JSON object");
        }
        final JsonObject object = document.getAsJsonObject();
        final AcceleratedDamageConfig config = new AcceleratedDamageConfig();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            final EnumAcceleratedDamageSetting setting =
                    EnumAcceleratedDamageSetting.byKey(entry.getKey());
            if (setting == null) {
                throw new JsonParseException("Unknown setting \"" + entry.getKey() + "\"");
            }
            final JsonElement value = entry.getValue();
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                throw new JsonParseException(
                        "Setting \"" + entry.getKey() + "\" must be true or false");
            }
            setting.set(config, value.getAsBoolean());
        }
        return config;
    }
}

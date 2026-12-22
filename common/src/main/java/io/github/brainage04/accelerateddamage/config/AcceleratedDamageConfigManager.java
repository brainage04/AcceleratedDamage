package io.github.brainage04.accelerateddamage.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/**
 * The global {@code accelerateddamage.json}. A file that fails to load keeps the settings in effect
 * and is not overwritten until a later reload succeeds, so changes made meanwhile apply for the
 * session only.
 */
public final class AcceleratedDamageConfigManager {
    public static final String FILE_NAME = "accelerateddamage.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file;
    private static boolean loaded;
    private static volatile AcceleratedDamageConfig current = new AcceleratedDamageConfig();

    private AcceleratedDamageConfigManager() {}

    public static synchronized void initialize(final Path configDirectory) {
        file = configDirectory.resolve(FILE_NAME);
        current = new AcceleratedDamageConfig();
        if (Files.exists(file)) {
            reload();
        } else {
            loaded = true;
            save();
        }
    }

    /** The settings in effect. Read it on every use: a reload replaces the instance. */
    public static AcceleratedDamageConfig config() {
        return current;
    }

    /** Changes one setting and saves it. Returns false when the save failed. */
    public static synchronized boolean set(
            final EnumAcceleratedDamageSetting setting, final boolean value) {
        setting.set(current, value);
        return loaded && save();
    }

    /** Re-reads the file. Returns false, keeping the settings in effect, when it fails to load. */
    public static synchronized boolean reload() {
        try {
            current = decode(JsonParser.parseString(Files.readString(file)));
            loaded = true;
        } catch (IOException | JsonParseException exception) {
            AcceleratedDamage.LOGGER.error("Could not load {}", file, exception);
            loaded = false;
        }
        return loaded;
    }

    private static boolean save() {
        final Path temporary = file.resolveSibling(FILE_NAME + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(temporary, GSON.toJson(current) + "\n");
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException exception) {
            AcceleratedDamage.LOGGER.error("Could not save {}", file, exception);
            return false;
        }
    }

    private static AcceleratedDamageConfig decode(final JsonElement document) {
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

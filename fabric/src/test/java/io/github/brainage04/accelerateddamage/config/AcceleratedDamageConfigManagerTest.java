package io.github.brainage04.accelerateddamage.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AcceleratedDamageConfigManagerTest {
    @TempDir Path directory;

    private Path file() {
        return this.directory.resolve(AcceleratedDamageConfigManager.FILE_NAME);
    }

    @Test
    void missingFileIsCreatedWithEverySettingOff() throws IOException {
        AcceleratedDamageConfigManager.initialize(this.directory);
        final String written = Files.readString(this.file());
        for (EnumAcceleratedDamageSetting setting : EnumAcceleratedDamageSetting.ALL) {
            assertFalse(setting.get(AcceleratedDamageConfigManager.config()));
            assertTrue(written.contains("\"" + setting.key() + "\": false"), written);
        }
    }

    @Test
    void everySettingIsSavedAndReadBackUnderItsOwnKey() {
        AcceleratedDamageConfigManager.initialize(this.directory);
        for (EnumAcceleratedDamageSetting changed : EnumAcceleratedDamageSetting.ALL) {
            assertTrue(AcceleratedDamageConfigManager.set(changed, true));
            AcceleratedDamageConfigManager.initialize(this.directory);
            for (EnumAcceleratedDamageSetting other : EnumAcceleratedDamageSetting.ALL) {
                assertEquals(
                        other == changed,
                        other.get(AcceleratedDamageConfigManager.config()),
                        other.key() + " after saving " + changed.key());
            }
            assertTrue(AcceleratedDamageConfigManager.set(changed, false));
        }
    }

    @Test
    void reloadAppliesAHandEditedFileAndDefaultsMissingKeys() throws IOException {
        AcceleratedDamageConfigManager.initialize(this.directory);
        AcceleratedDamageConfigManager.config().setDisableIFrames(true);
        Files.writeString(this.file(), "{\"instant_shoot\": true}");
        assertTrue(AcceleratedDamageConfigManager.reload());
        assertTrue(AcceleratedDamageConfigManager.config().instantShoot());
        assertFalse(AcceleratedDamageConfigManager.config().disableIFrames());
    }

    @Test
    void invalidDocumentsAreRejectedAndKeepTheSettingsInEffect() throws IOException {
        for (String invalid :
                new String[] {
                    "{broken",
                    "",
                    "null",
                    "[]",
                    "{\"instant_shoot\": \"yes\"}",
                    "{\"instant_shoot\": 1}",
                    "{\"instant_shoot\": null}",
                    "{\"instant_shot\": true}",
                    "{instant_shoot: true}",
                    "{\"instant_shoot\" = true}",
                    "{\"instant_shoot\": true} {}"
                }) {
            AcceleratedDamageConfigManager.initialize(this.directory);
            assertTrue(
                    AcceleratedDamageConfigManager.set(
                            EnumAcceleratedDamageSetting.DISABLE_I_FRAMES, true));
            Files.writeString(this.file(), invalid);
            assertFalse(AcceleratedDamageConfigManager.reload(), invalid);
            assertTrue(AcceleratedDamageConfigManager.config().disableIFrames(), invalid);
            Files.delete(this.file());
        }
    }

    @Test
    void unreadableFileIsNotOverwrittenUntilAReloadSucceeds() throws IOException {
        AcceleratedDamageConfigManager.initialize(this.directory);
        Files.writeString(this.file(), "{broken");
        assertFalse(AcceleratedDamageConfigManager.reload());
        assertFalse(
                AcceleratedDamageConfigManager.set(
                        EnumAcceleratedDamageSetting.INSTANT_SHOOT, true));
        assertTrue(
                AcceleratedDamageConfigManager.config().instantShoot(),
                "The change applies for the session");
        assertEquals("{broken", Files.readString(this.file()));

        Files.writeString(this.file(), "{}");
        assertTrue(AcceleratedDamageConfigManager.reload());
        assertTrue(
                AcceleratedDamageConfigManager.set(
                        EnumAcceleratedDamageSetting.INSTANT_SHOOT, true));
        assertTrue(Files.readString(this.file()).contains("\"instant_shoot\": true"));
    }

    @Test
    void reloadReplacesTheInstanceReadersFetchFromTheManager() throws IOException {
        AcceleratedDamageConfigManager.initialize(this.directory);
        final AcceleratedDamageConfig before = AcceleratedDamageConfigManager.config();
        Files.writeString(this.file(), "{\"faster_effect_ticking\": true}");
        assertTrue(AcceleratedDamageConfigManager.reload());
        assertTrue(AcceleratedDamageConfigManager.config().fasterEffectTicking());
        assertFalse(before.fasterEffectTicking());
    }
}

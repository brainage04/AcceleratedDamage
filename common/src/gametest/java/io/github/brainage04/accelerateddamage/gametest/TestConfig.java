package io.github.brainage04.accelerateddamage.gametest;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfig;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;

/** Sets the in-memory config for a scenario. Nothing here writes {@code accelerateddamage.json}. */
public final class TestConfig {
    private TestConfig() {}

    public static void setAll(
            final boolean disableIFrames,
            final boolean fasterEffectTicking,
            final boolean disableAttackCooldown,
            final boolean instantShoot) {
        final AcceleratedDamageConfig config = AcceleratedDamageConfigManager.config();
        config.setDisableIFrames(disableIFrames);
        config.setFasterEffectTicking(fasterEffectTicking);
        config.setDisableAttackCooldown(disableAttackCooldown);
        config.setInstantShoot(instantShoot);
    }
}

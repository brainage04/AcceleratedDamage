package io.github.brainage04.accelerateddamage;

import io.github.brainage04.accelerateddamage.command.AcceleratedDamageCommand;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import io.github.brainage04.accelerateddamage.util.EffectSyncTicker;
import io.github.brainage04.accelerateddamage.util.ServerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AcceleratedDamage {
    public static final String MOD_ID = "accelerateddamage";
    public static final String MOD_NAME = "AcceleratedDamage";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private AcceleratedDamage() {}

    public static void initialize(final IAcceleratedDamagePlatform platform) {
        LOGGER.info("{} initializing...", MOD_NAME);
        AcceleratedDamageConfigManager.initialize(platform.configDirectory());
        platform.registerServerStarted(ServerContext::set);
        platform.registerServerStopped(ServerContext::clear);
        platform.registerCommands(
                dispatcher ->
                        AcceleratedDamageCommand.initialize(
                                dispatcher, platform.settingsPermission()));
        EffectSyncTicker.initialize(platform);
        LOGGER.info("{} initialized.", MOD_NAME);
    }
}

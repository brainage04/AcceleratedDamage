package io.github.brainage04.accelerateddamage;

import io.github.brainage04.accelerateddamage.command.AcceleratedDamageCommand;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import io.github.brainage04.accelerateddamage.util.EffectSyncTicker;
import io.github.brainage04.accelerateddamage.util.ServerContext;
import io.github.brainage04.brainagelib.help.ServerModHelpEntry;
import io.github.brainage04.brainagelib.help.ServerModHelpRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AcceleratedDamage {
    public static final String MOD_ID = "accelerateddamage";
    public static final String MOD_NAME = "Accelerated Damage";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private AcceleratedDamage() {}

    public static void initialize(final IAcceleratedDamagePlatform platform) {
        LOGGER.info("{} initialising...", MOD_NAME);
        AcceleratedDamageConfigManager.initialize(platform.configDirectory());
        platform.registerServerStarted(ServerContext::set);
        platform.registerServerStopped(ServerContext::clear);
        platform.registerCommands(AcceleratedDamageCommand::initialize);
        EffectSyncTicker.initialize(platform);
        ServerModHelpRegistry.register(
                new ServerModHelpEntry(
                        MOD_ID,
                        MOD_NAME,
                        "Runs damage, healing and mob attack timers ten times faster, removes"
                                + " damage invincibility and the attack cooldown, and makes bows,"
                                + " crossbows and tridents fire without charging.",
                        "/accelerateddamage help",
                        "/accelerateddamage config"));
        LOGGER.info("{} initialised.", MOD_NAME);
    }
}

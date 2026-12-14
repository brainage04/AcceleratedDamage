package io.github.brainage04.accelerateddamage.command;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.config.EnumAcceleratedDamageSetting;
import io.github.brainage04.brainagelib.feedback.ModFeedback;
import io.github.brainage04.brainagelib.help.HelpPage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public final class AcceleratedDamageCommand {
    public static final String COMMAND_NAME = "accelerateddamage";
    private static final ModFeedback FEEDBACK = ModFeedback.create(AcceleratedDamage.MOD_NAME);
    private static final HelpPage HELP =
            HelpPage.create(FEEDBACK, COMMAND_NAME)
                    .heading("Operator commands:")
                    .line("/accelerateddamage config [status] – show every setting")
                    .line("/accelerateddamage config <setting> [status] – show one setting")
                    .line(
                            "/accelerateddamage config <setting> <enable|disable|toggle> – change"
                                    + " one setting and save it")
                    .line(
                            "/accelerateddamage config reload – re-read %s",
                            AcceleratedDamageConfigManager.FILE_NAME);

    private AcceleratedDamageCommand() {}

    public static void initialize(final CommandDispatcher<CommandSourceStack> dispatcher) {
        HELP.register(dispatcher);

        final LiteralArgumentBuilder<CommandSourceStack> config =
                literal("config")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(context -> showAll(context.getSource()))
                        .then(literal("status").executes(context -> showAll(context.getSource())))
                        .then(literal("reload").executes(context -> reload(context.getSource())));
        for (EnumAcceleratedDamageSetting setting : EnumAcceleratedDamageSetting.ALL) {
            config.then(
                    literal(setting.key())
                            .executes(context -> showOne(context.getSource(), setting))
                            .then(
                                    literal("status")
                                            .executes(
                                                    context ->
                                                            showOne(context.getSource(), setting)))
                            .then(
                                    literal("enable")
                                            .executes(
                                                    context ->
                                                            change(
                                                                    context.getSource(),
                                                                    setting,
                                                                    true)))
                            .then(
                                    literal("disable")
                                            .executes(
                                                    context ->
                                                            change(
                                                                    context.getSource(),
                                                                    setting,
                                                                    false)))
                            .then(
                                    literal("toggle")
                                            .executes(
                                                    context ->
                                                            change(
                                                                    context.getSource(),
                                                                    setting,
                                                                    !setting.get(
                                                                            AcceleratedDamageConfigManager
                                                                                    .config())))));
        }
        dispatcher.register(literal(COMMAND_NAME).then(config));
    }

    private static int showAll(final CommandSourceStack source) {
        FEEDBACK.neutral(source, "%s settings:", AcceleratedDamageConfigManager.FILE_NAME);
        for (EnumAcceleratedDamageSetting setting : EnumAcceleratedDamageSetting.ALL) {
            showOne(source, setting);
        }
        return 1;
    }

    private static int showOne(
            final CommandSourceStack source, final EnumAcceleratedDamageSetting setting) {
        return FEEDBACK.neutral(
                source,
                "%s is %s.",
                setting.key(),
                state(setting.get(AcceleratedDamageConfigManager.config())));
    }

    private static int change(
            final CommandSourceStack source,
            final EnumAcceleratedDamageSetting setting,
            final boolean enabled) {
        if (!AcceleratedDamageConfigManager.set(setting, enabled)) {
            return FEEDBACK.failure(
                    source,
                    "%s is %s for this session, but %s could not be saved.",
                    setting.key(),
                    state(enabled),
                    AcceleratedDamageConfigManager.FILE_NAME);
        }
        return FEEDBACK.success(source, "%s is now %s.", true, setting.key(), state(enabled));
    }

    private static int reload(final CommandSourceStack source) {
        if (!AcceleratedDamageConfigManager.reload()) {
            return FEEDBACK.failure(
                    source,
                    "Could not reload %s, the current settings were kept.",
                    AcceleratedDamageConfigManager.FILE_NAME);
        }
        FEEDBACK.success(source, "Reloaded %s.", false, AcceleratedDamageConfigManager.FILE_NAME);
        return showAll(source);
    }

    private static String state(final boolean enabled) {
        return enabled ? "enabled" : "disabled";
    }
}

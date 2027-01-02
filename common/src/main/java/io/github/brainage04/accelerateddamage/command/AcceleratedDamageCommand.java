package io.github.brainage04.accelerateddamage.command;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.config.EnumAcceleratedDamageSetting;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

public final class AcceleratedDamageCommand {
    public static final String COMMAND_NAME = "accelerateddamage";

    private AcceleratedDamageCommand() {}

    public static void initialize(
            final CommandDispatcher<CommandSourceStack> dispatcher,
            final Predicate<CommandSourceStack> permission) {
        final LiteralArgumentBuilder<CommandSourceStack> config =
                literal("config")
                        .requires(permission)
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

    /**
     * Operators and the owner of a single-player world. Not command blocks, signs and functions,
     * since one file applies to every world.
     */
    public static boolean mayConfigure(final CommandSourceStack source) {
        if (source.isSilent()) {
            return false; // Functions run silent (FunctionCommand.java:107).
        }
        final ServerPlayer player = source.getPlayer();
        if (player != null && source.withSource(player.commandSource()) == source) {
            return Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS).test(source)
                    || source.getServer().isSingleplayerOwner(player.nameAndId());
        }
        return source.getServer() != null
                && Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS).test(source);
    }

    private static void requireAllowed(final CommandSourceStack source)
            throws CommandSyntaxException {
        if (!mayConfigure(source)) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().create();
        }
    }

    private static int showAll(final CommandSourceStack source) throws CommandSyntaxException {
        requireAllowed(source);
        send(source, prefixed(ChatFormatting.GRAY, text("settings", "Settings:")));
        showEverySetting(source);
        return Command.SINGLE_SUCCESS;
    }

    private static void showEverySetting(final CommandSourceStack source) {
        for (EnumAcceleratedDamageSetting setting : EnumAcceleratedDamageSetting.ALL) {
            send(source, stateLine(setting).withStyle(ChatFormatting.GRAY));
        }
    }

    private static int showOne(
            final CommandSourceStack source, final EnumAcceleratedDamageSetting setting)
            throws CommandSyntaxException {
        requireAllowed(source);
        send(source, prefixed(ChatFormatting.GRAY, stateLine(setting)));
        return Command.SINGLE_SUCCESS;
    }

    private static int change(
            final CommandSourceStack source,
            final EnumAcceleratedDamageSetting setting,
            final boolean enabled)
            throws CommandSyntaxException {
        requireAllowed(source);
        if (!AcceleratedDamageConfigManager.set(setting, enabled)) {
            return fail(
                    source,
                    text(
                            "not_saved",
                            "%s is %s for this session, but %s could not be saved.",
                            setting.displayName(),
                            state(enabled),
                            AcceleratedDamageConfigManager.FILE_NAME));
        }
        source.sendSuccess(
                () ->
                        prefixed(
                                ChatFormatting.GREEN,
                                text(
                                        "changed",
                                        "%s is now %s.",
                                        setting.displayName(),
                                        state(enabled))),
                true);
        return Command.SINGLE_SUCCESS;
    }

    private static int reload(final CommandSourceStack source) throws CommandSyntaxException {
        requireAllowed(source);
        if (!AcceleratedDamageConfigManager.reload()) {
            return fail(
                    source,
                    text(
                            "reload_failed",
                            "Could not reload %s, the current settings were kept.",
                            AcceleratedDamageConfigManager.FILE_NAME));
        }
        send(
                source,
                prefixed(
                        ChatFormatting.GREEN,
                        text(
                                "reloaded",
                                "Reloaded %s.",
                                AcceleratedDamageConfigManager.FILE_NAME)));
        showEverySetting(source);
        return Command.SINGLE_SUCCESS;
    }

    private static MutableComponent stateLine(final EnumAcceleratedDamageSetting setting) {
        return text(
                "state",
                "%s: %s",
                setting.displayName(),
                state(setting.get(AcceleratedDamageConfigManager.config())));
    }

    private static Component state(final boolean enabled) {
        return enabled
                ? text("enabled", "On").withStyle(ChatFormatting.GREEN)
                : text("disabled", "Off").withStyle(ChatFormatting.RED);
    }

    /** Players may not have the mod, so every text carries its English. */
    private static MutableComponent text(
            final String key, final String english, final Object... arguments) {
        return Component.translatableWithFallback(
                AcceleratedDamage.MOD_ID + ".command.config." + key, english, arguments);
    }

    private static void send(final CommandSourceStack source, final Component message) {
        source.sendSuccess(() -> message, false);
    }

    private static int fail(final CommandSourceStack source, final MutableComponent text) {
        source.sendFailure(prefixed(ChatFormatting.RED, text));
        return 0;
    }

    private static Component prefixed(final ChatFormatting colour, final MutableComponent text) {
        return Component.literal("[" + AcceleratedDamage.MOD_NAME + "] ")
                .withStyle(ChatFormatting.GRAY)
                .append(text.withStyle(colour));
    }
}

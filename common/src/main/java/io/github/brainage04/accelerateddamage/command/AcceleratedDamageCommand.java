package io.github.brainage04.accelerateddamage.command;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.config.EnumAcceleratedDamageSetting;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class AcceleratedDamageCommand {
    public static final String COMMAND_NAME = "accelerateddamage";

    private AcceleratedDamageCommand() {}

    public static void initialize(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> config =
                literal("config")
                        .requires(AcceleratedDamageCommand::canConfigure)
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

    private static boolean canConfigure(final CommandSourceStack source) {
        if (Commands.LEVEL_ADMINS.check(source.permissions())) {
            return true;
        }
        final ServerPlayer player = source.getPlayer();
        // /execute as changes the entity, not the sender (CommandSourceStack.java:149-176).
        return player != null
                && !source.isSilent()
                && source.getServer().isSingleplayerOwner(player.nameAndId())
                && source.withSource(player.commandSource()) == source;
    }

    private static int showAll(final CommandSourceStack source) {
        send(
                source,
                ChatFormatting.YELLOW,
                AcceleratedDamageConfigManager.FILE_NAME + " settings:");
        for (EnumAcceleratedDamageSetting setting : EnumAcceleratedDamageSetting.ALL) {
            showOne(source, setting);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int showOne(
            final CommandSourceStack source, final EnumAcceleratedDamageSetting setting) {
        send(
                source,
                ChatFormatting.YELLOW,
                setting.key()
                        + " is "
                        + state(setting.get(AcceleratedDamageConfigManager.config()))
                        + ".");
        return Command.SINGLE_SUCCESS;
    }

    private static int change(
            final CommandSourceStack source,
            final EnumAcceleratedDamageSetting setting,
            final boolean enabled) {
        if (!AcceleratedDamageConfigManager.set(setting, enabled)) {
            return fail(
                    source,
                    setting.key()
                            + " is "
                            + state(enabled)
                            + " for this session, but "
                            + AcceleratedDamageConfigManager.FILE_NAME
                            + " could not be saved.");
        }
        source.sendSuccess(
                () ->
                        message(
                                ChatFormatting.GREEN,
                                setting.key() + " is now " + state(enabled) + "."),
                true);
        return Command.SINGLE_SUCCESS;
    }

    private static int reload(final CommandSourceStack source) {
        if (!AcceleratedDamageConfigManager.reload()) {
            return fail(
                    source,
                    "Could not reload "
                            + AcceleratedDamageConfigManager.FILE_NAME
                            + ", the current settings were kept.");
        }
        send(
                source,
                ChatFormatting.GREEN,
                "Reloaded " + AcceleratedDamageConfigManager.FILE_NAME + ".");
        return showAll(source);
    }

    private static String state(final boolean enabled) {
        return enabled ? "enabled" : "disabled";
    }

    private static void send(
            final CommandSourceStack source, final ChatFormatting colour, final String text) {
        source.sendSuccess(() -> message(colour, text), false);
    }

    private static int fail(final CommandSourceStack source, final String text) {
        source.sendFailure(message(ChatFormatting.RED, text));
        return 0;
    }

    private static Component message(final ChatFormatting colour, final String text) {
        return Component.literal("[" + AcceleratedDamage.MOD_NAME + "] ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(text).withStyle(colour));
    }
}

package io.github.brainage04.accelerateddamage.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.config.EnumAcceleratedDamageSetting;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;

public final class AcceleratedDamageConfigCommandScenarios {
    private static final String CONFIG = "accelerateddamage config ";
    private static final int SUCCESS = 1;
    private static final int FAILURE = 0;

    private AcceleratedDamageConfigCommandScenarios() {}

    public static void configCommandsChangeSettingsAndReload(final GameTestHelper context) {
        final MinecraftServer server = context.getLevel().getServer();
        final CommandDispatcher<CommandSourceStack> dispatcher =
                server.getCommands().getDispatcher();
        final CommandSourceStack operator =
                server.createCommandSourceStack()
                        .withPermission(PermissionSet.ALL_PERMISSIONS)
                        .withSuppressedOutput();
        final CommandSourceStack player =
                server.createCommandSourceStack()
                        .withPermission(PermissionSet.NO_PERMISSIONS)
                        .withSuppressedOutput();
        final RecordingSource output = new RecordingSource();
        final CommandSourceStack reader =
                server.createCommandSourceStack()
                        .withPermission(PermissionSet.ALL_PERMISSIONS)
                        .withSource(output);
        final Path directory = createTempDirectory();
        final Path file = directory.resolve(AcceleratedDamageConfigManager.FILE_NAME);
        try {
            AcceleratedDamageConfigManager.initialize(directory);
            for (EnumAcceleratedDamageSetting setting : EnumAcceleratedDamageSetting.ALL) {
                final String prefix = CONFIG + setting.key() + " ";
                for (String command : List.of(CONFIG + setting.key(), prefix + "status")) {
                    context.assertTrue(
                            run(dispatcher, reader, command) == SUCCESS
                                    && output.take()
                                            .equals(List.of(statusLine(setting, "disabled"))),
                            command + " must report the setting's state");
                }
                context.assertTrue(
                        run(dispatcher, operator, prefix + "enable") == SUCCESS
                                && setting.get(AcceleratedDamageConfigManager.config())
                                && read(file).contains(quoted(setting) + ": true"),
                        setting.key() + " enable must apply at once and be saved");
                context.assertTrue(
                        run(dispatcher, operator, prefix + "toggle") == SUCCESS
                                && !setting.get(AcceleratedDamageConfigManager.config())
                                && read(file).contains(quoted(setting) + ": false"),
                        setting.key() + " toggle must flip the setting and save it");
                context.assertTrue(
                        run(dispatcher, operator, prefix + "toggle") == SUCCESS
                                && run(dispatcher, operator, prefix + "disable") == SUCCESS
                                && !setting.get(AcceleratedDamageConfigManager.config()),
                        setting.key() + " disable must apply at once");
            }
            write(file, "{\"instant_shoot\": true}");
            context.assertTrue(
                    run(dispatcher, operator, CONFIG + "reload") == SUCCESS
                            && AcceleratedDamageConfigManager.config().instantShoot()
                            && !AcceleratedDamageConfigManager.config().disableIFrames(),
                    "reload must apply a hand-edited file to the running server");

            final List<String> everySetting =
                    EnumAcceleratedDamageSetting.ALL.stream()
                            .map(
                                    setting ->
                                            statusLine(
                                                    setting,
                                                    setting
                                                                    == EnumAcceleratedDamageSetting
                                                                            .INSTANT_SHOOT
                                                            ? "enabled"
                                                            : "disabled"))
                            .toList();
            for (String command : List.of(CONFIG.trim(), CONFIG + "status")) {
                context.assertTrue(
                        run(dispatcher, reader, command) == SUCCESS
                                && output.take().containsAll(everySetting),
                        command + " must list every setting with its state");
            }

            write(file, "{broken");
            context.assertTrue(
                    run(dispatcher, operator, CONFIG + "reload") == FAILURE
                            && AcceleratedDamageConfigManager.config().instantShoot(),
                    "a failed reload must report the failure and keep the settings");
            context.assertTrue(
                    run(dispatcher, operator, CONFIG + "instant_shoot disable") == FAILURE
                            && !AcceleratedDamageConfigManager.config().instantShoot()
                            && read(file).equals("{broken"),
                    "a change while the file is unreadable must apply for the session and leave"
                            + " the file alone");

            final List<String> suggested =
                    suggestions(dispatcher, operator, CONFIG).stream().sorted().toList();
            final List<String> expected =
                    Stream.concat(
                                    EnumAcceleratedDamageSetting.ALL.stream()
                                            .map(EnumAcceleratedDamageSetting::key),
                                    Stream.of("reload", "status"))
                            .sorted()
                            .toList();
            context.assertTrue(
                    suggested.equals(expected),
                    "config must suggest every setting, got " + suggested);
            context.assertTrue(
                    suggestions(dispatcher, operator, CONFIG + "instant_shoot ")
                            .containsAll(List.of("status", "enable", "disable", "toggle")),
                    "a setting must suggest status, enable, disable and toggle");
            context.assertTrue(
                    suggestions(dispatcher, player, CONFIG).isEmpty(),
                    "a player without permission must get no config suggestions");
            context.assertTrue(
                    refuses(dispatcher, player), "config must require operator permission");
            context.assertTrue(
                    refuses(dispatcher, player.withPermission(LevelBasedPermissionSet.GAMEMASTER)),
                    "command blocks and functions must not change settings every world shares");
            context.assertTrue(
                    !refuses(dispatcher, player.withPermission(LevelBasedPermissionSet.ADMIN)),
                    "an admin must be able to change settings");
        } finally {
            AcceleratedDamageConfigManager.initialize(
                    server.getServerDirectory().resolve("config"));
            TestConfig.setAll(false, false, false, false);
            deleteRecursively(directory);
        }
        context.succeed();
    }

    private static String statusLine(
            final EnumAcceleratedDamageSetting setting, final String state) {
        return "[AcceleratedDamage] " + setting.key() + " is " + state + ".";
    }

    private static final class RecordingSource implements CommandSource {
        private final List<String> lines = new ArrayList<>();

        private List<String> take() {
            final List<String> taken = List.copyOf(this.lines);
            this.lines.clear();
            return taken;
        }

        @Override
        public void sendSystemMessage(final Component message) {
            this.lines.add(message.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    private static boolean refuses(
            final CommandDispatcher<CommandSourceStack> dispatcher,
            final CommandSourceStack source) {
        try {
            dispatcher.execute(CONFIG + "instant_shoot enable", source);
            return false;
        } catch (CommandSyntaxException refusal) {
            return true;
        }
    }

    private static int run(
            final CommandDispatcher<CommandSourceStack> dispatcher,
            final CommandSourceStack source,
            final String command) {
        try {
            return dispatcher.execute(command, source);
        } catch (CommandSyntaxException exception) {
            throw new IllegalStateException("Command failed to parse: " + command, exception);
        }
    }

    private static Path createTempDirectory() {
        try {
            return Files.createTempDirectory("accelerateddamage-config-test");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static String read(final Path file) {
        try {
            return Files.readString(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void write(final Path file, final String content) {
        try {
            Files.writeString(file, content);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static String quoted(final EnumAcceleratedDamageSetting setting) {
        return "\"" + setting.key() + "\"";
    }

    private static List<String> suggestions(
            final CommandDispatcher<CommandSourceStack> dispatcher,
            final CommandSourceStack source,
            final String input) {
        return dispatcher
                .getCompletionSuggestions(dispatcher.parse(input, source))
                .join()
                .getList()
                .stream()
                .map(Suggestion::getText)
                .toList();
    }

    private static void deleteRecursively(final Path directory) {
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}

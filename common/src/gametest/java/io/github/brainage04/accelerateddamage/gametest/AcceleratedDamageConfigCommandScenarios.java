package io.github.brainage04.accelerateddamage.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.config.EnumAcceleratedDamageSetting;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.ServerPlayerSuggestionContext;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;

public final class AcceleratedDamageConfigCommandScenarios {
    private static final String CONFIG = "accelerateddamage config ";
    private static final String PREFIX = "[AcceleratedDamage] ";
    private static final int SUCCESS = 1;
    private static final int FAILURE = 0;

    private AcceleratedDamageConfigCommandScenarios() {}

    public static void configCommandsChangeSettingsAndReload(final GameTestHelper context) {
        final MinecraftServer server = context.getLevel().getServer();
        final CommandSourceStack operator =
                server.createCommandSourceStack().withPermission(PermissionSet.ALL_PERMISSIONS);
        final CommandSourceStack player =
                server.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
        final RecordingSource output = new RecordingSource();
        final CommandSourceStack reader =
                server.createCommandSourceStack()
                        .withPermission(PermissionSet.ALL_PERMISSIONS)
                        .withSource(output);
        final Path directory = createTempDirectory();
        final Path file = directory.resolve(AcceleratedDamageConfigManager.FILE_NAME);
        final ServerPlayer testPlayer = TestPlayers.join(context);
        try {
            AcceleratedDamageConfigManager.initialize(directory);
            for (EnumAcceleratedDamageSetting setting : EnumAcceleratedDamageSetting.ALL) {
                final String prefix = CONFIG + setting.key() + " ";
                for (String command : List.of(CONFIG + setting.key(), prefix + "status")) {
                    context.assertTrue(
                            run(reader, command) == SUCCESS
                                    && output.take()
                                            .equals(List.of(PREFIX + stateLine(setting, "On"))),
                            command + " must report the setting's state");
                }
                context.assertTrue(
                        run(reader, prefix + "disable") == SUCCESS
                                && output.take()
                                        .equals(
                                                List.of(
                                                        PREFIX
                                                                + setting.displayName().getString()
                                                                + " is now Off."))
                                && !setting.get(AcceleratedDamageConfigManager.config())
                                && read(file).contains(quoted(setting) + ": false"),
                        setting.key() + " disable must apply at once and be saved");
                context.assertTrue(
                        run(operator, prefix + "toggle") == SUCCESS
                                && setting.get(AcceleratedDamageConfigManager.config())
                                && read(file).contains(quoted(setting) + ": true"),
                        setting.key() + " toggle must flip the setting and save it");
                context.assertTrue(
                        run(operator, prefix + "toggle") == SUCCESS
                                && !setting.get(AcceleratedDamageConfigManager.config())
                                && read(file).contains(quoted(setting) + ": false"),
                        setting.key() + " a second toggle must flip the setting back");
                context.assertTrue(
                        run(operator, prefix + "enable") == SUCCESS
                                && setting.get(AcceleratedDamageConfigManager.config())
                                && read(file).contains(quoted(setting) + ": true"),
                        setting.key() + " enable must apply at once and be saved");
            }
            write(file, "{\"instant_shoot\": false}");
            context.assertTrue(
                    run(reader, CONFIG + "reload") == SUCCESS
                            && !AcceleratedDamageConfigManager.config().instantShoot()
                            && AcceleratedDamageConfigManager.config().disableIFrames(),
                    "reload must apply a hand-edited file to the running server");

            final List<String> reloadLines = output.take();
            final List<String> everySetting =
                    EnumAcceleratedDamageSetting.ALL.stream()
                            .map(
                                    setting ->
                                            stateLine(
                                                    setting,
                                                    setting
                                                                    == EnumAcceleratedDamageSetting
                                                                            .INSTANT_SHOOT
                                                            ? "Off"
                                                            : "On"))
                            .toList();
            context.assertTrue(
                    reloadLines.equals(
                            under(PREFIX + "Reloaded accelerateddamage.json.", everySetting)),
                    "reload must list every setting under one prefix, got " + reloadLines);
            for (String command : List.of(CONFIG.trim(), CONFIG + "status")) {
                context.assertTrue(
                        run(reader, command) == SUCCESS
                                && output.take().equals(under(PREFIX + "Settings:", everySetting)),
                        command + " must list every setting with its state under one prefix");
            }

            write(file, "{broken");
            context.assertTrue(
                    run(reader, CONFIG + "reload") == FAILURE
                            && !AcceleratedDamageConfigManager.config().instantShoot(),
                    "a failed reload must report the failure and keep the settings");
            context.assertTrue(
                    run(reader, CONFIG + "instant_shoot enable") == FAILURE
                            && AcceleratedDamageConfigManager.config().instantShoot()
                            && read(file).equals("{broken"),
                    "a change while the file is unreadable must apply for the session and leave"
                            + " the file alone");
            assertTextsMatchLanguageFile(context, output.translations);

            context.assertTrue(
                    suggestions(testPlayer, CONFIG).isEmpty(),
                    "a player without permission must get no config suggestions");
            server.getPlayerList()
                    .op(
                            testPlayer.nameAndId(),
                            Optional.of(LevelBasedPermissionSet.GAMEMASTER),
                            Optional.empty());
            final List<String> suggested =
                    suggestions(testPlayer, CONFIG).stream().sorted().toList();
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
                    suggestions(testPlayer, CONFIG + "instant_shoot ")
                            .containsAll(List.of("status", "enable", "disable", "toggle")),
                    "a setting must suggest status, enable, disable and toggle");
            context.assertTrue(refuses(player), "config must require operator permission");
            context.assertTrue(
                    refuses(player.withPermission(LevelBasedPermissionSet.GAMEMASTER)),
                    "command blocks and functions must not change settings every world shares");
            context.assertTrue(
                    !refuses(player.withPermission(LevelBasedPermissionSet.OWNER)),
                    "the console must be able to change settings");
        } finally {
            server.getPlayerList().deop(testPlayer.nameAndId());
            server.getPlayerList().remove(testPlayer);
            AcceleratedDamageConfigManager.initialize(
                    server.getServerDirectory().resolve("config"));
            TestConfig.setAll(false, false, false, false);
            deleteRecursively(directory);
        }
        context.succeed();
    }

    private static String stateLine(
            final EnumAcceleratedDamageSetting setting, final String state) {
        return setting.displayName().getString() + ": " + state;
    }

    private static List<String> under(final String heading, final List<String> lines) {
        return Stream.concat(Stream.of(heading), lines.stream()).toList();
    }

    /** A client with the mod reads the language file, one without it the English in the message. */
    private static void assertTextsMatchLanguageFile(
            final GameTestHelper context, final Map<String, String> sent) {
        final JsonObject language;
        try (InputStream stream =
                        AcceleratedDamageConfigManager.class.getResourceAsStream(
                                "/assets/accelerateddamage/lang/en_us.json");
                Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            language = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        final Map<String, String> written = new TreeMap<>();
        language.entrySet()
                .forEach(entry -> written.put(entry.getKey(), entry.getValue().getAsString()));
        context.assertTrue(
                written.equals(sent),
                "en_us.json must hold exactly the texts the command sends, got " + sent);
    }

    private static final class RecordingSource implements CommandSource {
        private final List<String> lines = new ArrayList<>();
        private final Map<String, String> translations = new TreeMap<>();

        private List<String> take() {
            final List<String> taken = List.copyOf(this.lines);
            this.lines.clear();
            return taken;
        }

        @Override
        public void sendSystemMessage(final Component message) {
            this.lines.add(message.getString());
            this.collect(message);
        }

        private void collect(final Component message) {
            if (message.getContents() instanceof TranslatableContents contents) {
                this.translations.put(contents.getKey(), contents.getFallback());
                for (Object argument : contents.getArgs()) {
                    if (argument instanceof Component component) {
                        this.collect(component);
                    }
                }
            }
            message.getSiblings().forEach(this::collect);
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

    private static boolean refuses(final CommandSourceStack source) {
        try {
            execute(source, CONFIG + "instant_shoot enable");
            return false;
        } catch (CommandSyntaxException refusal) {
            return true;
        }
    }

    private static int run(final CommandSourceStack source, final String command) {
        try {
            return execute(source, command);
        } catch (CommandSyntaxException exception) {
            throw new IllegalStateException("Command failed to parse: " + command, exception);
        }
    }

    private static int execute(final CommandSourceStack source, final String command)
            throws CommandSyntaxException {
        return source.getServer()
                .getCommands()
                .parseBox()
                .parse(command, ParseContext.of(source))
                .unpack()
                .executeAll(source, (context, success, result) -> {});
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

    private static List<String> suggestions(final ServerPlayer player, final String input) {
        return player
                .level()
                .getServer()
                .getCommands()
                .suggestionBox()
                .parse(input, new ServerPlayerSuggestionContext(player))
                .computeSuggestions()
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

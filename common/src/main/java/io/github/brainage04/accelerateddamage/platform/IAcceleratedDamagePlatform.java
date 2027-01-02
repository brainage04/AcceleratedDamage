package io.github.brainage04.accelerateddamage.platform;

import com.mojang.brigadier.CommandDispatcher;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;

public interface IAcceleratedDamagePlatform {
    Path configDirectory();

    void registerCommands(Consumer<CommandDispatcher<CommandSourceStack>> callback);

    void registerServerStarted(Consumer<MinecraftServer> callback);

    void registerServerStopped(Consumer<MinecraftServer> callback);

    void registerEndServerTick(Consumer<MinecraftServer> callback);

    Predicate<CommandSourceStack> settingsPermission();
}

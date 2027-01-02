package io.github.brainage04.accelerateddamage.forge;

import com.mojang.brigadier.CommandDispatcher;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.command.AcceleratedDamageCommand;
import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(AcceleratedDamage.MOD_ID)
public final class AcceleratedDamageForge implements IAcceleratedDamagePlatform {
    public AcceleratedDamageForge() {
        AcceleratedDamage.initialize(this);
    }

    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void registerCommands(final Consumer<CommandDispatcher<CommandSourceStack>> callback) {
        RegisterCommandsEvent.BUS.addListener(event -> callback.accept(event.getDispatcher()));
    }

    @Override
    public void registerServerStarted(final Consumer<MinecraftServer> callback) {
        ServerStartedEvent.BUS.addListener(event -> callback.accept(event.getServer()));
    }

    @Override
    public void registerServerStopped(final Consumer<MinecraftServer> callback) {
        ServerStoppedEvent.BUS.addListener(event -> callback.accept(event.getServer()));
    }

    @Override
    public void registerEndServerTick(final Consumer<MinecraftServer> callback) {
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> callback.accept(event.server()));
    }

    @Override
    public Predicate<CommandSourceStack> settingsPermission() {
        return new ForgePermissionPredicate<>(
                supplier -> {
                    if (supplier instanceof CommandSourceStack source) {
                        return AcceleratedDamageCommand.mayConfigure(source);
                    }
                    if (supplier instanceof IParseContextSourceExtension extension) {
                        final CommandSourceStack source =
                                extension.accelerateddamage$commandSource();
                        if (source != null) {
                            return AcceleratedDamageCommand.mayConfigure(source);
                        }
                        final ServerPlayer player = extension.accelerateddamage$player();
                        if (player != null) {
                            return AcceleratedDamageCommand.mayConfigure(
                                    player.createCommandSourceStack());
                        }
                    }
                    if (supplier instanceof SuggestionContext suggestion
                            && suggestion.entity() instanceof ServerPlayer player) {
                        return AcceleratedDamageCommand.mayConfigure(
                                player.createCommandSourceStack());
                    }
                    return Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)
                            .test(supplier);
                });
    }
}

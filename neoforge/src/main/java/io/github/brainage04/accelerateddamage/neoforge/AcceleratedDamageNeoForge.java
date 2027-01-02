package io.github.brainage04.accelerateddamage.neoforge;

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
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.permission.handler.NeoPermissionProviderCheck;

@Mod(AcceleratedDamage.MOD_ID)
public final class AcceleratedDamageNeoForge implements IAcceleratedDamagePlatform {
    public AcceleratedDamageNeoForge(final IEventBus modBus) {
        AcceleratedDamage.initialize(this);
    }

    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void registerCommands(final Consumer<CommandDispatcher<CommandSourceStack>> callback) {
        NeoForge.EVENT_BUS.addListener(
                (RegisterCommandsEvent event) -> callback.accept(event.getDispatcher()));
    }

    @Override
    public void registerServerStarted(final Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(
                (ServerStartedEvent event) -> callback.accept(event.getServer()));
    }

    @Override
    public void registerServerStopped(final Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(
                (ServerStoppedEvent event) -> callback.accept(event.getServer()));
    }

    @Override
    public void registerEndServerTick(final Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(
                (ServerTickEvent.Post event) -> callback.accept(event.getServer()));
    }

    @Override
    public Predicate<CommandSourceStack> settingsPermission() {
        return new NeoPermissionProviderCheck<>(
                supplier -> {
                    if (supplier instanceof CommandSourceStack source) {
                        return AcceleratedDamageCommand.mayConfigure(source);
                    }
                    if (supplier instanceof ParseContext.Simple simple) {
                        final ServerPlayer player = simple.player();
                        if (player != null) {
                            return Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)
                                            .test(supplier)
                                    || player.level()
                                            .getServer()
                                            .isSingleplayerOwner(player.nameAndId());
                        }
                        return Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)
                                .test(supplier);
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

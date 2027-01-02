package io.github.brainage04.accelerateddamage.fabric;

import com.mojang.brigadier.CommandDispatcher;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.command.AcceleratedDamageCommand;
import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class AcceleratedDamageFabric implements ModInitializer, IAcceleratedDamagePlatform {
    @Override
    public void onInitialize() {
        AcceleratedDamage.initialize(this);
    }

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public void registerCommands(final Consumer<CommandDispatcher<CommandSourceStack>> callback) {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> callback.accept(dispatcher));
    }

    @Override
    public void registerServerStarted(final Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STARTED.register(callback::accept);
    }

    @Override
    public void registerServerStopped(final Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STOPPED.register(callback::accept);
    }

    @Override
    public void registerEndServerTick(final Consumer<MinecraftServer> callback) {
        ServerTickEvents.END_SERVER_TICK.register(callback::accept);
    }

    @Override
    public Predicate<CommandSourceStack> settingsPermission() {
        return PermissionPredicates.custom(
                context -> {
                    final CommandSourceStack source =
                            context.get(PermissionContext.COMMAND_SOURCE_STACK);
                    if (source != null) {
                        return AcceleratedDamageCommand.mayConfigure(source);
                    }
                    if (context.get(PermissionContext.ENTITY) instanceof ServerPlayer player) {
                        return AcceleratedDamageCommand.mayConfigure(
                                player.createCommandSourceStack());
                    }
                    return false;
                },
                false);
    }
}

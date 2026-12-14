package io.github.brainage04.accelerateddamage.neoforge;

import com.mojang.brigadier.CommandDispatcher;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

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
}

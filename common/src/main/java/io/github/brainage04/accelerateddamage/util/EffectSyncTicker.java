package io.github.brainage04.accelerateddamage.util;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

public final class EffectSyncTicker {
    private EffectSyncTicker() {}

    public static void initialize(final IAcceleratedDamagePlatform platform) {
        platform.registerEndServerTick(EffectSyncTicker::syncEffects);
    }

    /// The client counts an effect down once per tick while the accelerated server counts it down
    /// ten times, so between resends the client's copy runs up to 90 ticks ahead of the server's.
    /// Resending every ten server ticks keeps that drift bounded.
    static boolean shouldSync(final int tickCount, final boolean fasterEffectTicking) {
        return tickCount % VirtualTime.ACCELERATION == 0 && fasterEffectTicking;
    }

    private static void syncEffects(final MinecraftServer server) {
        if (!shouldSync(
                server.getTickCount(),
                AcceleratedDamageConfigManager.config().fasterEffectTicking())) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            for (MobEffectInstance effect : player.getActiveEffects()) {
                player.connection.send(
                        new ClientboundUpdateMobEffectPacket(player.getId(), effect, true));
            }
        }
    }
}

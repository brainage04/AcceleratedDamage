package io.github.brainage04.accelerateddamage.util;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

public final class EffectSyncTicker {
    private static boolean wasFasterEffectTicking;

    private EffectSyncTicker() {}

    public static void initialize(final IAcceleratedDamagePlatform platform) {
        platform.registerEndServerTick(EffectSyncTicker::syncEffects);
        platform.registerServerStopped(server -> wasFasterEffectTicking = false);
    }

    /// The client counts an effect down once per tick while the accelerated server counts it down
    /// ten times, so between resends the client's copy runs up to 90 ticks ahead of the server's.
    /// Resending every ten server ticks keeps that drift bounded, and one resend after the setting
    /// turns off removes it.
    static boolean shouldSync(
            final int tickCount,
            final boolean fasterEffectTicking,
            final boolean wasFasterEffectTicking) {
        return fasterEffectTicking
                ? tickCount % VirtualTime.ACCELERATION == 0
                : wasFasterEffectTicking;
    }

    private static void syncEffects(final MinecraftServer server) {
        final boolean fasterEffectTicking =
                AcceleratedDamageConfigManager.config().fasterEffectTicking();
        final boolean sync =
                shouldSync(server.getTickCount(), fasterEffectTicking, wasFasterEffectTicking);
        wasFasterEffectTicking = fasterEffectTicking;
        if (!sync) {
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

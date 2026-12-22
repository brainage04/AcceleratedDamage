package io.github.brainage04.accelerateddamage.gametest;

import io.github.brainage04.accelerateddamage.util.EffectSyncTicker;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class AcceleratedDamageEffectSyncScenarios {
    private static final int EFFECT_TICKS = 600;

    private AcceleratedDamageEffectSyncScenarios() {}

    public static void turningAccelerationOffResendsActiveEffects(final GameTestHelper context) {
        final MinecraftServer server = context.getLevel().getServer();
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        final ServerPlayer player = TestPlayers.join(context, connection);
        try {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS));
            TestConfig.setAll(false, true, false, false);
            EffectSyncTicker.syncEffects(server);
            player.getEffect(MobEffects.SPEED).tickServer(context.getLevel(), player, () -> {});
            final int remaining = player.getEffect(MobEffects.SPEED).getDuration();
            context.assertTrue(
                    remaining < EFFECT_TICKS - 1,
                    "Setup must put the server's countdown ahead of a vanilla client's");

            channel.outboundMessages().clear();
            TestConfig.setAll(false, false, false, false);
            EffectSyncTicker.syncEffects(server);
            context.assertValueEqual(
                    speedDurationsSent(channel, player),
                    List.of(remaining),
                    "durations sent when the setting turns off");

            channel.outboundMessages().clear();
            EffectSyncTicker.syncEffects(server);
            context.assertValueEqual(
                    speedDurationsSent(channel, player),
                    List.of(),
                    "durations sent once the setting is off");
        } finally {
            TestConfig.setAll(false, false, false, false);
            server.getPlayerList().remove(player);
        }
        context.succeed();
    }

    private static List<Integer> speedDurationsSent(
            final EmbeddedChannel channel, final ServerPlayer player) {
        return channel.outboundMessages().stream()
                .filter(ClientboundUpdateMobEffectPacket.class::isInstance)
                .map(ClientboundUpdateMobEffectPacket.class::cast)
                .filter(packet -> packet.getEntityId() == player.getId())
                .filter(packet -> packet.getEffect().equals(MobEffects.SPEED))
                .map(ClientboundUpdateMobEffectPacket::getEffectDurationTicks)
                .toList();
    }
}

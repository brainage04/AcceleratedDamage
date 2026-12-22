package io.github.brainage04.accelerateddamage;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.recording.AcceleratedDamageShowcase;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Films the showcase ({@link AcceleratedDamageShowcase}), which compares each setting off and on,
 * and then checks that the client shows an accelerated effect's real remaining time.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class AcceleratedDamageClientGameTest implements FabricClientGameTest {
    private static final int EFFECT_TICKS = 600;
    private static final int WATCHED_TICKS = 40;
    private static final int MOST_DRIFT_TICKS = 20;

    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                AcceleratedDamageShowcase.serverProperties(),
                "Accelerated Damage complete showcase GameTest",
                server -> server.runOnServer(AcceleratedDamageShowcase::buildStage),
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    AcceleratedDamageShowcase.film(context, server);
                    assertClientEffectDurationSynchronized(context, server);
                });
    }

    private static void assertClientEffectDurationSynchronized(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        server.runOnServer(
                current -> {
                    AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
                    player(current)
                            .addEffect(new MobEffectInstance(MobEffects.SPEED, EFFECT_TICKS, 0));
                });
        context.waitTicks(WATCHED_TICKS);
        final int serverDuration =
                server.computeOnServer(
                        current -> duration(player(current).getEffect(MobEffects.SPEED)));
        final int clientDuration =
                context.computeOnClient(
                        client -> duration(client.player.getEffect(MobEffects.SPEED)));
        server.runOnServer(
                current -> {
                    player(current).removeEffect(MobEffects.SPEED);
                    AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
                });
        if (Math.abs(serverDuration - clientDuration) > MOST_DRIFT_TICKS) {
            throw new AssertionError(
                    "The client must show the effect's real remaining time: server "
                            + serverDuration
                            + ", client "
                            + clientDuration);
        }
    }

    private static int duration(final MobEffectInstance effect) {
        if (effect == null) {
            throw new AssertionError("The player must still have the speed effect");
        }
        return effect.getDuration();
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }
}

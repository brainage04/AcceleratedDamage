package io.github.brainage04.accelerateddamage;

import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/// What a vanilla client shows of the attack cooldown while {@code disable_attack_cooldown} is on.
///
/// <p>The client is a real client connected to a dedicated server. Everything this test reads comes
/// from the client's own {@code LocalPlayer} ({@code getAttackStrengthScale}, which is what the
/// crosshair indicator draws, {@code Hud.java:449}, and {@code getItemSwapScale}, which is what the
/// first-person hand's height follows, {@code FirstPersonHandsAndItems.java:44}), after a swing
/// made with the real attack key. The mod does nothing on the client: its player rules test for a
/// {@link ServerLevel}, and the client player's level is a {@code ClientLevel}.
public final class AcceleratedDamageCooldownBarClientGameTest implements FabricClientGameTest {
    /// A weapon the vanilla cooldown makes the player wait for (12.5 ticks for the sword, 33 for
    /// the mace), long enough that a swing with the rule off leaves the indicator visibly
    /// part-filled.
    private static final int SWING_READINGS = 6;

    private static final int COOLDOWN_SETTLE_TICKS = 40;
    private static final double TARGET_DISTANCE = 2.0;
    private static final int SCREENSHOT_AFTER_SWING_TICKS = 2;

    @Override
    public void runTest(ClientGameTestContext context) {
        // A recording run records one session, the showcase film's: starting a second one fails
        // with "A recording session is already starting or finished"
        // (ClientGameTestRecordingSession.java:67).
        if (ClientGameTestRecordingSession.isEnabled()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                "Attack cooldown bar GameTest",
                server -> server.runOnServer(AcceleratedDamageCooldownBarClientGameTest::setRules),
                server -> {
                    ClientGameTestWaits.waitForChunkWindow(context, 2, 200);
                    ClientGameTestWaits.waitForRenderSettled(context, 4, 200);
                    int targetId = server.computeOnServer(current -> prepare(current));
                    try {
                        swingWith(context, server, targetId, Items.IRON_SWORD, false, "rule-off");
                        swingWith(context, server, targetId, Items.IRON_SWORD, true, "rule-on");
                        swingWith(context, server, targetId, Items.MACE, true, "rule-on-mace");
                        switchHeldItem(context, server, Items.IRON_SWORD, Items.MACE);
                        swingWith(
                                context,
                                server,
                                targetId,
                                Items.IRON_SWORD,
                                false,
                                "rule-off-again");
                    } finally {
                        server.runOnServer(AcceleratedDamageCooldownBarClientGameTest::setRules);
                    }
                });
    }

    private static void setRules(MinecraftServer server) {
        setRules(server, false);
    }

    private static void setRules(MinecraftServer server, boolean disableAttackCooldown) {
        GameRules rules = server.overworld().getGameRules();
        rules.set(ModGameRules.DISABLE_ATTACK_COOLDOWN, disableAttackCooldown, server);
    }

    /// The target is a no-AI pig two blocks in front of the player, who faces it.
    private static int prepare(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        ServerLevel level = server.overworld();
        Pig pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        if (pig == null) {
            throw new AssertionError("Expected to create the target pig");
        }
        Vec3 position = player.position().add(0.0, 0.0, TARGET_DISTANCE);
        pig.setPos(position.x, position.y, position.z);
        pig.setNoAi(true);
        pig.setPermanentlyInvulnerable(true);
        pig.setPersistenceRequired();
        level.addFreshEntity(pig);
        return pig.getId();
    }

    /// One scene: the player holds {@code held}, waits until vanilla's cooldown would be over,
    /// swings once at the pig and the client's charge is read on each of the next ticks.
    private static void swingWith(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            int targetId,
            Item held,
            boolean disableAttackCooldown,
            String scene) {
        server.runOnServer(
                current -> {
                    setRules(current, disableAttackCooldown);
                    ServerPlayer player = current.getPlayerList().getPlayers().getFirst();
                    player.getInventory().setItem(0, new ItemStack(held));
                    selectSlot(player, 0);
                });
        context.waitFor(
                client -> client.player != null && client.player.getMainHandItem().is(held));
        context.waitTicks(COOLDOWN_SETTLE_TICKS);

        ClientGameTestPlayerActions.lookAt(
                context,
                server.computeOnServer(
                        current -> current.overworld().getEntity(targetId).getEyePosition()));
        ClientGameTestPlayerActions.attackEntity(context, targetId);

        List<Float> charges = new ArrayList<>();
        List<Float> swapScales = new ArrayList<>();
        float delay = -1.0F;
        float attackSpeed = -1.0F;
        for (int tick = 1; tick <= SWING_READINGS; tick++) {
            if (tick == SCREENSHOT_AFTER_SWING_TICKS) {
                context.takeScreenshot("cooldown-bar-" + scene);
            }
            float[] reading =
                    context.computeOnClient(
                            client ->
                                    new float[] {
                                        client.player.getAttackStrengthScale(0.0F),
                                        client.player.getItemSwapScale(1.0F),
                                        client.player.getCurrentItemAttackStrengthDelay(),
                                        (float)
                                                client.player.getAttributeValue(
                                                        net.minecraft.world.entity.ai.attributes
                                                                .Attributes.ATTACK_SPEED)
                                    });
            charges.add(reading[0]);
            swapScales.add(reading[1]);
            delay = reading[2];
            attackSpeed = reading[3];
            context.waitTick();
        }
        System.out.println(
                "AD_COOLDOWNBAR "
                        + scene
                        + " held="
                        + held
                        + " attackSpeed="
                        + attackSpeed
                        + " delay="
                        + delay
                        + " charges="
                        + charges
                        + " swapScales="
                        + swapScales);

        float finalDelay = delay;
        if (disableAttackCooldown) {
            require(
                    charges.stream().allMatch(charge -> charge >= 1.0F),
                    () ->
                            scene
                                    + ": expected the client's attack charge to stay full after a swing, it read "
                                    + charges);
            require(
                    swapScales.stream().allMatch(scale -> scale >= 1.0F),
                    () ->
                            scene
                                    + ": expected the client's hand to stay raised after a swing, its swap scale read "
                                    + swapScales);
            require(
                    delay <= 1.0F,
                    () ->
                            scene
                                    + ": expected an attack delay of one tick or less, it is "
                                    + finalDelay);
        } else {
            require(
                    charges.stream().anyMatch(charge -> charge < 0.5F),
                    () ->
                            scene
                                    + ": expected vanilla's attack charge to dip after a swing, it read "
                                    + charges);
            require(
                    delay > 5.0F,
                    () ->
                            scene
                                    + ": expected a vanilla attack delay over five ticks, it is "
                                    + finalDelay);
        }
    }

    /// The first client tick after the held item changes: vanilla resets the ticker after it has
    /// advanced it (Player.java:270-275, 26.3), so the charge reads 0 for that one tick whatever
    /// the attack speed is. The test pins that the empty bar lasts one tick and nothing more.
    private static void switchHeldItem(
            ClientGameTestContext context, TestDedicatedServerContext server, Item from, Item to) {
        server.runOnServer(
                current -> {
                    setRules(current, true);
                    ServerPlayer player = current.getPlayerList().getPlayers().getFirst();
                    player.getInventory().setItem(0, new ItemStack(from));
                    player.getInventory().setItem(1, new ItemStack(to));
                    selectSlot(player, 0);
                });
        context.waitFor(
                client -> client.player != null && client.player.getMainHandItem().is(from));
        context.waitTicks(COOLDOWN_SETTLE_TICKS);
        server.runOnServer(
                current -> selectSlot(current.getPlayerList().getPlayers().getFirst(), 1));
        List<Float> charges = new ArrayList<>();
        List<Float> swapScales = new ArrayList<>();
        context.waitFor(client -> client.player.getMainHandItem().is(to));
        for (int tick = 0; tick < SWING_READINGS; tick++) {
            float[] reading =
                    context.computeOnClient(
                            client ->
                                    new float[] {
                                        client.player.getAttackStrengthScale(0.0F),
                                        client.player.getItemSwapScale(1.0F)
                                    });
            charges.add(reading[0]);
            swapScales.add(reading[1]);
            context.waitTick();
        }
        System.out.println(
                "AD_COOLDOWNBAR switch "
                        + from
                        + "->"
                        + to
                        + " charges="
                        + charges
                        + " swapScales="
                        + swapScales);
        long emptyReadings = charges.stream().filter(charge -> charge < 1.0F).count();
        require(
                emptyReadings <= 1,
                () ->
                        "Expected the attack bar to be empty for at most the one tick in which the"
                                + " client resets it after the held item changes, it read "
                                + charges);
        require(
                swapScales.stream().allMatch(scale -> scale >= 1.0F),
                () ->
                        "Expected the hand to stay raised after a switch, its swap scale read "
                                + swapScales);
    }

    /// The client learns the selected slot only from this packet, so a slot chosen on the server
    /// alone leaves the client holding the old item.
    private static void selectSlot(ServerPlayer player, int slot) {
        player.getInventory().setSelectedSlot(slot);
        player.connection.send(new ClientboundSetHeldSlotPacket(slot));
    }

    private static void require(boolean condition, Supplier<String> message) {
        if (!condition) {
            throw new AssertionError(message.get());
        }
    }
}

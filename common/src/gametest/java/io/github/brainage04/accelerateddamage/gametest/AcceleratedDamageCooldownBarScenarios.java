package io.github.brainage04.accelerateddamage.gametest;

import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import java.util.List;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * With {@code disable_attack_cooldown} on, a vanilla client must compute an attack delay of at most
 * one tick for every held item, so its attack indicator and hand animation never show a cooldown
 * the server does not enforce. The client computes it from the attribute snapshots the server sends
 * for the player ({@code ClientPacketListener.java:2358-2382}, 26.3), so each assertion rebuilds
 * the client's attribute map from the packet the server would send.
 */
public final class AcceleratedDamageCooldownBarScenarios {
    /**
     * A delay of one tick or less leaves the client's charge full on the first tick after a swing.
     */
    private static final float FULL_CHARGE_DELAY_TICKS = 1.0F;

    private static final List<ItemStack> HELD_ITEMS =
            List.of(
                    ItemStack.EMPTY,
                    new ItemStack(Items.IRON_SWORD),
                    new ItemStack(Items.MACE),
                    new ItemStack(Items.NETHERITE_SPEAR));

    private AcceleratedDamageCooldownBarScenarios() {}

    public static void attackCooldownBarStaysFullOnTheClient(GameTestHelper context) {
        ServerLevel level = context.getLevel();
        MinecraftServer server = level.getServer();
        GameRules rules = level.getGameRules();
        ServerPlayer player = null;
        ServerPlayer respawned = null;

        try {
            setRules(rules, server, false, false);
            player = MockPlayers.spawn(context);
            prepareMockPlayer(player);

            float[] vanillaDelays = new float[HELD_ITEMS.size()];
            for (int slot = 0; slot < HELD_ITEMS.size(); slot++) {
                hold(player, slot);
                vanillaDelays[slot] = clientDelay(player);
                if (!HELD_ITEMS.get(slot).isEmpty()) {
                    assertTrue(
                            vanillaDelays[slot] > FULL_CHARGE_DELAY_TICKS,
                            "Expected a vanilla " + HELD_ITEMS.get(slot) + " to need a cooldown");
                }
            }

            changeRules(rules, server, player, true, false);
            assertAttackSpeedSent(player, "when disable_attack_cooldown is turned on");
            assertCooldownHidden(player, "with disable_attack_cooldown on");
            assertEquals(
                    1.0F,
                    player.getAttackStrengthScale(0.0F),
                    "Expected the server to keep charging every attack in full");

            // faster_effect_ticking adds its own tenfold modifier; the two must not fight.
            changeRules(rules, server, player, true, true);
            assertCooldownHidden(player, "with both rules on");

            // A respawned player is a new ServerPlayer (ServerPlayer.java:1606-1608), so its first
            // tick has to add the modifier again.
            respawned = server.getPlayerList().respawn(player, false, RemovalReason.KILLED);
            respawned.doTick();
            respawned.doTick();
            assertCooldownHidden(respawned, "on the first tick after a respawn");

            changeRules(rules, server, respawned, false, false);
            assertAttackSpeedSent(respawned, "when disable_attack_cooldown is turned off");
            for (int slot = 0; slot < HELD_ITEMS.size(); slot++) {
                hold(respawned, slot);
                assertEquals(
                        vanillaDelays[slot],
                        clientDelay(respawned),
                        "Expected the vanilla delay back with the rule off for "
                                + HELD_ITEMS.get(slot));
            }
        } finally {
            setRules(rules, server, false, false);
            removePlayer(server, respawned);
            removePlayer(server, player);
        }

        context.succeed();
    }

    private static void assertCooldownHidden(ServerPlayer player, String message) {
        for (int slot = 0; slot < HELD_ITEMS.size(); slot++) {
            hold(player, slot);
            assertTrue(
                    clientDelay(player) <= FULL_CHARGE_DELAY_TICKS,
                    "Expected the client to compute a delay of at most one tick for "
                            + HELD_ITEMS.get(slot)
                            + " "
                            + message
                            + ", found "
                            + clientDelay(player));
        }
    }

    /**
     * A rule change reaches the client only through the player's own dirty set, which {@code
     * ServerEntity.sendDirtyEntityData} drains once a tick ({@code ServerEntity.java:379-381},
     * 26.3).
     */
    private static void assertAttackSpeedSent(ServerPlayer player, String message) {
        AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);
        assertTrue(
                player.getAttributes().getAttributesToSync().contains(attackSpeed),
                "Expected the attack speed to be queued for the client " + message);
    }

    /**
     * Changes the rules on an empty dirty set, so a later queued attack speed is the rules' doing.
     */
    private static void changeRules(
            GameRules rules,
            MinecraftServer server,
            ServerPlayer player,
            boolean disableAttackCooldown,
            boolean fasterEffectTicking) {
        player.getAttributes().getAttributesToSync().clear();
        setRules(rules, server, disableAttackCooldown, fasterEffectTicking);
        player.doTick();
    }

    private static void hold(ServerPlayer player, int slot) {
        player.setItemInHand(InteractionHand.MAIN_HAND, HELD_ITEMS.get(slot).copy());
        player.doTick();
    }

    /**
     * The delay a vanilla client computes from the snapshots the server sends for the player. The
     * map starts from the supplier a client's own player uses, so only the packet can make it
     * differ from the server.
     */
    private static float clientDelay(ServerPlayer serverPlayer) {
        ClientboundUpdateAttributesPacket packet =
                new ClientboundUpdateAttributesPacket(
                        serverPlayer.getId(), serverPlayer.getAttributes().getSyncableAttributes());
        AttributeMap clientAttributes = new AttributeMap(Player.createAttributes().build());
        for (ClientboundUpdateAttributesPacket.AttributeSnapshot snapshot : packet.getValues()) {
            AttributeInstance instance = clientAttributes.getInstance(snapshot.attribute());
            instance.setBaseValue(snapshot.base());
            instance.removeModifiers();
            for (AttributeModifier modifier : snapshot.modifiers()) {
                instance.addTransientModifier(modifier);
            }
        }
        return (float) (1.0 / clientAttributes.getValue(Attributes.ATTACK_SPEED) * 20.0);
    }

    private static void prepareMockPlayer(ServerPlayer player) {
        player.getAbilities().invulnerable = false;
        player.setPermanentlyInvulnerable(false);
        player.setGameMode(GameType.SURVIVAL);
    }

    private static void setRules(
            GameRules rules,
            MinecraftServer server,
            boolean disableAttackCooldown,
            boolean fasterEffectTicking) {
        rules.set(ModGameRules.DISABLE_ATTACK_COOLDOWN, disableAttackCooldown, server);
        rules.set(ModGameRules.FASTER_EFFECT_TICKING, fasterEffectTicking, server);
    }

    private static void removePlayer(MinecraftServer server, ServerPlayer player) {
        if (player != null && server.getPlayerList().getPlayer(player.getUUID()) != null) {
            server.getPlayerList().remove(player);
        }
    }

    private static void assertEquals(float expected, float actual, String message) {
        if (Float.compare(expected, actual) != 0) {
            throw new GameTestAssertException(
                    Component.literal(message + ": expected " + expected + ", found " + actual), 0);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new GameTestAssertException(Component.literal(message), 0);
        }
    }
}

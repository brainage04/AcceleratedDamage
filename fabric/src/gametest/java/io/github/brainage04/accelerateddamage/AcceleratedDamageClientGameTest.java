package io.github.brainage04.accelerateddamage;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.recording.AcceleratedDamageShowcase;
import io.github.brainage04.accelerateddamage.util.VanillaConstants;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.FunctionCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/// Films the showcase (`AcceleratedDamageShowcase`). A run that is not a recording then checks each
/// setting hit by hit: the melee and ranged stages hit player-shaped targets and the environmental
/// stage burns and poisons a mob, with the target's health printed in the caption panel after each
/// hit, so a hit landing is visible twice. Each positive stage is followed by the same actions with
/// the rule off, where the repeat hits do nothing. The fire and poison stage is compared against a
/// fresh mob instead. All player actions go through `ClientGameTestPlayerActions`, so the player
/// only ever turns to a target, walks into vanilla reach and presses the real attack or use key on
/// the crosshair target.
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class AcceleratedDamageClientGameTest implements FabricClientGameTest {
    private static final int ARENA_Y = 64;
    private static final double MELEE_DISTANCE = 2.6D;
    private static final double RANGE_X = -6.5D;
    private static final int JOIN_TIMEOUT_TICKS = 400;
    private static final int SYNC_TICKS = 5;

    /// A mace needs 33 ticks.
    private static final int SLOWEST_COOLDOWN_TICKS = 40;

    private static final int SWING_READINGS = 4;
    private static final String DROWNING_STEP = "showcase.drowning";
    private static final String DROWNING_TITLE = "Drowning in two seconds";
    private static final String DROWNING_OFF_STEP = "showcase.drowning-off";
    private static final String DROWNING_OFF_TITLE = "The same two seconds, rule off";

    private static void checkConfigAccess(final MinecraftServer server) {
        server.getWorldData().setAllowCommands(false);
        final ServerPlayer owner = server.getPlayerList().getPlayers().getFirst();
        final ServerPlayer guest =
                player(server, spawnTarget(server, "LanGuest", owner.position()));
        final CommandSourceStack block =
                new CommandBlockEntity(BlockPos.ZERO, Blocks.COMMAND_BLOCK.defaultBlockState())
                        .getCommandBlock()
                        .createCommandSourceStack(owner.level(), CommandSource.NULL);
        checkConfig(owner.createCommandSourceStack(), true, "owner with cheats off");
        checkConfig(guest.createCommandSourceStack(), false, "LAN guest");
        checkConfig(block, false, "command block");
        checkConfig(block.withEntity(owner), false, "command block executing as owner");
        checkConfig(server.getFunctions().getGameLoopSender().withEntity(owner), false, "function");
        checkConfig(
                FunctionCommand.modifySenderForExecution(owner.createCommandSourceStack()),
                false,
                "function called by owner");
        checkConfig(
                guest.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER),
                true,
                "level 2 operator");
        checkConfig(
                guest.createCommandSourceStack().withPermission(LevelBasedPermissionSet.MODERATOR),
                false,
                "level 1 operator");
        checkConfig(
                FunctionCommand.modifySenderForExecution(
                        guest.createCommandSourceStack()
                                .withPermission(LevelBasedPermissionSet.GAMEMASTER)),
                false,
                "function called by a level 2 operator");
        checkConfig(server.createCommandSourceStack(), true, "console");
        removeTarget(server, guest.getId());
    }

    private static void checkConfig(
            final CommandSourceStack source, final boolean allowed, final String role) {
        try {
            source.getServer()
                    .getCommands()
                    .getDispatcher()
                    .execute("accelerateddamage config status", source);
            if (!allowed) {
                throw new AssertionError(role + " could use config");
            }
        } catch (final CommandSyntaxException denied) {
            if (allowed) {
                throw new AssertionError(role + " could not use config", denied);
            }
        }
    }

    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                AcceleratedDamageShowcase.serverProperties(),
                "Accelerated Damage film",
                server -> server.runOnServer(AcceleratedDamageShowcase::buildStage),
                server -> AcceleratedDamageShowcase.film(context, server));
        if (!GameTestRecorderEnvironment.isFilm()) {
            checkEachHit(context);
        }
    }

    private static void checkEachHit(final ClientGameTestContext context) {
        try (final TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runOnServer(AcceleratedDamageClientGameTest::checkConfigAccess);
        }
        final Properties serverProperties = ClientGameTestServers.flatServerProperties();

        ClientGameTestServers.withDedicatedServer(
                context,
                serverProperties,
                "Accelerated Damage complete showcase GameTest",
                server -> {
                    final int playerId;
                    server.runOnServer(minecraftServer -> restoreConfig());
                    try {
                        playerId =
                                server.computeOnServer(
                                        current -> {
                                            prepareArena(current);
                                            return current.getPlayerList()
                                                    .getPlayers()
                                                    .getFirst()
                                                    .getId();
                                        });
                        ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                        context.waitTicks(20);

                        ClientGameTestRecorder.showStep(
                                context,
                                "showcase.ready",
                                "Accelerated Damage",
                                "Every rule against player targets");
                        context.waitTicks(20);

                        checkCooldownOnClient(context, server);
                        recordMelee(context, server, playerId);
                        recordDrowning(context, server, playerId);
                        recordBow(context, server, playerId);
                        recordCrossbow(context, server, playerId);
                        recordTrident(context, server, playerId);
                        recordEffects(context, server, playerId);
                        assertClientEffectDurationSynchronized(context, server, playerId);
                        assertEffectsOff(context, server, playerId);
                    } finally {
                        server.runOnServer(AcceleratedDamageClientGameTest::restoreState);
                    }
                });
    }

    private static void prepareArena(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        restoreConfig();
        // Every target is a player, and a server whose PvP game rule is off rejects all
        // player-versus-player damage in
        // ServerPlayer#hurtServer, so the showcase world runs with the rule on.
        level.getGameRules().set(GameRules.PVP, true, server);
        for (int x = -8; x <= 12; x++) {
            for (int z = -10; z <= 10; z++) {
                level.setBlockAndUpdate(
                        new BlockPos(x, ARENA_Y - 1, z),
                        (z & 1) == 0
                                ? Blocks.STONE.defaultBlockState()
                                : Blocks.DEEPSLATE.defaultBlockState());
            }
        }
        for (int x = -8; x <= 12; x++) {
            level.setBlockAndUpdate(
                    new BlockPos(x, ARENA_Y - 1, 0), Blocks.GLOWSTONE.defaultBlockState());
        }
        // The melee target's back is against this wall, so a knockback that a player could not
        // chase inside the
        // ten-tick window still leaves the target in reach for the next hit.
        for (int x = -4; x <= 4; x++) {
            for (int y = ARENA_Y; y <= ARENA_Y + 2; y++) {
                level.setBlockAndUpdate(
                        new BlockPos(x, y, 5), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        for (int y = ARENA_Y; y <= ARENA_Y + 3; y++) {
            for (int x = 6; x <= 12; x++) {
                for (int z = -10; z <= -3; z++) {
                    final boolean wall =
                            x == 6 || x == 12 || z == -10 || z == -3 || y == ARENA_Y + 3;
                    level.setBlockAndUpdate(
                            new BlockPos(x, y, z),
                            wall
                                    ? Blocks.GLASS.defaultBlockState()
                                    : Blocks.WATER.defaultBlockState());
                }
            }
        }

        final ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        player.teleportTo(level, 0.5, ARENA_Y, 0.5, Set.of(), 0.0F, 0.0F, false);
        player.setHealth(player.getMaxHealth());
        player.getInventory().clearContent();
        player.setGameMode(GameType.SURVIVAL);
    }

    /// The indicator (`Hud.java:449`) and the hand (`FirstPersonHandsAndItems.java:44`) follow the
    /// two values read here on the client's own player.
    private static void checkCooldownOnClient(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final int target =
                server.computeOnServer(
                        current -> spawnMobTarget(current, "CooldownDummy", 0.5, 2.9));
        for (final Item weapon : List.of(Items.IRON_AXE, Items.MACE)) {
            swing(context, server, target, weapon, false, "vanilla");
            swing(context, server, target, weapon, true, "no cooldown");
        }
        server.runOnServer(
                current -> {
                    final ServerPlayer player = current.getPlayerList().getPlayers().getFirst();
                    player.teleportTo(
                            current.getLevel(Level.NETHER),
                            0.5,
                            ARENA_Y,
                            0.5,
                            Set.of(),
                            0.0F,
                            0.0F,
                            false);
                });
        context.waitFor(client -> client.level.dimension() == Level.NETHER, JOIN_TIMEOUT_TICKS);
        requireNoCooldown(context, "in another dimension");
        server.runOnServer(
                current -> {
                    final ServerPlayer player = current.getPlayerList().getPlayers().getFirst();
                    player.kill(player.level());
                });
        context.waitFor(client -> client.player.isDeadOrDying(), JOIN_TIMEOUT_TICKS);
        context.runOnClient(client -> client.player.respawn());
        context.waitFor(
                client ->
                        client.level.dimension() == Level.OVERWORLD
                                && client.player.isAlive()
                                && client.gui.screen() == null,
                JOIN_TIMEOUT_TICKS);
        requireNoCooldown(context, "after a respawn");
        server.runOnServer(
                current -> {
                    removeTarget(current, target);
                    restoreConfig();
                    prepareArena(current);
                });
        context.waitTicks(SYNC_TICKS);
    }

    private static void requireNoCooldown(final ClientGameTestContext context, final String when) {
        context.waitTicks(SYNC_TICKS);
        final float delay =
                context.computeOnClient(
                        client -> client.player.getCurrentItemAttackStrengthDelay());
        if (delay > 1.0F) {
            throw new AssertionError("The client shows a cooldown of " + delay + " ticks " + when);
        }
    }

    private static void swing(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int target,
            final Item weapon,
            final boolean disableCooldown,
            final String label) {
        final float health =
                server.computeOnServer(
                        current -> {
                            AcceleratedDamageConfigManager.config()
                                    .setDisableAttackCooldown(disableCooldown);
                            final ServerPlayer player =
                                    current.getPlayerList().getPlayers().getFirst();
                            player.getInventory().setSelectedSlot(0);
                            player.getInventory().setItem(0, new ItemStack(weapon));
                            return living(current, target).getHealth();
                        });
        context.waitFor(client -> client.player.getMainHandItem().is(weapon));
        context.waitTicks(SLOWEST_COOLDOWN_TICKS);
        ClientGameTestPlayerActions.lookAt(context, chest(server, target));
        ClientGameTestPlayerActions.attackEntity(context, target);
        final List<Float> readings = new ArrayList<>();
        for (int tick = 0; tick < SWING_READINGS; tick++) {
            context.waitTick();
            readings.add(
                    context.computeOnClient(
                            client ->
                                    Math.min(
                                            client.player.getAttackStrengthScale(0.0F),
                                            client.player.getItemSwapScale(1.0F))));
        }
        context.takeScreenshot("cooldown " + weapon + " " + label);
        ClientGameTestRecorder.log(context, weapon + ", " + label + ": charge " + readings);
        if (server.computeOnServer(current -> living(current, target).getHealth()) >= health) {
            throw new AssertionError("The swing with " + weapon + " did not hit");
        }
        final float lowest = readings.stream().min(Float::compare).orElseThrow();
        if (disableCooldown ? lowest < 1.0F : readings.getLast() > 0.5F) {
            throw new AssertionError(
                    "Wrong charge on the client after a swing with "
                            + weapon
                            + ", "
                            + label
                            + ": "
                            + readings);
        }
    }

    private static void recordMelee(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        ClientGameTestRecorder.showStep(
                context,
                "showcase.melee",
                "Rapid melee: every hit lands",
                "Five hits, health printed after each");
        final int targetId =
                server.computeOnServer(
                        current -> {
                            final ServerLevel level = current.overworld();
                            AcceleratedDamageConfigManager.config().setDisableIFrames(true);
                            AcceleratedDamageConfigManager.config().setDisableAttackCooldown(true);
                            final ServerPlayer player = player(current, playerId);
                            giveSword(player);
                            player.teleportTo(
                                    level, 0.5, ARENA_Y, 1.5, Set.of(), 0.0F, 0.0F, false);
                            return spawnTarget(current, "MeleeDummy", new Vec3(0.5, ARENA_Y, 4.5));
                        });
        context.waitTicks(4);
        strikeRepeatedly(
                context,
                server,
                playerId,
                targetId,
                5,
                true,
                true,
                "showcase.melee",
                "Rapid melee: every hit lands");
        server.runOnServer(current -> removeTarget(current, targetId));

        ClientGameTestRecorder.showStep(
                context,
                "showcase.melee-off",
                "The same hits, rule off",
                "Vanilla rejects every repeat hit");
        final int vanillaTargetId =
                server.computeOnServer(
                        current -> {
                            AcceleratedDamageConfigManager.config().setDisableIFrames(false);
                            AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);
                            final ServerPlayer player = player(current, playerId);
                            player.teleportTo(
                                    current.overworld(),
                                    0.5,
                                    ARENA_Y,
                                    1.5,
                                    Set.of(),
                                    0.0F,
                                    0.0F,
                                    false);
                            return spawnTarget(
                                    current, "MeleeDummyOff", new Vec3(0.5, ARENA_Y, 4.5));
                        });
        context.waitTicks(4);
        strikeRepeatedly(
                context,
                server,
                playerId,
                vanillaTargetId,
                2,
                false,
                false,
                "showcase.melee-off",
                "The same hits, rule off");
        server.runOnServer(current -> removeTarget(current, vanillaTargetId));
    }

    /// Attacks the target with the real attack key until it dies, prints its health after every hit
    /// and checks the pattern the rule promises: every hit lands when it is on, only the first one
    /// of the window when it is off.
    private static void strikeRepeatedly(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final int targetId,
            final int hits,
            final boolean accelerated,
            final boolean chase,
            final String stepId,
            final String stepTitle) {
        float previous = server.computeOnServer(current -> living(current, targetId).getHealth());
        for (int hit = 1; hit <= hits; hit++) {
            if (chase || hit == 1) {
                final Vec3 position =
                        server.computeOnServer(current -> entity(current, targetId).position());
                // A sword sets no minimum attack range (ToolMaterial.applySwordProperties), so the
                // player stands 2.6 blocks out, inside the 3.0-block entity interaction range
                // (Attributes.ENTITY_INTERACTION_RANGE).
                ClientGameTestPlayerActions.walkTo(context, position, MELEE_DISTANCE);
            }
            ClientGameTestPlayerActions.lookAt(context, chest(server, targetId));
            ClientGameTestPlayerActions.attackEntity(context, targetId);
            context.waitTicks(3);
            final float health =
                    server.computeOnServer(current -> living(current, targetId).getHealth());
            ClientGameTestRecorder.showStep(
                    context, stepId, stepTitle, "hit " + hit + ", health " + health);
            ClientGameTestRecorder.log(context, "hit " + hit + "  target health " + health);
            if (accelerated && health >= previous) {
                throw new AssertionError(
                        "Expected hit "
                                + hit
                                + " to damage the target; health stayed at "
                                + health
                                + ": "
                                + server.computeOnServer(
                                        current -> describeTarget(current, targetId, playerId)));
            }
            if (!accelerated && hit > 1 && health != previous) {
                throw new AssertionError(
                        "Expected vanilla invincibility to reject hit "
                                + hit
                                + "; health fell from "
                                + previous
                                + " to "
                                + health);
            }
            previous = health;
            if (health <= 0.0F) {
                return;
            }
        }
    }

    private static void recordDrowning(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        ClientGameTestRecorder.showStep(
                context,
                "showcase.drowning",
                "Drowning in two seconds",
                "Air empties ten times faster");
        server.runOnServer(
                current -> {
                    AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
                    final ServerPlayer player = player(current, playerId);
                    player.teleportTo(
                            current.overworld(), 9.5, ARENA_Y, -6.5, Set.of(), 0.0F, 0.0F, false);
                    player.setAirSupply(player.getMaxAirSupply());
                    player.setHealth(player.getMaxHealth());
                });
        context.waitTicks(4);
        reportAir(context, server, playerId, DROWNING_STEP, DROWNING_TITLE, "start");
        context.waitTicks(10);
        reportAir(context, server, playerId, DROWNING_STEP, DROWNING_TITLE, "10 ticks");
        context.waitTicks(10);
        reportAir(context, server, playerId, DROWNING_STEP, DROWNING_TITLE, "20 ticks");
        context.waitTicks(20);
        final int[] drowned =
                reportAir(context, server, playerId, DROWNING_STEP, DROWNING_TITLE, "40 ticks");
        if (drowned[0] > 0 || drowned[1] >= 20) {
            throw new AssertionError(
                    "Expected the air to run out and drowning damage to start, air was "
                            + drowned[0]
                            + " and health "
                            + drowned[1]);
        }

        ClientGameTestRecorder.showStep(
                context,
                "showcase.drowning-off",
                "The same two seconds, rule off",
                "Vanilla air barely moves");
        server.runOnServer(
                current -> {
                    AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
                    final ServerPlayer player = player(current, playerId);
                    player.setAirSupply(player.getMaxAirSupply());
                    player.setHealth(player.getMaxHealth());
                });
        context.waitTicks(4);
        reportAir(context, server, playerId, DROWNING_OFF_STEP, DROWNING_OFF_TITLE, "start");
        context.waitTicks(40);
        final int[] vanillaAir =
                reportAir(
                        context,
                        server,
                        playerId,
                        DROWNING_OFF_STEP,
                        DROWNING_OFF_TITLE,
                        "40 ticks");
        if (vanillaAir[0] < 200 || vanillaAir[1] != 20) {
            throw new AssertionError(
                    "Expected vanilla air to last, air was "
                            + vanillaAir[0]
                            + " and health "
                            + vanillaAir[1]);
        }
        server.runOnServer(
                current ->
                        player(current, playerId)
                                .setAirSupply(player(current, playerId).getMaxAirSupply()));
    }

    private static int[] reportAir(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final String stepId,
            final String stepTitle,
            final String label) {
        final int[] state =
                server.computeOnServer(
                        current -> {
                            final ServerPlayer player = player(current, playerId);
                            return new int[] {
                                player.getAirSupply(), Math.round(player.getHealth())
                            };
                        });
        final String reading = label + ": air " + state[0] + ", health " + state[1];
        ClientGameTestRecorder.showStep(context, stepId, stepTitle, reading);
        ClientGameTestRecorder.log(context, reading);
        return state;
    }

    private static void recordBow(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        ClientGameTestRecorder.showStep(
                context,
                "showcase.bow",
                "Bow: five arrows in one second",
                "One tick of draw, a full-power arrow");
        final int targetId =
                shootStage(
                        context,
                        server,
                        playerId,
                        "BowDummy",
                        Items.BOW,
                        Items.ARROW,
                        5,
                        "showcase.bow",
                        "Bow: five arrows in one second");
        server.runOnServer(current -> removeTarget(current, targetId));

        ClientGameTestRecorder.showStep(
                context,
                "showcase.bow-off",
                "The same shots, rule off",
                "Only the first arrow lands in full");
        final int vanillaTargetId =
                shootStage(
                        context,
                        server,
                        playerId,
                        "BowDummyOff",
                        Items.BOW,
                        Items.ARROW,
                        2,
                        false,
                        "showcase.bow-off",
                        "The same shots, rule off");
        server.runOnServer(current -> removeTarget(current, vanillaTargetId));
    }

    private static void recordCrossbow(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        ClientGameTestRecorder.showStep(
                context,
                "showcase.crossbow",
                "Crossbow: five shots",
                "One-tick load, every bolt lands");
        final int targetId =
                shootStage(
                        context,
                        server,
                        playerId,
                        "CrossbowDummy",
                        Items.CROSSBOW,
                        Items.ARROW,
                        5,
                        "showcase.crossbow",
                        "Crossbow: five shots");
        server.runOnServer(current -> removeTarget(current, targetId));

        ClientGameTestRecorder.showStep(
                context,
                "showcase.crossbow-off",
                "The same shots, rule off",
                "Only the first bolt lands in full");
        final int vanillaTargetId =
                shootStage(
                        context,
                        server,
                        playerId,
                        "CrossbowDummyOff",
                        Items.CROSSBOW,
                        Items.ARROW,
                        2,
                        false,
                        "showcase.crossbow-off",
                        "The same shots, rule off");
        server.runOnServer(current -> removeTarget(current, vanillaTargetId));
    }

    private static void recordTrident(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        ClientGameTestRecorder.showStep(
                context, "showcase.trident", "Trident: five throws", "Each throw releases at once");
        final int targetId =
                shootStage(
                        context,
                        server,
                        playerId,
                        "TridentDummy",
                        Items.TRIDENT,
                        Items.TRIDENT,
                        5,
                        "showcase.trident",
                        "Trident: five throws");
        server.runOnServer(current -> removeTarget(current, targetId));

        ClientGameTestRecorder.showStep(
                context,
                "showcase.trident-off",
                "The same throws, rule off",
                "Only the first trident lands");
        final int vanillaTargetId =
                shootStage(
                        context,
                        server,
                        playerId,
                        "TridentDummyOff",
                        Items.TRIDENT,
                        Items.TRIDENT,
                        2,
                        false,
                        "showcase.trident-off",
                        "The same throws, rule off");
        server.runOnServer(current -> removeTarget(current, vanillaTargetId));
    }

    /// Equips the weapon and its ammunition, spawns a player target in front of the shooter and
    /// fires with the real use key until the target dies or the shot budget runs out, printing the
    /// target's health after every shot.
    private static int shootStage(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final String targetName,
            final Item weapon,
            final Item ammunition,
            final int shots,
            final String stepId,
            final String stepTitle) {
        return shootStage(
                context,
                server,
                playerId,
                targetName,
                weapon,
                ammunition,
                shots,
                true,
                stepId,
                stepTitle);
    }

    private static int shootStage(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final String targetName,
            final Item weapon,
            final Item ammunition,
            final int shots,
            final boolean accelerated,
            final String stepId,
            final String stepTitle) {
        final int targetId =
                server.computeOnServer(
                        current -> {
                            AcceleratedDamageConfigManager.config().setInstantShoot(true);
                            AcceleratedDamageConfigManager.config().setDisableIFrames(accelerated);
                            final ServerPlayer player = player(current, playerId);
                            // The ranged lane runs beside the melee wall, so a rocket that
                            // overshoots explodes in open air and still
                            // covers the target in its blast.
                            player.teleportTo(
                                    current.overworld(),
                                    RANGE_X,
                                    ARENA_Y,
                                    0.5,
                                    Set.of(),
                                    0.0F,
                                    0.0F,
                                    false);
                            player.setHealth(player.getMaxHealth());
                            player.getInventory().clearContent();
                            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                            if (weapon == Items.TRIDENT) {
                                for (int slot = 0; slot < shots; slot++) {
                                    player.getInventory()
                                            .setItem(slot, new ItemStack(Items.TRIDENT));
                                }
                            } else {
                                player.getInventory().setItem(0, new ItemStack(weapon));
                            }
                            player.getInventory().setItem(8, new ItemStack(ammunition, 32));
                            player.getInventory().setSelectedSlot(0);
                            return spawnTarget(
                                    current, targetName, new Vec3(RANGE_X, ARENA_Y, 4.5));
                        });
        context.waitTicks(4);
        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
        ClientGameTestPlayerActions.lookAt(context, chest(server, targetId));
        final float[] previous = {
            server.computeOnServer(current -> living(current, targetId).getHealth())
        };
        final float[] firstDrop = {0.0F};

        for (int shot = 1; shot <= shots; shot++) {
            final int hotbarSlot = shot - 1;
            if (weapon == Items.TRIDENT) {
                context.getInput().pressKey(options -> options.keyHotbarSlots[hotbarSlot]);
                context.waitTicks(2);
            }
            if (weapon == Items.CROSSBOW) {
                context.getInput().holdKeyFor(options -> options.keyUse, 1);
                context.waitTicks(2);
                ClientGameTestWaits.waitForServer(
                        context,
                        server,
                        current ->
                                CrossbowItem.isCharged(player(current, playerId).getMainHandItem()),
                        VanillaConstants.HURT_DURATION_TICKS,
                        "crossbow charged before shot " + shot);
                context.getInput().pressKey(options -> options.keyUse);
            } else {
                context.getInput().holdKeyFor(options -> options.keyUse, 1);
            }
            context.waitTicks(3);
            if (accelerated && weapon == Items.CROSSBOW) {
                ClientGameTestWaits.waitForServer(
                        context,
                        server,
                        current -> living(current, targetId).getHealth() < previous[0],
                        VanillaConstants.HURT_DURATION_TICKS,
                        "crossbow shot " + shot + " to damage the target");
            }
            final float health =
                    server.computeOnServer(current -> living(current, targetId).getHealth());
            final float drop = previous[0] - health;
            ClientGameTestRecorder.showStep(
                    context, stepId, stepTitle, "shot " + shot + ", health " + health);
            ClientGameTestRecorder.log(context, "shot " + shot + "  target health " + health);
            if (accelerated) {
                if (drop <= 0.0F) {
                    throw new AssertionError(
                            "Expected shot "
                                    + shot
                                    + " to damage the target; health stayed at "
                                    + health
                                    + ": "
                                    + server.computeOnServer(
                                            current ->
                                                    describeTarget(current, targetId, playerId)));
                }
            } else if (shot == 1) {
                if (drop <= 0.0F) {
                    throw new AssertionError(
                            "Expected the first vanilla shot to damage the target; health stayed at "
                                    + health);
                }
                firstDrop[0] = drop;
                // Vanilla still passes on the part of a later hit that exceeds the window's largest
                // hit, so the
                // negative case shows that no repeat hit lands in full rather than that nothing
                // happens at all.
            } else if (drop >= firstDrop[0]) {
                throw new AssertionError(
                        "Expected vanilla invincibility to keep shot "
                                + shot
                                + " from landing in full; it took "
                                + drop
                                + " of the first hit's "
                                + firstDrop[0]);
            }
            previous[0] = health;
            if (health <= 0.0F) {
                return targetId;
            }
        }
        return targetId;
    }

    private static void recordEffects(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        ClientGameTestRecorder.showStep(
                context,
                "showcase.effects",
                "Fire and poison, ten times faster",
                "Health falls every couple of ticks");
        final List<Integer> targets =
                server.computeOnServer(
                        current -> {
                            final ServerLevel level = current.overworld();
                            AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
                            AcceleratedDamageConfigManager.config().setDisableIFrames(false);
                            final ServerPlayer player = player(current, playerId);
                            player.teleportTo(
                                    level, 0.5, ARENA_Y, -1.5, Set.of(), 0.0F, 10.0F, false);
                            player.setHealth(player.getMaxHealth());
                            player.getInventory().clearContent();
                            final int burning = spawnMobTarget(current, "BurningDummy", -1.5, 3.5);
                            final int poisoned = spawnMobTarget(current, "PoisonedDummy", 2.5, 3.5);
                            living(current, burning).setRemainingFireTicks(400);
                            living(current, poisoned)
                                    .addEffect(new MobEffectInstance(MobEffects.POISON, 400, 2));
                            return List.of(burning, poisoned);
                        });
        for (int tick = 1; tick <= 4; tick++) {
            context.waitTicks(5);
            final String reading =
                    server.computeOnServer(current -> effectsLabel(current, targets));
            ClientGameTestRecorder.showStep(
                    context, "showcase.effects", "Fire and poison, ten times faster", reading);
            ClientGameTestRecorder.log(context, reading);
        }
        server.runOnServer(
                current -> {
                    for (int target : targets) {
                        final LivingEntity damaged = living(current, target);
                        if (damaged.getHealth() > damaged.getMaxHealth() - 6.0F) {
                            final MobEffectInstance poison = damaged.getEffect(MobEffects.POISON);
                            throw new AssertionError(
                                    "Expected accelerated fire and poison to take more than six health in twenty ticks: health "
                                            + damaged.getHealth()
                                            + " fireTicks "
                                            + damaged.getRemainingFireTicks()
                                            + " poison "
                                            + (poison == null
                                                    ? "none"
                                                    : poison.getDuration()
                                                            + " ticks at level "
                                                            + poison.getAmplifier()));
                        }
                        removeTarget(current, target);
                    }
                });
    }

    private static String effectsLabel(final MinecraftServer server, final List<Integer> targets) {
        final StringBuilder label = new StringBuilder("health now");
        for (int target : targets) {
            final Entity entity = server.overworld().getEntity(target);
            if (entity instanceof LivingEntity living) {
                label.append("  ").append(living.getHealth());
            }
        }
        return label.toString();
    }

    /// The client's copy of an effect must not drift more than 20 ticks from the server's. In this
    /// test the client runs the mod too, so its own countdown is accelerated as well and a missing
    /// resend is invisible here; `EffectSyncTickerTest` covers the resend cadence itself.
    private static void assertClientEffectDurationSynchronized(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        server.runOnServer(
                current -> {
                    final ServerPlayer player = player(current, playerId);
                    player.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 0));
                    AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
                });
        context.waitTicks(40);
        final int serverDuration =
                server.computeOnServer(
                        current -> {
                            final MobEffectInstance effect =
                                    player(current, playerId).getEffect(MobEffects.SPEED);
                            if (effect == null) {
                                throw new AssertionError(
                                        "Expected the server player to keep the speed effect");
                            }
                            return effect.getDuration();
                        });
        final int clientDuration =
                context.computeOnClient(
                        client -> {
                            if (client.player == null) {
                                throw new AssertionError(
                                        "Expected the client player to be available");
                            }
                            final MobEffectInstance effect =
                                    client.player.getEffect(MobEffects.SPEED);
                            if (effect == null) {
                                throw new AssertionError(
                                        "Expected the vanilla client to receive the speed effect");
                            }
                            return effect.getDuration();
                        });
        if (Math.abs(serverDuration - clientDuration) > 20) {
            throw new AssertionError(
                    "Expected the accelerated effect duration to keep the vanilla client synchronized: server "
                            + serverDuration
                            + ", client "
                            + clientDuration);
        }
        server.runOnServer(
                current -> {
                    player(current, playerId).removeEffect(MobEffects.SPEED);
                    AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
                });
    }

    private static void assertEffectsOff(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final int[] slow =
                server.computeOnServer(
                        current -> {
                            final ServerLevel level = current.overworld();
                            AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
                            final int target = spawnMobTarget(current, "SlowDummy", 0.5, 3.5);
                            final LivingEntity living = living(current, target);
                            living.setHealth(living.getMaxHealth());
                            living.setRemainingFireTicks(400);
                            living.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 2));
                            return new int[] {target};
                        });
        context.waitTicks(20);
        final float[] readings =
                server.computeOnServer(
                        current -> {
                            final LivingEntity damaged = living(current, slow[0]);
                            return new float[] {damaged.getHealth(), damaged.getMaxHealth()};
                        });
        final float health = readings[0];
        final float maxHealth = readings[1];
        server.runOnServer(
                current -> {
                    removeTarget(current, slow[0]);
                    restoreConfig();
                });
        if (health < maxHealth - 6.0F) {
            throw new AssertionError(
                    "Expected vanilla fire and poison to deal little damage in twenty ticks, health was "
                            + health
                            + " of "
                            + maxHealth);
        }
        ClientGameTestRecorder.log(context, "rule off: health after twenty ticks " + health);
        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
    }

    private static String describeTarget(
            final MinecraftServer server, final int targetId, final int playerId) {
        final LivingEntity target = living(server, targetId);
        final ServerPlayer player = player(server, playerId);
        final StringBuilder state = new StringBuilder();
        state.append("target=")
                .append(target.getType())
                .append(" health=")
                .append(target.getHealth())
                .append(" invulnerable=")
                .append(target.isInvulnerable())
                .append(" cooldown=")
                .append(target.damageCooldownTime)
                .append(" hurtTime=")
                .append(target.hurtTime)
                .append(" lastSource=")
                .append(target.getLastDamageSource())
                .append(" mode=")
                .append(
                        target instanceof ServerPlayer targetPlayer
                                ? targetPlayer.gameMode()
                                : null)
                .append(" targetAbilitiesInvulnerable=")
                .append(
                        target instanceof net.minecraft.world.entity.player.Player targetPlayer
                                ? targetPlayer.getAbilities().invulnerable
                                : null)
                .append(" playerMode=")
                .append(player.gameMode())
                .append(" playerAbilitiesInvulnerable=")
                .append(player.getAbilities().invulnerable)
                .append(" attackScale=")
                .append(player.getAttackStrengthScale(0.5F))
                .append(" distance=")
                .append(Math.sqrt(target.getBoundingBox().distanceToSqr(player.getEyePosition())))
                .append(" attackDamage=")
                .append(player.getAttributeValue(Attributes.ATTACK_DAMAGE))
                .append(" withinAttackRange=")
                .append(
                        player.isWithinAttackRange(
                                player.getMainHandItem(), target.getBoundingBox(), 3.0))
                .append(" cannotAttackWithItem=")
                .append(player.cannotAttackWithItem(player.getMainHandItem(), 5))
                .append(" held=")
                .append(player.getMainHandItem())
                .append(" probeInvulnerableTo=")
                .append(
                        target.isInvulnerableTo(
                                server.overworld(),
                                server.overworld().damageSources().playerAttack(player)))
                .append(" isRemoved=")
                .append(target.isRemoved())
                .append(" removalReason=")
                .append(target.getRemovalReason())
                .append(" temporarilyInvulnerable=")
                .append(target.isTemporarilyInvulnerable())
                .append(" pvpRule=")
                .append(server.overworld().getGameRules().get(GameRules.PVP))
                .append(" canHarmPlayer=")
                .append(
                        target instanceof ServerPlayer targetPlayer
                                && targetPlayer.canHarmPlayer(player));
        return state.toString();
    }

    private static void giveSword(final ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setSelectedSlot(0);
        player.getInventory().setItem(0, new ItemStack(Items.WOODEN_SWORD));
    }

    /// A mob target for the environmental stages: a mob ticks its own fire and effects, which the
    /// recorded player's targets exist to be hit by, not to burn. An iron golem, not a zombie:
    /// zombies are in `#minecraft:undead`, which `EntityTypeTags.IGNORES_POISON_AND_REGEN` covers,
    /// so `LivingEntity#addEffect` refuses poison on them (LivingEntity.java:1033-1040), and a
    /// zombie also burns in daylight, which would pass the fire stage without the rule. Its 100
    /// health (IronGolem.java:94) outlasts the accelerated stage, so the target is still there to
    /// read.
    private static int spawnMobTarget(
            final MinecraftServer server, final String name, final double x, final double z) {
        final ServerLevel level = server.overworld();
        final net.minecraft.world.entity.Mob target =
                (net.minecraft.world.entity.Mob)
                        EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        if (target == null) {
            throw new AssertionError("Expected to create " + name);
        }
        target.setPos(x, ARENA_Y, z);
        target.setNoAi(true);
        target.setPersistenceRequired();
        target.setCustomName(Component.literal(name));
        target.setCustomNameVisible(true);
        level.addFreshEntity(target);
        return target.getId();
    }

    private static Vec3 chest(final TestDedicatedServerContext server, final int entityId) {
        return server.computeOnServer(
                current -> entity(current, entityId).getBoundingBox().getCenter());
    }

    private static Entity entity(final MinecraftServer server, final int entityId) {
        final Entity entity = server.overworld().getEntity(entityId);
        if (entity == null) {
            throw new AssertionError("Expected entity " + entityId + " in the showcase arena");
        }
        return entity;
    }

    private static LivingEntity living(final MinecraftServer server, final int entityId) {
        final Entity entity = entity(server, entityId);
        if (!(entity instanceof LivingEntity living)) {
            throw new AssertionError("Expected a living entity at " + entityId);
        }
        return living;
    }

    private static ServerPlayer player(final MinecraftServer server, final int playerId) {
        final Entity entity = server.overworld().getEntity(playerId);
        if (!(entity instanceof ServerPlayer player)) {
            throw new AssertionError("Expected the showcase player at entity id " + playerId);
        }
        return player;
    }

    /// Connects a player-shaped, survival target the way a vanilla GameTest does, so the vanilla
    /// client renders it as a player the mod's damage applies to.
    private static int spawnTarget(
            final MinecraftServer server, final String name, final Vec3 position) {
        final ServerLevel level = server.overworld();
        final CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        final ServerPlayer target =
                new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, target, cookie);
        // ServerPlayer#isInvulnerableTo rejects every damage source until the client acknowledges
        // the world load, which
        // a real client does with this packet after its 60-tick load timer; the fake client is
        // already loaded.
        target.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        target.setGameMode(GameType.SURVIVAL);
        target.teleportTo(level, position.x, position.y, position.z, Set.of(), 180.0F, 0.0F, false);
        target.setHealth(target.getMaxHealth());
        target.setCustomName(Component.literal(name));
        target.setCustomNameVisible(true);
        return target.getId();
    }

    private static void removeTarget(final MinecraftServer server, final int entityId) {
        final Entity target = server.overworld().getEntity(entityId);
        if (target instanceof ServerPlayer player) {
            server.getPlayerList().remove(player);
        } else if (target != null) {
            target.discard();
        }
    }

    private static void restoreState(final MinecraftServer server) {
        restoreConfig();
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if (player.getCustomName() != null) {
                server.getPlayerList().remove(player);
            }
        }
        if (!server.getPlayerList().getPlayers().isEmpty()) {
            final ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.setAirSupply(player.getMaxAirSupply());
        }
    }

    private static void restoreConfig() {
        AcceleratedDamageConfigManager.config().setDisableIFrames(false);
        AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
        AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);
        AcceleratedDamageConfigManager.config().setInstantShoot(false);
        AcceleratedDamageConfigManager.config().setFasterConsuming(false);
    }
}

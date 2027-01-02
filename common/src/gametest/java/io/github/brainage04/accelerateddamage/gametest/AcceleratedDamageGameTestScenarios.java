package io.github.brainage04.accelerateddamage.gametest;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.InsideBlockEffectType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class AcceleratedDamageGameTestScenarios {
    /// `monster/illager/Evoker.java:161-170`: a line of fangs starts with delays 0 to 15.
    private static final int EVOKER_FANGS_IN_LINE = 16;

    /// `projectile/EvokerFangs.java:88-89`: fangs bite eight ticks after their delay.
    private static final int EVOKER_FANGS_BITE_DELAY = 8;

    private AcceleratedDamageGameTestScenarios() {}

    public static void damageRulesAndSourceBoundaries(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();

        try {
            TestConfig.setAll(false, false, false, false);

            final Zombie attacker = createZombie(context);
            Zombie victim = createZombie(context);
            assertTrue(
                    victim.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F),
                    "Expected the first vanilla melee hit to apply");
            assertFalse(
                    victim.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F),
                    "Expected vanilla invincibility to reject the second melee hit");

            AcceleratedDamageConfigManager.config().setDisableIFrames(true);
            victim = createZombie(context);
            assertTrue(
                    victim.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F),
                    "Expected the first melee hit to apply with invincibility disabled");
            assertTrue(
                    victim.hurtServer(level, level.damageSources().mobAttack(attacker), 1.0F),
                    "Expected the second melee hit to bypass invincibility");
            assertTrue(victim.getHealth() < 19.0F, "Expected two accepted melee hits");

            final Zombie shooter = createZombie(context);
            final Arrow arrow =
                    new Arrow(level, shooter, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            victim = createZombie(context);
            assertTrue(
                    victim.hurtServer(level, level.damageSources().arrow(arrow, shooter), 1.0F),
                    "Expected the first projectile hit to apply");
            assertTrue(
                    victim.hurtServer(level, level.damageSources().arrow(arrow, shooter), 1.0F),
                    "Expected projectile damage to bypass invincibility without source filtering");

            victim = createZombie(context);
            assertTrue(
                    victim.hurtServer(level, level.damageSources().lava(), 1.0F),
                    "Expected the first environmental hit to apply");
            assertTrue(
                    victim.hurtServer(level, level.damageSources().lava(), 1.0F),
                    "Expected environmental damage to bypass invincibility");

            AcceleratedDamageConfigManager.config().setDisableIFrames(false);
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
            victim = createZombie(context);
            assertTrue(
                    victim.hurtServer(level, level.damageSources().cactus(), 1.0F),
                    "Expected the first contact hit to apply");
            assertFalse(
                    victim.hurtServer(level, level.damageSources().cactus(), 1.0F),
                    "Expected a second hit in the same server tick to stay inside the compressed invincibility window");
            victim.baseTick();
            assertTrue(
                    victim.hurtServer(level, level.damageSources().cactus(), 1.0F),
                    "Expected the ten-tick invincibility window to end after one accelerated server tick");

            victim = createZombie(context);
            assertTrue(
                    victim.hurtServer(level, level.damageSources().onFire(), 1.0F),
                    "Expected the first fire hit to apply");
            assertFalse(
                    victim.hurtServer(level, level.damageSources().onFire(), 1.0F),
                    "Expected fire damage to respect the compressed invincibility window");

            AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
            victim = createZombie(context);
            assertTrue(
                    victim.hurtServer(level, level.damageSources().cactus(), 1.0F),
                    "Expected the first vanilla contact hit to apply");
            victim.baseTick();
            assertFalse(
                    victim.hurtServer(level, level.damageSources().cactus(), 1.0F),
                    "Expected vanilla invincibility to outlast one server tick");
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);

            victim = createZombie(context);
            victim.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100));
            victim.damageCooldownTime = 8;
            victim.hurtDuration = 5;
            victim.hurtTime = 5;
            assertFalse(
                    victim.hurtServer(level, level.damageSources().onFire(), 1.0F),
                    "Expected fire resistance to reject fire damage");
            assertEquals(
                    8,
                    victim.damageCooldownTime,
                    "Expected a rejected hit not to mutate the damage cooldown");
            assertEquals(
                    5, victim.hurtDuration, "Expected a rejected hit not to mutate hurt duration");
            assertEquals(
                    5,
                    victim.hurtTime,
                    "Expected a rejected hit not to mutate hurt animation time");
        } finally {
            TestConfig.setAll(false, false, false, false);
        }

        context.succeed();
    }

    public static void fireAndFreezeUseSingleCompressedTimeline(final GameTestHelper context) {

        try {
            TestConfig.setAll(true, true, false, false);

            final Zombie evenFire = createZombie(context);
            evenFire.setHealth(20.0F);
            evenFire.setRemainingFireTicks(100);
            tickBase(evenFire, 4);
            assertEquals(
                    60,
                    evenFire.getRemainingFireTicks(),
                    "Expected four accelerated ticks to consume forty fire ticks");
            assertEquals(
                    18.0F,
                    evenFire.getHealth(),
                    "Expected the compressed 100..61 window to cross two fire damage ticks");

            final Zombie oddFire = createZombie(context);
            oddFire.setHealth(20.0F);
            oddFire.setRemainingFireTicks(95);
            tickBase(oddFire, 4);
            assertEquals(
                    55,
                    oddFire.getRemainingFireTicks(),
                    "Expected odd fire timers to preserve their original phase while advancing by ten");
            assertEquals(
                    18.0F,
                    oddFire.getHealth(),
                    "Expected the compressed 95..56 window to cross the 80 and 60 damage ticks");

            for (boolean disableIframes : new boolean[] {false, true}) {
                TestConfig.setAll(disableIframes, false, false, false);
                final Zombie vanillaFire = createZombie(context);
                vanillaFire.setHealth(20.0F);
                vanillaFire.setRemainingFireTicks(100);
                tickBase(vanillaFire, 4);
                assertEquals(
                        96,
                        vanillaFire.getRemainingFireTicks(),
                        "Expected the disabled rule to retain vanilla fire duration");
                assertEquals(
                        19.0F, vanillaFire.getHealth(), "Expected one vanilla fire damage tick");

                // In 26.4.1 #minecraft:undead (including zombies) is in immune_to_freezing, so
                // freeze checks use a non-undead 20-HP mob instead.
                final Villager vanillaFreeze = createFreezable(context);
                vanillaFreeze.setHealth(20.0F);
                vanillaFreeze.setTicksFrozen(vanillaFreeze.getTicksRequiredToFreeze() + 200);
                tickFreeze(vanillaFreeze, 10);
                assertEquals(
                        19.0F,
                        vanillaFreeze.getHealth(),
                        "Expected one vanilla freeze damage tick across forty ticks");
            }

            TestConfig.setAll(true, true, false, false);
            final Villager acceleratedFreeze = createFreezable(context);
            acceleratedFreeze.setHealth(20.0F);
            acceleratedFreeze.setTicksFrozen(acceleratedFreeze.getTicksRequiredToFreeze() + 200);
            tickFreeze(acceleratedFreeze, 10);
            assertEquals(
                    10.0F,
                    acceleratedFreeze.getHealth(),
                    "Expected ten compressed freeze damage ticks across forty virtual ticks");

            final Villager acceleratedThaw = createFreezable(context);
            acceleratedThaw.setNoAi(true);
            acceleratedThaw.setPos(context.absoluteVec(new Vec3(3.5, 6.0, 3.5)));
            acceleratedThaw.setTicksFrozen(acceleratedThaw.getTicksRequiredToFreeze() + 20);
            acceleratedThaw.tickCount = 1;
            acceleratedThaw.aiStep();
            assertEquals(
                    acceleratedThaw.getTicksRequiredToFreeze(),
                    acceleratedThaw.getTicksFrozen(),
                    "Expected thawing to advance ten times faster without underflow");

            final Villager acceleratedBuildUp = createFreezable(context);
            acceleratedBuildUp.setTicksFrozen(acceleratedBuildUp.getTicksRequiredToFreeze() - 15);
            InsideBlockEffectType.FREEZE.effect().accept(acceleratedBuildUp);
            assertEquals(
                    acceleratedBuildUp.getTicksRequiredToFreeze() - 5,
                    acceleratedBuildUp.getTicksFrozen(),
                    "Expected powder snow to build up freezing ten times faster");
            InsideBlockEffectType.FREEZE.effect().accept(acceleratedBuildUp);
            assertEquals(
                    acceleratedBuildUp.getTicksRequiredToFreeze(),
                    acceleratedBuildUp.getTicksFrozen(),
                    "Expected accelerated freeze build-up to stop at the fully frozen threshold");

            AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
            final Villager vanillaBuildUp = createFreezable(context);
            InsideBlockEffectType.FREEZE.effect().accept(vanillaBuildUp);
            assertEquals(
                    1, vanillaBuildUp.getTicksFrozen(), "Expected vanilla powder snow build-up");
        } finally {
            TestConfig.setAll(false, false, false, false);
        }

        context.succeed();
    }

    public static void effectCadenceDurationAndTransitions(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();

        try {
            TestConfig.setAll(false, true, false, false);
            Zombie entity = createZombie(context);

            final MobEffectInstance speed = new MobEffectInstance(MobEffects.SPEED, 15);
            assertTrue(
                    speed.tickServer(level, entity, () -> {}),
                    "Expected a non-damage effect to remain after one accelerated tick");
            assertEquals(
                    5,
                    speed.getDuration(),
                    "Expected every finite status effect duration to advance by ten");
            assertFalse(
                    speed.tickServer(level, entity, () -> {}),
                    "Expected a short status effect to expire without overshooting below zero");
            assertEquals(0, speed.getDuration(), "Expected finite duration to clamp at zero");

            final MobEffectInstance hidden = new MobEffectInstance(MobEffects.SPEED, 100, 0);
            final MobEffectInstance visible =
                    new MobEffectInstance(MobEffects.SPEED, 5, 1, false, true, true, hidden);
            final int[] transitions = {0};
            assertTrue(
                    visible.tickServer(level, entity, () -> transitions[0]++),
                    "Expected expiration to promote the hidden effect");
            assertEquals(
                    0, visible.getAmplifier(), "Expected the hidden amplifier to become active");
            assertEquals(
                    90,
                    visible.getDuration(),
                    "Expected the promoted hidden effect to advance on the same compressed timeline");
            assertEquals(1, transitions[0], "Expected one hidden-effect transition callback");

            for (int[] hiddenDurations :
                    new int[][] {
                        {55}, {18}, {MobEffectInstance.INFINITE_DURATION}, {16, 19}, {16, 55}
                    }) {
                AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
                final float vanillaHealing =
                        healingOverServerTicks(
                                context, 3 * VirtualTime.ACCELERATION, hiddenDurations);
                AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
                assertEquals(
                        vanillaHealing,
                        healingOverServerTicks(context, 3, hiddenDurations),
                        "Expected hidden effects lasting "
                                + Arrays.toString(hiddenDurations)
                                + " to heal as much in 3 accelerated ticks as in 30 vanilla ticks");
            }

            entity.setHealth(10.0F);
            final MobEffectInstance regeneration =
                    new MobEffectInstance(MobEffects.REGENERATION, 57);
            regeneration.tickServer(level, entity, () -> {});
            assertEquals(
                    11.0F,
                    entity.getHealth(),
                    "Expected generic periodic effects to detect ticks crossed by the compressed window");
            assertEquals(
                    47,
                    regeneration.getDuration(),
                    "Expected non-multiple durations to retain their phase");

            entity = createZombie(context);
            entity.setHealth(20.0F);
            MobEffectInstance poison = new MobEffectInstance(MobEffects.POISON, 12, 2);
            poison.tickServer(level, entity, () -> {});
            assertEquals(
                    19.0F,
                    entity.getHealth(),
                    "Expected a poison tick six virtual ticks after the last hit to stay inside the invincibility window");

            entity = createZombie(context);
            entity.setHealth(20.0F);
            MobEffectInstance wither = new MobEffectInstance(MobEffects.WITHER, 10, 3);
            wither.tickServer(level, entity, () -> {});
            assertEquals(
                    19.0F,
                    entity.getHealth(),
                    "Expected a wither tick five virtual ticks after the last hit to stay inside the invincibility window");

            AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
            final float vanillaPoisonDamage = poisonDamageOverServerTicks(context, 120);
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
            assertEquals(
                    vanillaPoisonDamage,
                    poisonDamageOverServerTicks(context, 12),
                    "Expected high-amplifier poison to deal the vanilla damage of 120 ticks in 12 accelerated ticks");

            AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
            final float vanillaCloudDamage = cloudDamageOverServerTicks(context, 40);
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
            assertTrue(
                    vanillaCloudDamage > 0.0F,
                    "Expected a harming cloud to hurt a mob standing in it");
            assertEquals(
                    vanillaCloudDamage,
                    cloudDamageOverServerTicks(context, 4),
                    "Expected a harming cloud to deal the vanilla damage of 40 ticks in 4 accelerated ticks");

            entity = createZombie(context);
            entity.setHealth(1.5F);
            poison = new MobEffectInstance(MobEffects.POISON, 12, 2);
            poison.tickServer(level, entity, () -> {});
            assertEquals(
                    0.5F,
                    entity.getHealth(),
                    "Expected poison to retain its nonlethal final-health behavior");
            assertTrue(entity.isAlive(), "Expected poison not to kill its target");

            entity = createZombie(context);
            entity.setHealth(1.0F);
            wither = new MobEffectInstance(MobEffects.WITHER, 10, 3);
            wither.tickServer(level, entity, () -> {});
            assertFalse(entity.isAlive(), "Expected wither to retain lethal final-health behavior");

            entity = createZombie(context);
            entity.setHealth(10.0F);
            final MobEffectInstance infinite =
                    new MobEffectInstance(
                            MobEffects.REGENERATION, MobEffectInstance.INFINITE_DURATION);
            infinite.tickServer(level, entity, () -> {});
            infinite.tickServer(level, entity, () -> {});
            assertEquals(
                    MobEffectInstance.INFINITE_DURATION,
                    infinite.getDuration(),
                    "Expected infinite effects to remain infinite");
            assertEquals(
                    11.0F,
                    entity.getHealth(),
                    "Expected consecutive infinite windows not to count the same scheduled tick twice");
        } finally {
            TestConfig.setAll(false, false, false, false);
        }

        context.succeed();
    }

    public static void mobAttacksUseCompressedTimeline(final GameTestHelper context) {
        try {
            TestConfig.setAll(false, false, false, false);
            for (int delay = 0; delay < EVOKER_FANGS_IN_LINE; delay++) {
                final int vanillaBiteTick = delay + EVOKER_FANGS_BITE_DELAY;
                AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
                assertEquals(
                        vanillaBiteTick,
                        serverTicksUntilFangsBite(context, delay),
                        "Expected vanilla evoker fangs with delay " + delay + " to bite on time");

                AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
                assertEquals(
                        Math.ceilDiv(vanillaBiteTick, VirtualTime.ACCELERATION),
                        serverTicksUntilFangsBite(context, delay),
                        "Expected accelerated evoker fangs with delay "
                                + delay
                                + " to bite within the server tick holding their virtual bite tick");
            }
        } finally {
            TestConfig.setAll(false, false, false, false);
        }

        context.succeed();
    }

    public static void attackCooldownIsImmediateForExistingAndJoiningPlayers(
            final GameTestHelper context) {
        final ServerLevel level = context.getLevel();
        final MinecraftServer server = level.getServer();
        ServerPlayer existingPlayer = null;
        ServerPlayer joiningPlayer = null;

        try {
            TestConfig.setAll(false, false, false, false);
            existingPlayer = TestPlayers.join(context);
            existingPlayer.resetAttackStrengthTicker();
            assertTrue(
                    existingPlayer.getAttackStrengthScale(0.0F) < 1.0F,
                    "Expected vanilla attack charge immediately after attacking");

            final ItemStack gatedWeapon = new ItemStack(Items.IRON_SWORD);
            gatedWeapon.set(DataComponents.MINIMUM_ATTACK_CHARGE, 1.0F);
            assertTrue(
                    existingPlayer.cannotAttackWithItem(gatedWeapon, 0),
                    "Expected vanilla minimum-charge enforcement");

            AcceleratedDamageConfigManager.config().setDisableAttackCooldown(true);
            assertEquals(
                    1.0F,
                    existingPlayer.getAttackStrengthScale(0.0F),
                    "Expected an existing player to become fully charged immediately");
            assertFalse(
                    existingPlayer.cannotAttackWithItem(gatedWeapon, 0),
                    "Expected the rule to bypass minimum-charge enforcement");

            joiningPlayer = TestPlayers.join(context);
            joiningPlayer.resetAttackStrengthTicker();
            assertEquals(
                    1.0F,
                    joiningPlayer.getAttackStrengthScale(0.0F),
                    "Expected a player joining while enabled to be fully charged immediately");

            AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);
            existingPlayer.resetAttackStrengthTicker();
            joiningPlayer.resetAttackStrengthTicker();
            assertTrue(
                    existingPlayer.getAttackStrengthScale(0.0F) < 1.0F,
                    "Expected disabling the rule to restore vanilla attack charge");
            assertTrue(
                    joiningPlayer.getAttackStrengthScale(0.0F) < 1.0F,
                    "Expected vanilla charge restoration for players that joined while enabled");
        } finally {
            TestConfig.setAll(false, false, false, false);
            removePlayer(server, existingPlayer);
            removePlayer(server, joiningPlayer);
        }

        context.succeed();
    }

    /**
     * A client works out the cooldown it shows from the attack speed the server sends it, so the
     * setting raises that attribute, and leaves nothing behind on the player.
     */
    public static void attackCooldownIsHiddenFromClientsWithoutATrace(
            final GameTestHelper context) {
        final MinecraftServer server = context.getLevel().getServer();
        ServerPlayer player = null;

        try {
            TestConfig.setAll(false, false, false, false);
            player = TestPlayers.join(context);
            for (final Item weapon : List.of(Items.IRON_AXE, Items.MACE)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
                tickPlayer(player);
                final AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);
                final Set<AttributeModifier> vanillaModifiers = attackSpeed.getModifiers();
                final float vanillaDelay = player.getCurrentItemAttackStrengthDelay();
                assertTrue(vanillaDelay > 20.0F, "Expected " + weapon + " to charge slowly");

                AcceleratedDamageConfigManager.config().setDisableAttackCooldown(true);
                player.getAttributes().getAttributesToSync().clear();
                tickPlayer(player);
                assertTrue(
                        player.getAttributes().getAttributesToSync().contains(attackSpeed),
                        "Expected the client to be told when the setting turns on");
                assertTrue(
                        player.getCurrentItemAttackStrengthDelay() <= 1.0F,
                        "Expected " + weapon + " to be ready a tick after a swing");
                assertTrue(
                        attackSpeed.getBaseValue() == Attributes.DEFAULT_ATTACK_SPEED,
                        "Expected item tooltips, which add the base value, to stay as they are");
                assertTrue(
                        attackSpeed.pack().modifiers().isEmpty(),
                        "Expected nothing to be saved with the player");
                player.getAttributes().getAttributesToSync().clear();
                tickPlayer(player);
                assertFalse(
                        player.getAttributes().getAttributesToSync().contains(attackSpeed),
                        "Expected no packet while nothing changes");

                player = server.getPlayerList().respawn(player, false, RemovalReason.KILLED);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
                tickPlayer(player);
                assertTrue(
                        player.getCurrentItemAttackStrengthDelay() <= 1.0F,
                        "Expected no cooldown after a respawn");

                AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);
                player.getAttributes().getAttributesToSync().clear();
                tickPlayer(player);
                final AttributeInstance restored = player.getAttribute(Attributes.ATTACK_SPEED);
                assertTrue(
                        player.getAttributes().getAttributesToSync().contains(restored),
                        "Expected the client to be told when the setting turns off");
                assertTrue(
                        restored.getModifiers().equals(vanillaModifiers),
                        "Expected only vanilla's modifiers once the setting is off");
                assertEquals(
                        vanillaDelay,
                        player.getCurrentItemAttackStrengthDelay(),
                        "Expected vanilla's cooldown once the setting is off");
            }
        } finally {
            TestConfig.setAll(false, false, false, false);
            removePlayer(server, player);
        }

        context.succeed();
    }

    /** Both halves of a player's tick: its attributes, and its equipment. */
    private static void tickPlayer(final ServerPlayer player) {
        player.tick();
        player.doTick();
    }

    public static void instantShootFiresBowCrossbowAndTrident(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();
        final MinecraftServer server = level.getServer();
        final ServerPlayer player = TestPlayers.join(context);
        final IronGolem[] target = {null};

        TestConfig.setAll(false, false, false, false);
        assertTrue(
                BowItem.getPowerForTime(1) < 1.0F,
                "Expected one tick not to fully charge a vanilla bow");
        TestConfig.setAll(false, false, false, true);
        assertEquals(
                1.0F,
                BowItem.getPowerForTime(1),
                "Expected one tick to fully charge a bow when instant shooting is enabled");
        final Vec3 playerPosition = context.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        player.snapTo(playerPosition.x, playerPosition.y, playerPosition.z);
        player.forceSetRotation(0.0F, false, 0.0F, false);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 16));

        final GameTestSequence sequence = context.startSequence();
        sequence.thenExecute(
                () -> {
                    target[0] = createTarget(context);
                    TestConfig.setAll(false, false, false, true);
                    aimForward(player);
                    final ItemStack bow = new ItemStack(Items.BOW);
                    player.setItemInHand(InteractionHand.MAIN_HAND, bow);
                    bow.use(level, player, InteractionHand.MAIN_HAND);
                    final boolean fired =
                            ((BowItem) Items.BOW)
                                    .releaseUsing(
                                            bow, level, player, bow.getUseDuration(player) - 1);
                    assertTrue(fired, "Expected the one-tick bow use to fire");
                    assertFalse(
                            level.getEntitiesOfClass(
                                            AbstractArrow.class,
                                            player.getBoundingBox().inflate(20.0))
                                    .isEmpty(),
                            "Expected the one-tick bow use to create an arrow");
                    directProjectilesAt(level, player, target[0], "bow");
                });
        sequence.thenWaitUntil(() -> assertDamaged(target[0], "bow"));
        sequence.thenExecute(
                () -> {
                    target[0].discard();
                    discardProjectiles(level, player.getBoundingBox().inflate(20.0));
                    target[0] = createTarget(context);
                    TestConfig.setAll(false, false, false, true);
                    aimForward(player);
                    final ItemStack crossbow = new ItemStack(Items.CROSSBOW);
                    player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
                    crossbow.use(level, player, InteractionHand.MAIN_HAND);
                    assertEquals(
                            0,
                            CrossbowItem.getChargeDuration(crossbow, player),
                            "Expected the enabled rule to set crossbow charge duration to zero");
                    assertFalse(
                            player.getProjectile(crossbow).isEmpty(),
                            "Expected the test player to have crossbow ammunition");
                    final int remainingUseDuration = crossbow.getUseDuration(player) - 1;
                    ((CrossbowItem) Items.CROSSBOW)
                            .onUseTick(level, player, crossbow, remainingUseDuration);
                    ((CrossbowItem) Items.CROSSBOW)
                            .releaseUsing(crossbow, level, player, remainingUseDuration);
                    assertTrue(
                            CrossbowItem.isCharged(crossbow),
                            "Expected a crossbow to charge after one server tick");
                    crossbow.use(level, player, InteractionHand.MAIN_HAND);
                    directProjectilesAt(level, player, target[0], "crossbow");
                });
        sequence.thenWaitUntil(() -> assertDamaged(target[0], "crossbow"));
        sequence.thenExecute(
                () -> {
                    target[0].discard();
                    discardProjectiles(level, player.getBoundingBox().inflate(20.0));
                    target[0] = createTarget(context);
                    TestConfig.setAll(false, false, false, true);
                    aimForward(player);
                    final ItemStack trident = new ItemStack(Items.TRIDENT);
                    player.setItemInHand(InteractionHand.MAIN_HAND, trident);
                    trident.use(level, player, InteractionHand.MAIN_HAND);
                    final boolean thrown =
                            ((TridentItem) Items.TRIDENT)
                                    .releaseUsing(
                                            trident,
                                            level,
                                            player,
                                            trident.getUseDuration(player) - 1);
                    assertTrue(thrown, "Expected a trident to throw after one server tick");
                    directProjectilesAt(level, player, target[0], "trident");
                });
        sequence.thenWaitUntil(() -> assertDamaged(target[0], "trident"));
        sequence.thenExecute(
                () -> {
                    target[0].discard();
                    discardProjectiles(level, player.getBoundingBox().inflate(20.0));
                    TestConfig.setAll(false, false, false, false);
                    final ItemStack trident = new ItemStack(Items.TRIDENT);
                    player.setItemInHand(InteractionHand.MAIN_HAND, trident);
                    trident.use(level, player, InteractionHand.MAIN_HAND);
                    final boolean thrown =
                            ((TridentItem) Items.TRIDENT)
                                    .releaseUsing(
                                            trident,
                                            level,
                                            player,
                                            trident.getUseDuration(player) - 1);
                    assertFalse(
                            thrown,
                            "Expected disabling instant shooting to restore the vanilla trident threshold");
                    final ItemStack crossbow = new ItemStack(Items.CROSSBOW);
                    player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
                    crossbow.use(level, player, InteractionHand.MAIN_HAND);
                    final int remainingUseDuration = crossbow.getUseDuration(player) - 1;
                    ((CrossbowItem) Items.CROSSBOW)
                            .onUseTick(level, player, crossbow, remainingUseDuration);
                    ((CrossbowItem) Items.CROSSBOW)
                            .releaseUsing(crossbow, level, player, remainingUseDuration);
                    assertFalse(
                            CrossbowItem.isCharged(crossbow),
                            "Expected disabling instant shooting to restore vanilla crossbow charging");
                    removePlayer(server, player);
                });
        sequence.thenSucceed();
    }

    private static int serverTicksUntilFangsBite(
            final GameTestHelper context, final int warmupDelay) {
        final Zombie victim = context.spawn(EntityTypes.ZOMBIE, new Vec3(1.5, 2.0, 1.5));
        victim.setNoAi(true);
        final float health = victim.getHealth();
        final Vec3 position = victim.position();
        final EvokerFangs fangs =
                new EvokerFangs(
                        context.getLevel(),
                        position.x,
                        position.y,
                        position.z,
                        0.0F,
                        warmupDelay,
                        null);
        try {
            for (int tick = 1; tick <= 30; tick++) {
                fangs.tick();
                if (victim.getHealth() < health) {
                    return tick;
                }
            }
            return -1;
        } finally {
            fangs.discard();
            victim.discard();
        }
    }

    /// The zombie is never added to the level, but block contact still applies, so it stands in the
    /// test's empty structure. The GameTest world can have terrain at the origin: on 26.3 a zombie
    /// left at 0,0,0 stood in sandstone and took suffocation damage.
    private static Zombie createZombie(final GameTestHelper context) {
        final Zombie zombie =
                EntityTypes.ZOMBIE.create(context.getLevel(), EntitySpawnReason.COMMAND);
        if (zombie == null) {
            throw new AssertionError("Expected to create a zombie");
        }
        zombie.setPos(context.absoluteVec(new Vec3(3.5, 3.0, 3.5)));
        return zombie;
    }

    private static IronGolem createTarget(final GameTestHelper context) {
        final IronGolem target = context.spawn(EntityTypes.IRON_GOLEM, new Vec3(2.5, 2.0, 6.0));
        target.setNoAi(true);
        target.setHealth(target.getMaxHealth());
        return target;
    }

    private static void tickBase(final Zombie zombie, final int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            zombie.baseTick();
        }
    }

    private static Villager createFreezable(final GameTestHelper context) {
        final Villager villager =
                EntityTypes.VILLAGER.create(context.getLevel(), EntitySpawnReason.COMMAND);
        if (villager == null) {
            throw new AssertionError("Expected to create a villager");
        }
        villager.setPos(context.absoluteVec(new Vec3(3.5, 3.0, 3.5)));
        return villager;
    }

    private static void tickFreeze(final Villager entity, final int applications) {
        for (int application = 1; application <= applications; application++) {
            entity.setTicksFrozen(entity.getTicksRequiredToFreeze() + 20);
            entity.tickCount = application * 4;
            entity.baseTick();
            entity.aiStep();
        }
    }

    private static float cloudDamageOverServerTicks(
            final GameTestHelper context, final int serverTicks) {
        final Pig victim = context.spawn(EntityTypes.PIG, new Vec3(1.5, 2.0, 1.5));
        victim.setNoAi(true);
        final float health = victim.getHealth();
        final Vec3 position = victim.position();
        final AreaEffectCloud cloud =
                new AreaEffectCloud(context.getLevel(), position.x, position.y, position.z);
        cloud.setRadius(3.0F);
        cloud.setWaitTime(0);
        cloud.setDuration(600);
        cloud.addEffect(new MobEffectInstance(MobEffects.INSTANT_DAMAGE));
        try {
            for (int tick = 0; tick < serverTicks && !cloud.isRemoved(); tick++) {
                cloud.tickCount++;
                cloud.tick();
            }
            return health - victim.getHealth();
        } finally {
            cloud.discard();
            victim.discard();
        }
    }

    private static float healingOverServerTicks(
            final GameTestHelper context, final int serverTicks, final int... hiddenDurations) {
        final Zombie entity = createZombie(context);
        entity.setHealth(1.0F);
        MobEffectInstance effect = null;
        for (int i = hiddenDurations.length - 1; i >= 0; i--) {
            effect = regeneration(hiddenDurations[i], hiddenDurations.length - i, effect);
        }
        effect = regeneration(13, hiddenDurations.length + 1, effect);
        // At this age an infinite effect that restarted its count on promotion heals once less.
        entity.tickCount = 2;
        for (int tick = 0; tick < serverTicks; tick++) {
            entity.tickCount++;
            if (!effect.tickServer(context.getLevel(), entity, () -> {})) {
                break;
            }
        }
        return entity.getHealth() - 1.0F;
    }

    private static MobEffectInstance regeneration(
            final int duration, final int amplifier, final MobEffectInstance hidden) {
        return new MobEffectInstance(
                MobEffects.REGENERATION, duration, amplifier + 2, false, true, true, hidden);
    }

    private static float poisonDamageOverServerTicks(
            final GameTestHelper context, final int serverTicks) {
        final ServerLevel level = context.getLevel();
        final Zombie entity = createZombie(context);
        entity.setHealth(20.0F);
        final MobEffectInstance poison = new MobEffectInstance(MobEffects.POISON, 120, 2);
        for (int tick = 0; tick < serverTicks; tick++) {
            entity.baseTick();
            poison.tickServer(level, entity, () -> {});
        }
        return 20.0F - entity.getHealth();
    }

    private static void aimForward(final ServerPlayer player) {
        player.forceSetRotation(0.0F, false, 0.0F, false);
    }

    private static void assertDamaged(final IronGolem target, final String weapon) {
        assertTrue(
                target != null && target.getHealth() < target.getMaxHealth(),
                "Expected the one-tick " + weapon + " shot to damage its target");
    }

    private static void directProjectilesAt(
            final ServerLevel level,
            final ServerPlayer player,
            final IronGolem target,
            final String weapon) {
        final List<AbstractArrow> projectiles =
                level.getEntitiesOfClass(
                        AbstractArrow.class, player.getBoundingBox().inflate(20.0));
        assertFalse(
                projectiles.isEmpty(),
                "Expected the one-tick " + weapon + " use to create a projectile");
        final Vec3 targetCenter = target.getBoundingBox().getCenter();
        for (AbstractArrow projectile : projectiles) {
            projectile.setDeltaMovement(
                    targetCenter.subtract(projectile.position()).normalize().scale(3.0));
        }
        for (int tick = 0; tick < 3 && target.getHealth() == target.getMaxHealth(); tick++) {
            for (AbstractArrow projectile : projectiles) {
                if (!projectile.isRemoved()) {
                    projectile.tick();
                }
            }
        }
    }

    private static void discardProjectiles(final ServerLevel level, final AABB bounds) {
        for (AbstractArrow projectile : level.getEntitiesOfClass(AbstractArrow.class, bounds)) {
            projectile.discard();
        }
    }

    private static void removePlayer(final MinecraftServer server, final ServerPlayer player) {
        if (player != null && server.getPlayerList().getPlayer(player.getUUID()) != null) {
            server.getPlayerList().remove(player);
        }
    }

    private static void assertTrue(final boolean condition, final String message) {
        if (!condition) {
            throw new GameTestAssertException(Component.literal(message), 0);
        }
    }

    private static void assertFalse(final boolean condition, final String message) {
        assertTrue(!condition, message);
    }

    private static void assertEquals(final int expected, final int actual, final String message) {
        if (expected != actual) {
            throw new GameTestAssertException(
                    Component.literal(message + ": expected " + expected + ", found " + actual), 0);
        }
    }

    private static void assertEquals(
            final float expected, final float actual, final String message) {
        if (Float.compare(expected, actual) != 0) {
            throw new GameTestAssertException(
                    Component.literal(message + ": expected " + expected + ", found " + actual), 0);
        }
    }
}

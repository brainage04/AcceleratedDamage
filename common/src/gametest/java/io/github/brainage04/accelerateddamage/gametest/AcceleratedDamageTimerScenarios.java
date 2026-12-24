package io.github.brainage04.accelerateddamage.gametest;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class AcceleratedDamageTimerScenarios {
    private AcceleratedDamageTimerScenarios() {}

    public static void airDryingHealingAndMobWeapons(final GameTestHelper context) {
        TestConfig.setAll(false, false, false, false);
        final boolean previous = AcceleratedDamageConfigManager.config().fasterEffectTicking();
        try {
            for (boolean enabled : new boolean[] {false, true}) {
                AcceleratedDamageConfigManager.config().setFasterEffectTicking(enabled);
                final int elapsed = enabled ? 10 : 1;
                assertAirLoss(context, EntityTypes.COD, elapsed);
                assertAirLoss(context, EntityTypes.SALMON, elapsed);
                assertAirLoss(context, EntityTypes.AXOLOTL, elapsed);
                assertAirLoss(context, EntityTypes.NAUTILUS, elapsed);
                assertDrowning(context, enabled);

                final Allay allay = create(context, EntityTypes.ALLAY);
                allay.setHealth(5.0F);
                allay.tickCount = 1;
                allay.aiStep();
                context.assertTrue(
                        allay.getHealth() == (enabled ? 6.0F : 5.0F),
                        "Allay self-healing must follow the selected timeline");

                final Mob archer = create(context, EntityTypes.SKELETON);
                archer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                archer.startUsingItem(InteractionHand.MAIN_HAND);
                archer.tick();
                context.assertTrue(
                        archer.getTicksUsingItem() == elapsed,
                        "Mob bow draw must advance once per virtual tick");
                archer.stopUsingItem();

                final Mob eater = create(context, EntityTypes.ZOMBIE);
                eater.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
                eater.startUsingItem(InteractionHand.MAIN_HAND);
                eater.tick();
                context.assertTrue(
                        eater.getTicksUsingItem() == 1,
                        "Non-weapon item use must keep vanilla speed");
            }
        } finally {
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(previous);
        }
        assertConsumingTimes(context);
        context.succeed();
    }

    private static void assertConsumingTimes(final GameTestHelper context) {
        final boolean previous = AcceleratedDamageConfigManager.config().fasterConsuming();
        final ServerPlayer player = TestPlayers.join(context);
        try {
            for (LivingEntity eater : List.of(player, create(context, EntityTypes.ZOMBIE))) {
                AcceleratedDamageConfigManager.config().setFasterConsuming(false);
                assertUseTicks(context, eater, Items.GOLDEN_APPLE, 32);
                assertUseTicks(context, eater, Items.DRIED_KELP, 16);
                assertUseTicks(context, eater, Items.HONEY_BOTTLE, 40);
                assertUseTicks(context, eater, Items.POTION, 32);
                assertUseTicks(context, eater, Items.MILK_BUCKET, 32);
                AcceleratedDamageConfigManager.config().setFasterConsuming(true);
                assertUseTicks(context, eater, Items.GOLDEN_APPLE, 3);
                assertUseTicks(context, eater, Items.DRIED_KELP, 2);
                assertUseTicks(context, eater, Items.HONEY_BOTTLE, 4);
                assertUseTicks(context, eater, Items.POTION, 3);
                assertUseTicks(context, eater, Items.MILK_BUCKET, 3);
            }
        } finally {
            AcceleratedDamageConfigManager.config().setFasterConsuming(previous);
            context.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static void assertUseTicks(
            final GameTestHelper context,
            final LivingEntity eater,
            final Item item,
            final int expected) {
        eater.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        eater.startUsingItem(InteractionHand.MAIN_HAND);
        int ticks = 0;
        while (eater.isUsingItem() && ticks <= expected) {
            if (eater instanceof ServerPlayer player) {
                player.doTick();
            } else {
                eater.tick();
            }
            ticks++;
        }
        context.assertTrue(
                ticks == expected && !eater.isUsingItem(),
                eater.getType()
                        + " must finish "
                        + item
                        + " in "
                        + expected
                        + " ticks, not "
                        + ticks);
    }

    public static void hungerAndStingingAndCreeperFuses(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();
        TestConfig.setAll(false, false, false, false);
        final boolean previous = AcceleratedDamageConfigManager.config().fasterEffectTicking();
        final ServerPlayer player = TestPlayers.join(context);
        try {
            player.setGameMode(GameType.SURVIVAL);
            for (boolean enabled : new boolean[] {false, true}) {
                AcceleratedDamageConfigManager.config().setFasterEffectTicking(enabled);
                player.getFoodData().setFoodLevel(20);
                player.getFoodData().setSaturation(5.0F);
                player.setHealth(10.0F);
                for (int tick = 0; tick < 2; tick++) {
                    player.doTick();
                }
                context.assertTrue(
                        enabled ? player.getHealth() > 10.0F : player.getHealth() == 10.0F,
                        "Saturated hunger healing must run ten times faster only when enabled");

                final EnderDragon dragon = create(context, EntityTypes.ENDER_DRAGON);
                dragon.setPos(player.getEyePosition().subtract(0.0, dragon.getEyeHeight(), 0.0));
                dragon.getPhaseManager().setPhase(EnderDragonPhase.SITTING_SCANNING);
                for (int tick = 0; tick < 3; tick++) {
                    dragon.getPhaseManager().getCurrentPhase().doServerTick(level);
                }
                context.assertTrue(
                        (dragon.getPhaseManager().getCurrentPhase().getPhase()
                                        == EnderDragonPhase.SITTING_ATTACKING)
                                == enabled,
                        "A perched dragon must attack within three ticks only when accelerated");

                final Creeper creeper = create(context, EntityTypes.CREEPER);
                creeper.ignite();
                for (int tick = 0; tick < 3; tick++) {
                    creeper.tick();
                }
                context.assertTrue(
                        creeper.isRemoved() == enabled,
                        "An ignited creeper must finish its thirty-tick fuse in three accelerated ticks");

                final Bee bee = create(context, EntityTypes.BEE);
                bee.setNoAi(false);
                bee.getRandom().setSeed(0L);
                context.assertTrue(
                        bee.doHurtTarget(level, create(context, EntityTypes.COW)),
                        "The bee must sting a real target before its lifetime is measured");
                for (int tick = 0; tick < 120 && bee.isAlive(); tick++) {
                    bee.tick();
                }
                context.assertTrue(
                        bee.isAlive() != enabled,
                        "A stung bee must exhaust its lifetime within 120 accelerated ticks, not 120 vanilla ticks");
            }
        } finally {
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(previous);
            level.getServer().getPlayerList().remove(player);
        }
        context.succeed();
    }

    public static void lingeringCloudsExpireOnTheSelectedTimeline(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();
        TestConfig.setAll(false, false, false, false);
        final boolean previous = AcceleratedDamageConfigManager.config().fasterEffectTicking();
        try {
            for (boolean enabled : new boolean[] {false, true}) {
                AcceleratedDamageConfigManager.config().setFasterEffectTicking(enabled);
                final Vec3 position = context.absoluteVec(new Vec3(3.5, 3.0, 3.5));
                final AreaEffectCloud cloud =
                        new AreaEffectCloud(level, position.x, position.y, position.z);
                cloud.setWaitTime(0);
                cloud.setDuration(30);
                try {
                    for (int tick = 0; tick < 3; tick++) {
                        // ServerLevel normally advances entity age before calling tick().
                        cloud.tickCount++;
                        cloud.tick();
                    }
                    context.assertTrue(
                            cloud.isRemoved() == enabled,
                            "A thirty-tick lingering cloud must expire after three ticks only when accelerated");
                } finally {
                    cloud.discard();
                }
            }
        } finally {
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(previous);
        }
        context.succeed();
    }

    public static void healingMeleeAndRamCooldowns(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();
        TestConfig.setAll(false, false, false, false);
        final boolean previous = AcceleratedDamageConfigManager.config().fasterEffectTicking();
        try {
            for (boolean enabled : new boolean[] {false, true}) {
                AcceleratedDamageConfigManager.config().setFasterEffectTicking(enabled);
                final HappyGhast ghast = create(context, EntityTypes.HAPPY_GHAST);
                ghast.setHealth(5.0F);
                ghast.tickCount = 60;
                ghast.aiStep();
                context.assertTrue(
                        ghast.getHealth() == (enabled ? 6.0F : 5.0F),
                        "A dry happy ghast must heal on its compressed sixty-tick interval only when enabled");

                assertHorseHealing(context, enabled);

                final Zombie attacker = create(context, EntityTypes.ZOMBIE);
                final LivingEntity victim = create(context, EntityTypes.IRON_GOLEM);
                victim.setPos(attacker.position().add(0.5, 0.0, 0.0));
                attacker.setTarget(victim);
                final MeleeAttackGoal goal = new MeleeAttackGoal(attacker, 1.0, true);
                try {
                    goal.tick();
                    final float firstHealth = victim.getHealth();
                    context.assertTrue(
                            firstHealth < victim.getMaxHealth(),
                            "The melee fixture must land its initial attack");
                    for (int tick = 0; tick < 2; tick++) {
                        victim.damageCooldownTime = 0;
                        goal.tick();
                    }
                    context.assertTrue(
                            (victim.getHealth() < firstHealth) == enabled,
                            "A twenty-tick melee cooldown must allow another hit after two accelerated ticks");
                } finally {
                    goal.stop();
                }

                final Goat goat = create(context, EntityTypes.GOAT);
                goat.getBrain().setMemory(MemoryModuleType.RAM_COOLDOWN_TICKS, 20);
                final CountDownCooldownTicks countdown =
                        new CountDownCooldownTicks(MemoryModuleType.RAM_COOLDOWN_TICKS);
                context.assertTrue(
                        countdown.tryStart(level, goat, 0L),
                        "The ram cooldown behavior must start");
                for (int tick = 1; tick <= 3; tick++) {
                    countdown.tickOrStop(level, goat, tick);
                }
                context.assertTrue(
                        goat.getBrain().getMemory(MemoryModuleType.RAM_COOLDOWN_TICKS).isEmpty()
                                == enabled,
                        "Ram cooldown memory must expire on the compressed timeline only when enabled");
            }
        } finally {
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(previous);
        }
        context.succeed();
    }

    public static void beaconAndConduitPulses(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();
        context.startSequence()
                .thenWaitUntil(
                        () ->
                                context.assertTrue(
                                        level.getGameTime() % 80L == 8L,
                                        "Waiting for a non-vanilla beacon and conduit pulse boundary"))
                .thenExecute(() -> assertBlockPulses(context))
                .thenSucceed();
    }

    private static void assertBlockPulses(final GameTestHelper context) {
        final ServerLevel level = context.getLevel();
        TestConfig.setAll(false, false, false, false);
        final boolean previous = AcceleratedDamageConfigManager.config().fasterEffectTicking();
        final BlockPos center = context.absolutePos(new BlockPos(3, 3, 3));
        final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
        final ServerPlayer player = TestPlayers.join(context);
        try {
            for (BlockPos pos :
                    BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
                originalBlocks.put(pos.immutable(), level.getBlockState(pos));
            }
            for (int x = -2; x <= 2; x++) {
                for (int y = -2; y <= 2; y++) {
                    for (int z = -2; z <= 2; z++) {
                        final boolean frame = y == 0 && (Math.abs(x) == 2 || Math.abs(z) == 2);
                        level.setBlockAndUpdate(
                                center.offset(x, y, z),
                                (frame ? Blocks.PRISMARINE : Blocks.WATER).defaultBlockState());
                    }
                }
            }
            player.setPos(Vec3.atCenterOf(center));
            player.baseTick();
            final ConduitBlockEntity conduit =
                    new ConduitBlockEntity(center, Blocks.CONDUIT.defaultBlockState());
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
            ConduitBlockEntity.serverTick(level, center, conduit.getBlockState(), conduit);
            context.assertTrue(
                    !conduit.isActive() && !player.hasEffect(MobEffects.CONDUIT_POWER),
                    "A vanilla conduit must not pulse on an eight-tick boundary");
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
            ConduitBlockEntity.serverTick(level, center, conduit.getBlockState(), conduit);
            context.assertTrue(
                    conduit.isActive() && player.hasEffect(MobEffects.CONDUIT_POWER),
                    "An accelerated conduit must activate and grant power on its four-tick pulse");
            player.removeEffect(MobEffects.CONDUIT_POWER);

            for (BlockPos pos : originalBlocks.keySet()) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(
                            center.offset(x, -1, z), Blocks.IRON_BLOCK.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(center, Blocks.BEACON.defaultBlockState());
            final BeaconBlockEntity beacon = (BeaconBlockEntity) level.getBlockEntity(center);
            context.assertTrue(beacon != null, "The beacon fixture must create a block entity");
            final Field primaryPower = BeaconBlockEntity.class.getDeclaredField("primaryPower");
            primaryPower.setAccessible(true);
            primaryPower.set(beacon, MobEffects.SPEED);
            player.setPos(Vec3.atCenterOf(center.above()));
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);
            for (int tick = 0; tick < 3; tick++) {
                BeaconBlockEntity.tick(level, center, beacon.getBlockState(), beacon);
            }
            context.assertTrue(
                    !player.hasEffect(MobEffects.SPEED),
                    "A vanilla beacon must not pulse on an eight-tick boundary");
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(true);
            BeaconBlockEntity.tick(level, center, beacon.getBlockState(), beacon);
            context.assertTrue(
                    player.hasEffect(MobEffects.SPEED),
                    "An accelerated beacon must grant its selected effect on an eight-tick pulse");
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not configure the beacon's selected effect", exception);
        } finally {
            player.removeEffect(MobEffects.SPEED);
            level.getServer().getPlayerList().remove(player);
            for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
                level.setBlockAndUpdate(entry.getKey(), entry.getValue());
            }
            AcceleratedDamageConfigManager.config().setFasterEffectTicking(previous);
        }
    }

    private static void assertDrowning(final GameTestHelper context, final boolean enabled) {
        final BlockPos feet = new BlockPos(3, 3, 3);
        context.setBlock(feet, Blocks.WATER);
        context.setBlock(feet.above(), Blocks.WATER);
        try {
            final LivingEntity swimmer = create(context, EntityTypes.COW);
            swimmer.baseTick();
            swimmer.setAirSupply(0);
            for (int tick = 0; tick < 3; tick++) {
                swimmer.baseTick();
            }
            context.assertTrue(
                    (swimmer.getHealth() < swimmer.getMaxHealth()) == enabled,
                    "Drowning must hurt within three ticks only when accelerated");
        } finally {
            context.setBlock(feet.above(), Blocks.AIR);
            context.setBlock(feet, Blocks.AIR);
        }
    }

    /** A horse heals with a chance of 1 in 900 per vanilla tick: about 2 or 20 times here. */
    private static void assertHorseHealing(final GameTestHelper context, final boolean enabled) {
        final Horse horse = create(context, EntityTypes.HORSE);
        horse.getRandom().setSeed(0L);
        int heals = 0;
        for (int tick = 0; tick < 1800; tick++) {
            horse.setHealth(1.0F);
            horse.aiStep();
            if (horse.getHealth() > 1.0F) {
                heals++;
            }
        }
        context.assertTrue(
                (heals >= 8) == enabled,
                "A horse must heal ten times as often only when accelerated, not "
                        + heals
                        + " times");
    }

    private static <T extends LivingEntity> void assertAirLoss(
            final GameTestHelper context, final EntityType<T> type, final int elapsed) {
        final T animal = create(context, type);
        if (animal instanceof Mob mob) {
            mob.setNoAi(false);
        }
        animal.setAirSupply(100);
        animal.baseTick();
        context.assertTrue(
                animal.getAirSupply() == 100 - elapsed,
                type.toShortString() + " must dry out on the selected timeline");
    }

    private static <T extends LivingEntity> T create(
            final GameTestHelper context, final EntityType<T> type) {
        final T entity = type.create(context.getLevel(), EntitySpawnReason.COMMAND);
        if (entity == null) {
            throw new AssertionError("Could not create " + type);
        }
        final Vec3 position = context.absoluteVec(new Vec3(3.5, 3.0, 3.5));
        entity.setPos(position);
        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
        }
        return entity;
    }
}

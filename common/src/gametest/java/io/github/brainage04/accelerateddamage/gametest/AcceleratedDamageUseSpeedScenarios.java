package io.github.brainage04.accelerateddamage.gametest;

import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.SpearAttack;
import net.minecraft.world.entity.ai.goal.SpearUseGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/// Tridents and spears count their use on the same compressed timeline as bows and crossbows, for
/// players and mobs alike. A Riptide trident keeps vanilla's count, because the client decides
/// whether the launch happens and still counts its own ticks.
public final class AcceleratedDamageUseSpeedScenarios {
    /// The most ticks a goal or behaviour may run before the engagement has to be over.
    private static final int ENGAGEMENT_CAP_TICKS = 5000;

    private AcceleratedDamageUseSpeedScenarios() {}

    public static void tridentsAndSpearsCountUseOnTheSelectedTimeline(GameTestHelper context) {
        ServerLevel level = context.getLevel();
        boolean previous = level.getGameRules().get(ModGameRules.FASTER_EFFECT_TICKING);
        try {
            for (boolean enabled : new boolean[] {false, true}) {
                level.getGameRules()
                        .set(ModGameRules.FASTER_EFFECT_TICKING, enabled, level.getServer());
                int elapsed = enabled ? VirtualTime.ACCELERATION : 1;
                assertTicksUsed(context, new ItemStack(Items.TRIDENT), elapsed, "A trident draw");
                assertTicksUsed(
                        context, new ItemStack(Items.IRON_SPEAR), elapsed, "A spear charge");
                assertTicksUsed(context, riptideTrident(level), 1, "A Riptide trident's charge");
                assertTicksUsed(context, new ItemStack(Items.SHIELD), 1, "A raised shield");
            }
        } finally {
            level.getGameRules()
                    .set(ModGameRules.FASTER_EFFECT_TICKING, previous, level.getServer());
        }
        context.succeed();
    }

    /// A player's tap on the trident throws after one tick of the hold only when the rule is on.
    public static void playerThrowsTridentAfterOneTickOnlyWhenAccelerated(GameTestHelper context) {
        ServerLevel level = context.getLevel();
        boolean previousEffects = level.getGameRules().get(ModGameRules.FASTER_EFFECT_TICKING);
        boolean previousShoot = level.getGameRules().get(ModGameRules.INSTANT_SHOOT);
        ServerPlayer player = MockPlayers.spawn(context);
        try {
            player.setGameMode(GameType.SURVIVAL);
            // The mock player joins at the world origin, outside the test's area.
            player.setPos(context.absoluteVec(new Vec3(3.5, 3.0, 3.5)));
            level.getGameRules().set(ModGameRules.INSTANT_SHOOT, false, level.getServer());
            for (boolean enabled : new boolean[] {false, true}) {
                level.getGameRules()
                        .set(ModGameRules.FASTER_EFFECT_TICKING, enabled, level.getServer());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT));
                player.startUsingItem(InteractionHand.MAIN_HAND);
                player.doTick();
                player.releaseUsingItem();
                AABB around = player.getBoundingBox().inflate(8.0);
                List<ThrownTrident> thrown = level.getEntitiesOfClass(ThrownTrident.class, around);
                int count = thrown.size();
                thrown.forEach(Entity::discard);
                if (count != (enabled ? 1 : 0)) {
                    throw new AssertionError(
                            "Expected a trident held for one tick to be thrown exactly when the"
                                    + " rule is on, rule "
                                    + enabled
                                    + " threw "
                                    + count);
                }
            }
        } finally {
            level.getGameRules()
                    .set(ModGameRules.FASTER_EFFECT_TICKING, previousEffects, level.getServer());
            level.getGameRules().set(ModGameRules.INSTANT_SHOOT, previousShoot, level.getServer());
            if (level.getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
                level.getServer().getPlayerList().remove(player);
            }
        }
        context.succeed();
    }

    /// The zombie's spear goal and the piglin's spear behaviour end a charge after a fixed number
    /// of their own ticks. With the rule on the item use ends ten times sooner, so the goal and the
    /// behaviour end the charge ten times sooner too, or the mob would walk on with a spent spear.
    public static void mobSpearEngagementFollowsTheSelectedTimeline(GameTestHelper context) {
        ServerLevel level = context.getLevel();
        boolean previous = level.getGameRules().get(ModGameRules.FASTER_EFFECT_TICKING);
        try {
            level.getGameRules().set(ModGameRules.FASTER_EFFECT_TICKING, false, level.getServer());
            int vanillaGoal = goalEngagementTicks(context);
            int vanillaBehaviour = behaviourEngagementTicks(context);
            level.getGameRules().set(ModGameRules.FASTER_EFFECT_TICKING, true, level.getServer());
            int acceleratedGoal = goalEngagementTicks(context);
            int acceleratedBehaviour = behaviourEngagementTicks(context);
            assertEngagement("The zombie's spear goal", vanillaGoal, acceleratedGoal);
            assertEngagement(
                    "The piglin's spear behaviour", vanillaBehaviour, acceleratedBehaviour);
        } finally {
            level.getGameRules()
                    .set(ModGameRules.FASTER_EFFECT_TICKING, previous, level.getServer());
        }
        context.succeed();
    }

    private static void assertEngagement(String what, int vanilla, int accelerated) {
        int expected = Math.max(1, vanilla / VirtualTime.ACCELERATION);
        if (vanilla <= VirtualTime.ACCELERATION || accelerated != expected) {
            throw new AssertionError(
                    what
                            + " must end a charge in a tenth of vanilla's "
                            + vanilla
                            + " ticks, expected "
                            + expected
                            + ", found "
                            + accelerated);
        }
    }

    /// Ticks the zombie's goal runs before it lets go of the spear.
    private static int goalEngagementTicks(GameTestHelper context) {
        Zombie zombie = create(context, EntityTypes.ZOMBIE);
        Zombie target = create(context, EntityTypes.ZOMBIE);
        zombie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SPEAR));
        zombie.setTarget(target);
        SpearUseGoal<Zombie> goal = new SpearUseGoal<>(zombie, 1.0, 1.0, 10.0F, 2.0F);
        goal.start();
        try {
            for (int tick = 1; tick <= ENGAGEMENT_CAP_TICKS; tick++) {
                goal.tick();
                if (!zombie.isUsingItem()) {
                    return tick;
                }
            }
            throw new AssertionError("Expected the zombie to let go of its spear");
        } finally {
            goal.stop();
        }
    }

    /// The charge time the piglin's spear behaviour starts with.
    private static int behaviourEngagementTicks(GameTestHelper context) {
        ServerLevel level = context.getLevel();
        Piglin piglin = create(context, EntityTypes.PIGLIN);
        Zombie target = create(context, EntityTypes.ZOMBIE);
        piglin.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SPEAR));
        piglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
        piglin.getBrain()
                .setMemory(MemoryModuleType.SPEAR_STATUS, SpearAttack.SpearStatus.CHARGING);
        SpearAttack behaviour = new SpearAttack(1.0, 1.0, 2.0F);
        if (!behaviour.tryStart(level, piglin, level.getGameTime())) {
            throw new AssertionError("Expected the piglin's spear behaviour to start");
        }
        try {
            return piglin.getBrain().getMemory(MemoryModuleType.SPEAR_ENGAGE_TIME).orElseThrow();
        } finally {
            behaviour.doStop(level, piglin, level.getGameTime());
        }
    }

    private static void assertTicksUsed(
            GameTestHelper context, ItemStack stack, int expected, String what) {
        Zombie user = create(context, EntityTypes.ZOMBIE);
        user.setItemInHand(InteractionHand.MAIN_HAND, stack);
        user.startUsingItem(InteractionHand.MAIN_HAND);
        user.tick();
        context.assertTrue(
                user.getTicksUsingItem() == expected,
                what
                        + " must advance "
                        + expected
                        + " ticks in one server tick, it advanced "
                        + user.getTicksUsingItem());
        user.stopUsingItem();
    }

    private static ItemStack riptideTrident(ServerLevel level) {
        ItemStack trident = new ItemStack(Items.TRIDENT);
        trident.enchant(
                level.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.RIPTIDE),
                1);
        return trident;
    }

    private static <T extends Mob> T create(GameTestHelper context, EntityType<T> type) {
        T entity = type.create(context.getLevel(), EntitySpawnReason.COMMAND);
        if (entity == null) {
            throw new AssertionError("Could not create " + type);
        }
        entity.setPos(context.absoluteVec(new Vec3(3.5, 3.0, 3.5)));
        entity.setNoAi(true);
        return entity;
    }
}

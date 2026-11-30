package io.github.brainage04.accelerateddamage.gametest;

import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.SpearAttack;
import net.minecraft.world.entity.ai.goal.SpearUseGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.AddValue;
import net.minecraft.world.item.enchantment.effects.AllOf;
import net.minecraft.world.item.enchantment.effects.RemoveBinomial;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/// Tridents and spears count their use on the same compressed timeline as bows and crossbows, for
/// players and mobs alike. A Riptide trident keeps vanilla's count, because the client decides
/// whether the launch happens and still counts its own ticks.
public final class AcceleratedDamageUseSpeedScenarios {
    /// The most ticks a goal or behaviour may run before the engagement has to be over.
    private static final int ENGAGEMENT_CAP_TICKS = 5000;

    /// A tick count for the short test spear that no real spear's window comes near.
    private static final int SHORT_SPEAR_WINDOW_TICKS = 25;

    private static final int SHORT_SPEAR_CONTACT_COOLDOWN_TICKS = 10;

    /// The goal ticks every other server tick ({@code Mob.java:717-731}).
    private static final int GOAL_TICK_INTERVAL = 2;

    /// The use ticks the random spin strength is read over. All of them falling the same way by
    /// chance has a probability of a half to this power.
    private static final int RANDOM_SPIN_TICKS = 40;

    private static final long RANDOM_SPIN_SEED = 20261201L;

    /// Where the attackers stand, facing south.
    private static final Vec3 ATTACKER_POSITION = new Vec3(3.5, 2.0, 3.5);

    /// Two blocks south of the attackers.
    private static final Vec3 VICTIM_POSITION = ATTACKER_POSITION.add(0.0, 0.0, 2.0);

    private AcceleratedDamageUseSpeedScenarios() {}

    /// The bytes per tick an accelerated trident use may allocate beyond a bow's.
    private static final long ALLOCATION_SLACK_BYTES_PER_TICK = 0L;

    /// Ticks the allocation of a trident's use is measured over.
    private static final int ALLOCATION_MEASURED_TICKS = 2000;

    /// How many times the allocation of each item's use is measured, the lowest taken.
    private static final int ALLOCATION_ROUNDS = 3;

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
                assertTicksUsed(
                        context, loyaltyTrident(level), elapsed, "A Loyalty trident's draw");
                assertTicksUsed(context, new ItemStack(Items.SHIELD), 1, "A raised shield");
                assertTicksUsed(
                        context,
                        withKineticComponent(new ItemStack(Items.APPLE)),
                        1,
                        "A consumable that also carries a kinetic component");
                assertTicksUsed(
                        context,
                        withKineticComponent(new ItemStack(Items.SHIELD)),
                        1,
                        "A blocking item that also carries a kinetic component");
            }
            level.getGameRules().set(ModGameRules.FASTER_EFFECT_TICKING, true, level.getServer());
            assertRiptideAddedMidUseKeepsVanillaSpeed(context, level);
            assertRandomSpinStrengthIsDecidedEveryTick(context);
            assertNoAllocationPerUseTick(context);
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

    /// A mob charging with a spear uses it through the weapon's whole damage duration and lands a
    /// stab, and lets go of it sooner with the rule on. The zombie's goal and the piglin's
    /// behaviour count the charge in their own ticks; the weapon's use tick runs before the AI each
    /// tick ({@code LivingEntity.java:2749-2751}), and a goal ticks every other tick ({@code
    /// Mob.java:717-731}).
    public static void mobSpearChargeLandsItsStabOnTheSelectedTimeline(GameTestHelper context) {
        ServerLevel level = context.getLevel();
        boolean previous = level.getGameRules().get(ModGameRules.FASTER_EFFECT_TICKING);
        try {
            level.getGameRules().set(ModGameRules.FASTER_EFFECT_TICKING, false, level.getServer());
            Charge vanillaGoal = chargeWithGoal(context, new ItemStack(Items.IRON_SPEAR));
            Charge vanillaBehaviour = chargeWithBehaviour(context, new ItemStack(Items.IRON_SPEAR));
            level.getGameRules().set(ModGameRules.FASTER_EFFECT_TICKING, true, level.getServer());
            Charge acceleratedGoal = chargeWithGoal(context, new ItemStack(Items.IRON_SPEAR));
            Charge acceleratedBehaviour =
                    chargeWithBehaviour(context, new ItemStack(Items.IRON_SPEAR));
            int windowTicks =
                    new ItemStack(Items.IRON_SPEAR)
                            .get(DataComponents.KINETIC_WEAPON)
                            .computeDamageUseDuration();
            int useTicks = Math.ceilDiv(windowTicks, VirtualTime.ACCELERATION) + 1;
            assertCharge(
                    "The zombie's spear goal",
                    vanillaGoal,
                    acceleratedGoal,
                    goalTicks(windowTicks),
                    goalTicks(useTicks + GOAL_TICK_INTERVAL));
            assertCharge(
                    "The piglin's spear behaviour",
                    vanillaBehaviour,
                    acceleratedBehaviour,
                    windowTicks,
                    useTicks);
            assertStabLands(
                    "The zombie's spear goal with a short spear",
                    chargeWithGoal(context, shortSpear(SHORT_SPEAR_WINDOW_TICKS)));
            assertStabLands(
                    "The piglin's spear behaviour with a short spear",
                    chargeWithBehaviour(context, shortSpear(SHORT_SPEAR_WINDOW_TICKS)));
            assertStabLands(
                    "The piglin's spear behaviour with a zero-tick damage window",
                    chargeWithBehaviour(context, shortSpear(0)));
        } finally {
            level.getGameRules()
                    .set(ModGameRules.FASTER_EFFECT_TICKING, previous, level.getServer());
        }
        context.succeed();
    }

    /// Server ticks until a goal's engagement countdown of {@code countdown} ends: {@code
    /// Goal.reducedTickDelay} halves it, and the goal's first tick is the tick the loop starts on.
    private static int goalTicks(int countdown) {
        return GOAL_TICK_INTERVAL * (Math.ceilDiv(countdown, GOAL_TICK_INTERVAL) - 1);
    }

    /// A mob lets go of the spear after exactly {@code vanillaTicks} server ticks with the rule off
    /// and {@code acceleratedTicks} with it on, and uses the weapon through as much of the damage
    /// window as in vanilla.
    private static void assertCharge(
            String what,
            Charge vanilla,
            Charge accelerated,
            int vanillaTicks,
            int acceleratedTicks) {
        if (vanilla.serverTicks() != vanillaTicks
                || accelerated.serverTicks() != acceleratedTicks) {
            throw new AssertionError(
                    what
                            + " must let go of its spear after "
                            + vanillaTicks
                            + " server ticks with the rule off and "
                            + acceleratedTicks
                            + " with it on, vanilla "
                            + vanilla.serverTicks()
                            + " ticks, accelerated "
                            + accelerated.serverTicks());
        }
        if (accelerated.mostTicksUsed() < vanilla.mostTicksUsed()) {
            throw new AssertionError(
                    what
                            + " must use its spear through as much of the damage duration as in"
                            + " vanilla, vanilla "
                            + vanilla.mostTicksUsed()
                            + " ticks used, accelerated "
                            + accelerated.mostTicksUsed());
        }
    }

    private static void assertStabLands(String what, Charge accelerated) {
        if (!accelerated.damaged()) {
            throw new AssertionError(
                    what
                            + " must land its stab with the rule on, it let go after "
                            + accelerated.serverTicks()
                            + " ticks having used the spear for "
                            + accelerated.mostTicksUsed()
                            + " ticks");
        }
    }

    private record Charge(int serverTicks, int mostTicksUsed, boolean damaged) {}

    /// A kinetic weapon whose damage window of {@code windowTicks} opens at once and needs no
    /// speed, so a stab lands as soon as its first use tick runs. Its attack range is the whole
    /// charge distance.
    private static ItemStack shortSpear(int windowTicks) {
        ItemStack spear = new ItemStack(Items.IRON_SPEAR);
        spear.set(
                DataComponents.KINETIC_WEAPON,
                new KineticWeapon(
                        SHORT_SPEAR_CONTACT_COOLDOWN_TICKS,
                        0,
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of(new KineticWeapon.Condition(windowTicks, 0.0F, 0.0F)),
                        0.0F,
                        0.0F,
                        Optional.empty(),
                        Optional.empty()));
        spear.set(DataComponents.ATTACK_RANGE, new AttackRange(0.0F, 4.0F, 0.0F, 4.0F, 0.3F, 1.0F));
        return spear;
    }

    /// Charges a zombie's spear goal at an iron golem two blocks away until the zombie lets go.
    private static Charge chargeWithGoal(GameTestHelper context, ItemStack spear) {
        Zombie attacker = create(context, EntityTypes.ZOMBIE);
        IronGolem victim = spawnVictim(context);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, spear);
        attacker.setTarget(victim);
        float health = victim.getHealth();
        SpearUseGoal<Zombie> goal = new SpearUseGoal<>(attacker, 1.0, 1.0, 10.0F, 2.0F);
        goal.start();
        int mostTicksUsed = 0;
        try {
            for (int tick = 0; tick <= ENGAGEMENT_CAP_TICKS; tick++) {
                if (tick > 0) {
                    attacker.tick();
                }
                if (tick % GOAL_TICK_INTERVAL == 0) {
                    goal.tick();
                }
                mostTicksUsed = Math.max(mostTicksUsed, attacker.getTicksUsingItem());
                if (!attacker.isUsingItem()) {
                    return new Charge(tick, mostTicksUsed, victim.getHealth() < health);
                }
            }
            throw new AssertionError("Expected the zombie to let go of its spear");
        } finally {
            goal.stop();
            victim.discard();
        }
    }

    /// Charges a piglin's spear behaviour at an iron golem two blocks away until the piglin lets
    /// go.
    private static Charge chargeWithBehaviour(GameTestHelper context, ItemStack spear) {
        ServerLevel level = context.getLevel();
        Piglin attacker = create(context, EntityTypes.PIGLIN);
        IronGolem victim = spawnVictim(context);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, spear);
        attacker.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, victim);
        attacker.getBrain()
                .setMemory(MemoryModuleType.SPEAR_STATUS, SpearAttack.SpearStatus.CHARGING);
        float health = victim.getHealth();
        SpearAttack behaviour = new SpearAttack(1.0, 1.0, 2.0F);
        long start = level.getGameTime();
        if (!behaviour.tryStart(level, attacker, start)) {
            throw new AssertionError("Expected the piglin's spear behaviour to start");
        }
        int mostTicksUsed = 0;
        try {
            for (int tick = 0; tick <= ENGAGEMENT_CAP_TICKS; tick++) {
                if (tick > 0) {
                    attacker.tick();
                }
                behaviour.tickOrStop(level, attacker, start + tick);
                mostTicksUsed = Math.max(mostTicksUsed, attacker.getTicksUsingItem());
                if (!attacker.isUsingItem()) {
                    return new Charge(tick, mostTicksUsed, victim.getHealth() < health);
                }
            }
            throw new AssertionError("Expected the piglin to let go of its spear");
        } finally {
            behaviour.doStop(level, attacker, start);
            victim.discard();
        }
    }

    private static IronGolem spawnVictim(GameTestHelper context) {
        IronGolem victim = context.spawn(EntityTypes.IRON_GOLEM, VICTIM_POSITION);
        victim.setNoAi(true);
        victim.setNoGravity(true);
        return victim;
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
        enchantRiptide(trident, level);
        return trident;
    }

    private static void enchantRiptide(ItemStack trident, ServerLevel level) {
        trident.enchant(
                level.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.RIPTIDE),
                1);
    }

    /// A trident that gets Riptide while it is being used goes back to vanilla speed on the next
    /// tick: the decision whether its use is a weapon's timer must not outlive the enchantments it
    /// was made from.
    private static void assertRiptideAddedMidUseKeepsVanillaSpeed(
            GameTestHelper context, ServerLevel level) {
        Zombie user = create(context, EntityTypes.ZOMBIE);
        ItemStack trident = new ItemStack(Items.TRIDENT);
        user.setItemInHand(InteractionHand.MAIN_HAND, trident);
        user.startUsingItem(InteractionHand.MAIN_HAND);
        user.tick();
        int accelerated = user.getTicksUsingItem();
        enchantRiptide(trident, level);
        user.tick();
        int added = user.getTicksUsingItem() - accelerated;
        user.stopUsingItem();
        if (accelerated != VirtualTime.ACCELERATION || added != 1) {
            throw new AssertionError(
                    "Expected a trident to advance "
                            + VirtualTime.ACCELERATION
                            + " use ticks, then 1 once it has Riptide, it advanced "
                            + accelerated
                            + ", then "
                            + added);
        }
    }

    /// A trident whose enchantment adds one to the spin strength and then removes it with a chance
    /// of a half ({@code AddValue}, {@code RemoveBinomial}) is read with the user's random on every
    /// use tick, as vanilla reads it ({@code EnchantmentHelper.java:428-431}), so across many ticks
    /// of one use of one stack it counts some ticks at the selected timeline's pace and others at
    /// vanilla's. A decision frozen at the first read would give one pace for them all.
    private static void assertRandomSpinStrengthIsDecidedEveryTick(GameTestHelper context) {
        ItemStack trident = new ItemStack(Items.TRIDENT);
        trident.enchant(Holder.direct(randomSpinEnchantment()), 1);
        Zombie user = create(context, EntityTypes.ZOMBIE);
        user.getRandom().setSeed(RANDOM_SPIN_SEED);
        user.setItemInHand(InteractionHand.MAIN_HAND, trident);
        user.startUsingItem(InteractionHand.MAIN_HAND);
        int accelerated = 0;
        int vanilla = 0;
        for (int tick = 0; tick < RANDOM_SPIN_TICKS; tick++) {
            int before = user.getTicksUsingItem();
            user.tick();
            int added = user.getTicksUsingItem() - before;
            if (added == VirtualTime.ACCELERATION) {
                accelerated++;
            } else if (added == 1) {
                vanilla++;
            }
        }
        user.stopUsingItem();
        if (accelerated == 0 || vanilla == 0) {
            throw new AssertionError(
                    "Expected a trident with a random spin strength to count some use ticks at"
                            + " vanilla's pace and some at the selected timeline's over "
                            + RANDOM_SPIN_TICKS
                            + " ticks, "
                            + vanilla
                            + " ticks were vanilla and "
                            + accelerated
                            + " were accelerated");
        }
    }

    private static Enchantment randomSpinEnchantment() {
        return new Enchantment(
                Component.literal("Random spin"),
                Enchantment.definition(
                        HolderSet.empty(),
                        1,
                        1,
                        Enchantment.constantCost(1),
                        Enchantment.constantCost(1),
                        0,
                        EquipmentSlotGroup.MAINHAND),
                HolderSet.empty(),
                DataComponentMap.builder()
                        .set(
                                EnchantmentEffectComponents.TRIDENT_SPIN_ATTACK_STRENGTH,
                                AllOf.valueEffects(
                                        new AddValue(LevelBasedValue.constant(1.0F)),
                                        new RemoveBinomial(LevelBasedValue.constant(0.5F))))
                        .build());
    }

    private static ItemStack loyaltyTrident(ServerLevel level) {
        ItemStack trident = new ItemStack(Items.TRIDENT);
        trident.enchant(
                level.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.LOYALTY),
                1);
        return trident;
    }

    /// A trident's use at ten ticks per server tick allocates no more than a bow's, which takes the
    /// same path without the trident's enchantment lookup. Each is the lowest of {@link
    /// #ALLOCATION_ROUNDS} measurements on the server thread, each over {@link
    /// #ALLOCATION_MEASURED_TICKS} ticks of a mob with no AI.
    private static void assertNoAllocationPerUseTick(GameTestHelper context) {
        com.sun.management.ThreadMXBean threads =
                (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long bow = Long.MAX_VALUE;
        long trident = Long.MAX_VALUE;
        for (int round = 0; round < ALLOCATION_ROUNDS; round++) {
            long bowRound = allocatedPerUseTick(context, threads, new ItemStack(Items.BOW));
            long tridentRound = allocatedPerUseTick(context, threads, new ItemStack(Items.TRIDENT));
            bow = Math.min(bow, bowRound);
            trident = Math.min(trident, tridentRound);
        }
        if (trident - bow > ALLOCATION_SLACK_BYTES_PER_TICK) {
            throw new AssertionError(
                    "Expected an accelerated trident use to allocate no more per tick than a"
                            + " bow's, a bow "
                            + bow
                            + " bytes, a trident "
                            + trident
                            + " bytes");
        }
    }

    private static long allocatedPerUseTick(
            GameTestHelper context, com.sun.management.ThreadMXBean threads, ItemStack weapon) {
        Zombie user = create(context, EntityTypes.ZOMBIE);
        user.setNoAi(true);
        user.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        user.startUsingItem(InteractionHand.MAIN_HAND);
        for (int tick = 0; tick < ALLOCATION_MEASURED_TICKS; tick++) {
            user.tick();
        }
        long before = threads.getCurrentThreadAllocatedBytes();
        for (int tick = 0; tick < ALLOCATION_MEASURED_TICKS; tick++) {
            user.tick();
        }
        long bytes = threads.getCurrentThreadAllocatedBytes() - before;
        user.stopUsingItem();
        return bytes / ALLOCATION_MEASURED_TICKS;
    }

    /// The item with the kinetic component of an iron spear added, as a data pack could make it.
    private static ItemStack withKineticComponent(ItemStack stack) {
        stack.set(
                DataComponents.KINETIC_WEAPON,
                new ItemStack(Items.IRON_SPEAR).get(DataComponents.KINETIC_WEAPON));
        return stack;
    }

    private static <T extends Mob> T create(GameTestHelper context, EntityType<T> type) {
        T entity = type.create(context.getLevel(), EntitySpawnReason.COMMAND);
        if (entity == null) {
            throw new AssertionError("Could not create " + type);
        }
        entity.setPos(context.absoluteVec(ATTACKER_POSITION));
        entity.setNoAi(true);
        entity.setNoGravity(true);
        return entity;
    }
}

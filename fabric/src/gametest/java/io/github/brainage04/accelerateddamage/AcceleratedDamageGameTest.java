package io.github.brainage04.accelerateddamage;

import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageConfigCommandScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageEffectSyncScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageGameTestScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageKnockbackScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageTimerScenarios;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class AcceleratedDamageGameTest {
    @GameTest(environment = "accelerateddamage:config_commands")
    public void configCommandsChangeSettingsAndReload(final GameTestHelper context) {
        AcceleratedDamageConfigCommandScenarios.configCommandsChangeSettingsAndReload(context);
    }

    @GameTest(environment = "accelerateddamage:effect_sync")
    public void turningAccelerationOffResendsActiveEffects(final GameTestHelper context) {
        AcceleratedDamageEffectSyncScenarios.turningAccelerationOffResendsActiveEffects(context);
    }

    @GameTest(environment = "accelerateddamage:damage_rules")
    public void damageRulesAndSourceBoundaries(final GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.damageRulesAndSourceBoundaries(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void fireAndFreezeUseSingleCompressedTimeline(final GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.fireAndFreezeUseSingleCompressedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:effect_cadence")
    public void effectCadenceDurationAndTransitions(final GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.effectCadenceDurationAndTransitions(context);
    }

    @GameTest(environment = "accelerateddamage:mob_attacks")
    public void mobAttacksUseCompressedTimeline(final GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.mobAttacksUseCompressedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:attack_cooldown")
    public void attackCooldownIsImmediateForExistingAndJoiningPlayers(
            final GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.attackCooldownIsImmediateForExistingAndJoiningPlayers(
                context);
    }

    @GameTest(environment = "accelerateddamage:attack_cooldown")
    public void attackCooldownIsHiddenFromClientsWithoutATrace(final GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.attackCooldownIsHiddenFromClientsWithoutATrace(context);
    }

    @GameTest(environment = "accelerateddamage:instant_shoot", maxTicks = 100)
    public void instantShootFiresBowCrossbowAndTrident(final GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.instantShootFiresBowCrossbowAndTrident(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void airDryingHealingAndMobWeapons(final GameTestHelper context) {
        AcceleratedDamageTimerScenarios.airDryingHealingAndMobWeapons(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void hungerAndStingingAndCreeperFuses(final GameTestHelper context) {
        AcceleratedDamageTimerScenarios.hungerAndStingingAndCreeperFuses(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void lingeringCloudsExpireOnTheSelectedTimeline(final GameTestHelper context) {
        AcceleratedDamageTimerScenarios.lingeringCloudsExpireOnTheSelectedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void healingMeleeAndRamCooldowns(final GameTestHelper context) {
        AcceleratedDamageTimerScenarios.healingMeleeAndRamCooldowns(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze", maxTicks = 100)
    public void beaconAndConduitPulses(final GameTestHelper context) {
        AcceleratedDamageTimerScenarios.beaconAndConduitPulses(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void everyHitKnocksBackWhileIFramesAreDisabled(final GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.everyHitKnocksBackWhileIFramesAreDisabled(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void fullyBlockedHitsNeverKnockBack(final GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.fullyBlockedHitsNeverKnockBack(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void crossbowFireworkRocketsKnockBackOnEveryHit(final GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.crossbowFireworkRocketsKnockBackOnEveryHit(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void multishotCrossbowsKnockBackOncePerProjectile(final GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.multishotCrossbowsKnockBackOncePerProjectile(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void windChargesDamageOnEveryHit(final GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.windChargesDamageOnEveryHit(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void snowballsKnockBackWithoutDamage(final GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.snowballsKnockBackWithoutDamage(context);
    }
}

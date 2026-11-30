package io.github.brainage04.accelerateddamage;

import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageAllEntitiesScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageCooldownBarScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageGameTestScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageKnockbackScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamagePlayerAttackSpeedScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageTimerScenarios;
import io.github.brainage04.accelerateddamage.gametest.AcceleratedDamageUseSpeedScenarios;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class AcceleratedDamageGameTest {
    @GameTest(environment = "accelerateddamage:damage_rules")
    public void damageRulesAndSourceBoundaries(GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.damageRulesAndSourceBoundaries(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void fireAndFreezeUseSingleCompressedTimeline(GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.fireAndFreezeUseSingleCompressedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:daylight", maxTicks = 200)
    public void freezeFixtureIgnoresDaylight(GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.freezeFixtureIgnoresDaylight(context);
    }

    @GameTest(environment = "accelerateddamage:effect_cadence")
    public void effectCadenceDurationAndTransitions(GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.effectCadenceDurationAndTransitions(context);
    }

    @GameTest(environment = "accelerateddamage:mob_attacks")
    public void mobAttacksUseCompressedTimeline(GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.mobAttacksUseCompressedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:attack_cooldown")
    public void attackCooldownIsImmediateForExistingAndJoiningPlayers(GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.attackCooldownIsImmediateForExistingAndJoiningPlayers(
                context);
    }

    @GameTest(environment = "accelerateddamage:instant_shoot", maxTicks = 100)
    public void instantShootFiresBowCrossbowAndTrident(GameTestHelper context) {
        AcceleratedDamageGameTestScenarios.instantShootFiresBowCrossbowAndTrident(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void airDryingHealingAndMobWeapons(GameTestHelper context) {
        AcceleratedDamageTimerScenarios.airDryingHealingAndMobWeapons(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void tridentsAndSpearsCountUseOnTheSelectedTimeline(GameTestHelper context) {
        AcceleratedDamageUseSpeedScenarios.tridentsAndSpearsCountUseOnTheSelectedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void playerThrowsTridentAfterOneTickOnlyWhenAccelerated(GameTestHelper context) {
        AcceleratedDamageUseSpeedScenarios.playerThrowsTridentAfterOneTickOnlyWhenAccelerated(
                context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void mobSpearChargeLandsItsStabOnTheSelectedTimeline(GameTestHelper context) {
        AcceleratedDamageUseSpeedScenarios.mobSpearChargeLandsItsStabOnTheSelectedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void hungerAndStingingAndCreeperFuses(GameTestHelper context) {
        AcceleratedDamageTimerScenarios.hungerAndStingingAndCreeperFuses(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void lingeringCloudsExpireOnTheSelectedTimeline(GameTestHelper context) {
        AcceleratedDamageTimerScenarios.lingeringCloudsExpireOnTheSelectedTimeline(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze")
    public void healingMeleeAndRamCooldowns(GameTestHelper context) {
        AcceleratedDamageTimerScenarios.healingMeleeAndRamCooldowns(context);
    }

    @GameTest(environment = "accelerateddamage:fire_and_freeze", maxTicks = 100)
    public void beaconAndConduitPulses(GameTestHelper context) {
        AcceleratedDamageTimerScenarios.beaconAndConduitPulses(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void everyHitKnocksBackWhileIFramesAreDisabled(GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.everyHitKnocksBackWhileIFramesAreDisabled(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void fullyBlockedHitsNeverKnockBack(GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.fullyBlockedHitsNeverKnockBack(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void crossbowFireworkRocketsKnockBackOnEveryHit(GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.crossbowFireworkRocketsKnockBackOnEveryHit(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void multishotCrossbowsKnockBackOncePerProjectile(GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.multishotCrossbowsKnockBackOncePerProjectile(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void windChargesDamageOnEveryHit(GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.windChargesDamageOnEveryHit(context);
    }

    @GameTest(environment = "accelerateddamage:knockback", maxTicks = 100)
    public void snowballsKnockBackWithoutDamage(GameTestHelper context) {
        AcceleratedDamageKnockbackScenarios.snowballsKnockBackWithoutDamage(context);
    }

    @GameTest(environment = "accelerateddamage:all_entities", maxTicks = 200)
    public void everyEntityAttacksAndTakesDamageTenTimesFaster(GameTestHelper context) {
        AcceleratedDamageAllEntitiesScenarios.everyEntityAttacksAndTakesDamageTenTimesFaster(
                context);
    }

    @GameTest(environment = "accelerateddamage:all_entities", maxTicks = 200)
    public void playerAttackSpeedIsSyncedToTheClient(GameTestHelper context) {
        AcceleratedDamagePlayerAttackSpeedScenarios.playerAttackSpeedIsSyncedToTheClient(context);
    }

    @GameTest(environment = "accelerateddamage:all_entities", maxTicks = 200)
    public void playerAttackSpeedSurvivesJoinRespawnAndDimensionChange(GameTestHelper context) {
        AcceleratedDamagePlayerAttackSpeedScenarios
                .playerAttackSpeedSurvivesJoinRespawnAndDimensionChange(context);
    }

    @GameTest(environment = "accelerateddamage:all_entities", maxTicks = 200)
    public void attackCooldownBarStaysFullOnTheClient(GameTestHelper context) {
        AcceleratedDamageCooldownBarScenarios.attackCooldownBarStaysFullOnTheClient(context);
    }
}

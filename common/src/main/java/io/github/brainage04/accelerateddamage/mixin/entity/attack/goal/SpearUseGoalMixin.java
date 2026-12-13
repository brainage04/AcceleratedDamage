package io.github.brainage04.accelerateddamage.mixin.entity.attack.goal;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.ai.goal.SpearUseGoal;
import net.minecraft.world.entity.monster.Monster;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * How long the goal keeps charging: the spear's damage duration, which {@code
 * getKineticWeaponUseDuration} halves because a goal ticks every other tick ({@code
 * Goal.reducedTickDelay}, {@code Mob.java:717-731}). The damage window of the item use ends a tenth
 * as late under {@code faster_effect_ticking} ({@link LivingEntityItemUseMixin}), and the use
 * itself has no end of its own (72000 ticks), so the goal's engagement count shortens to the ticks
 * the window needs, or the mob would run on with a spent spear.
 */
@Mixin(SpearUseGoal.class)
public abstract class SpearUseGoalMixin {
    /**
     * Server ticks between two ticks of the goal. The goal's own starting tick starts and counts
     * the engagement down in one call, before the weapon's use tick ({@code
     * LivingEntity.java:2749-2751}) has run, so the engagement outlasts the use ticks by one goal
     * tick.
     */
    @Unique private static final int accelerateddamage$GOAL_TICK_INTERVAL = 2;

    @Shadow @Final private Monster mob;

    @ModifyArg(
            method = "getKineticWeaponUseDuration",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/ai/goal/SpearUseGoal;reducedTickDelay(I)I"),
            index = 0)
    private int getKineticWeaponUseDuration$chargeUntilTheDamageWindowIsOver(
            final int vanillaTicks) {
        if (!VirtualTime.isEnabled(this.mob.level()) || vanillaTicks <= 0) {
            return vanillaTicks;
        }
        return VirtualTime.serverTicksToUse(vanillaTicks) + accelerateddamage$GOAL_TICK_INTERVAL;
    }
}

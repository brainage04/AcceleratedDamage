package io.github.brainage04.accelerateddamage.mixin.entity.attack.goal;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.ai.goal.SpearUseGoal;
import net.minecraft.world.entity.monster.Monster;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * How long the goal keeps charging: the spear's full use duration in goal ticks ({@code
 * SpearUseGoal.java}, {@code getKineticWeaponUseDuration}). The item use itself ends a tenth as
 * late under {@code faster_effect_ticking} ({@link LivingEntityItemUseMixin}), so the goal's own
 * count shortens with it, or the mob would run on with a spent spear.
 */
@Mixin(SpearUseGoal.class)
public abstract class SpearUseGoalMixin {
    @Shadow @Final private Monster mob;

    @ModifyReturnValue(method = "getKineticWeaponUseDuration", at = @At("RETURN"))
    private int acceleratedDamage$endTheChargeWithTheItemUse(int vanillaTicks) {
        return VirtualTime.isEnabled(this.mob.level())
                ? VirtualTime.compress(vanillaTicks)
                : vanillaTicks;
    }
}

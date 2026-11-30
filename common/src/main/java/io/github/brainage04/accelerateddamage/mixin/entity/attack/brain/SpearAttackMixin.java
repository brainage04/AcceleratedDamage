package io.github.brainage04.accelerateddamage.mixin.entity.attack.brain;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.SpearAttack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * How long the piglin keeps charging: the spear's full use duration in behaviour ticks ({@code
 * SpearAttack.java}, {@code getKineticWeaponUseDuration}). The item use itself ends a tenth as late
 * under {@code faster_effect_ticking} ({@code LivingEntityItemUseMixin}), so the behaviour's own
 * count shortens with it, or the mob would run on with a spent spear.
 */
@Mixin(SpearAttack.class)
public abstract class SpearAttackMixin {
    @ModifyReturnValue(method = "getKineticWeaponUseDuration", at = @At("RETURN"))
    private int acceleratedDamage$endTheChargeWithTheItemUse(int vanillaTicks, PathfinderMob mob) {
        return VirtualTime.isEnabled(mob.level())
                ? VirtualTime.compress(vanillaTicks)
                : vanillaTicks;
    }
}

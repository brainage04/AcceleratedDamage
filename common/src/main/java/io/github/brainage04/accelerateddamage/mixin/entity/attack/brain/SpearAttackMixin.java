package io.github.brainage04.accelerateddamage.mixin.entity.attack.brain;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.SpearAttack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * How long the piglin keeps charging: the spear's damage duration in behaviour ticks ({@code
 * SpearAttack.java}, {@code getKineticWeaponUseDuration}). The damage window of the item use ends a
 * tenth as late under {@code faster_effect_ticking} ({@code LivingEntityItemUseMixin}), and the use
 * itself has no end of its own (72000 ticks), so the behaviour's engagement count shortens to the
 * ticks the window needs, or the mob would run on with a spent spear. The behaviour starts the use
 * and counts down once in its first call, and the weapon's first use tick runs before the second,
 * so a count of {@link VirtualTime#serverTicksToUse} ticks lets every use tick run.
 */
@Mixin(SpearAttack.class)
public abstract class SpearAttackMixin {
    @ModifyReturnValue(method = "getKineticWeaponUseDuration", at = @At("RETURN"))
    private int getKineticWeaponUseDuration$chargeUntilTheDamageWindowIsOver(
            final int vanillaTicks, final PathfinderMob mob) {
        return VirtualTime.isEnabled(mob.level())
                ? VirtualTime.serverTicksToUse(vanillaTicks)
                : vanillaTicks;
    }
}

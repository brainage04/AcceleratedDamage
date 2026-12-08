package io.github.brainage04.accelerateddamage.mixin.entity.attack.mob;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
        targets =
                "net.minecraft.world.entity.monster.illager.SpellcasterIllager$SpellcasterUseSpellGoal")
public abstract class SpellcasterUseSpellGoalMixin {
    @Unique
    private static final String accelerateddamage$EVOKER =
            "net.minecraft.world.entity.monster.illager.Evoker$";

    /** Warm-up before the spell lands (evoker fangs 20, vex summoning 20). */
    @Redirect(
            method = "start",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/monster/illager/SpellcasterIllager$SpellcasterUseSpellGoal;getCastWarmupTime()I"))
    private int acceleratedDamage$warmUpFaster(@Coerce final Object self) {
        return accelerateddamage$scale(
                self,
                ((SpellcasterUseSpellGoalInvokerMixin) self).acceleratedDamage$getCastWarmupTime());
    }

    /** Time the illager stays in its casting pose (fangs 40, vex summoning 100). */
    @Redirect(
            method = "start",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/monster/illager/SpellcasterIllager$SpellcasterUseSpellGoal;getCastingTime()I"))
    private int acceleratedDamage$castFaster(@Coerce final Object self) {
        return accelerateddamage$scale(
                self,
                ((SpellcasterUseSpellGoalInvokerMixin) self).acceleratedDamage$getCastingTime());
    }

    /** Cooldown until the same spell may be cast again (fangs 100, vex summoning 340). */
    @Redirect(
            method = "start",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/monster/illager/SpellcasterIllager$SpellcasterUseSpellGoal;getCastingInterval()I"))
    private int acceleratedDamage$recastSooner(@Coerce final Object self) {
        return accelerateddamage$scale(
                self,
                ((SpellcasterUseSpellGoalInvokerMixin) self)
                        .acceleratedDamage$getCastingInterval());
    }

    /**
     * Only the evoker's attack spells (fangs, vex summoning); wololo and the illusioner's spells
     * deal no damage.
     */
    @Unique
    private static int accelerateddamage$scale(final Object goal, final int ticks) {
        final String name = goal.getClass().getName();
        final boolean attackSpell =
                name.equals(accelerateddamage$EVOKER + "EvokerAttackSpellGoal")
                        || name.equals(accelerateddamage$EVOKER + "EvokerSummonSpellGoal");
        return attackSpell && VirtualTime.isEnabled()
                ? Math.max(1, (ticks + VirtualTime.ACCELERATION / 2) / VirtualTime.ACCELERATION)
                : ticks;
    }
}

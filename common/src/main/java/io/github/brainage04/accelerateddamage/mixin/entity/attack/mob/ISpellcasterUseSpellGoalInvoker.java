package io.github.brainage04.accelerateddamage.mixin.entity.attack.mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(
        targets =
                "net.minecraft.world.entity.monster.illager.SpellcasterIllager$SpellcasterUseSpellGoal")
public interface ISpellcasterUseSpellGoalInvoker {
    @Invoker("getCastWarmupTime")
    int accelerateddamage$getCastWarmupTime();

    @Invoker("getCastingTime")
    int accelerateddamage$getCastingTime();

    @Invoker("getCastingInterval")
    int accelerateddamage$getCastingInterval();
}

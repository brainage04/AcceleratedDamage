package io.github.brainage04.accelerateddamage.mixin.entity.regeneration;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.animal.allay.Allay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(Allay.class)
public abstract class AllayMixin {
    /** Self-healing every 10 ticks ({@code tickCount % 10}). */
    @ModifyConstant(method = "aiStep", constant = @Constant(intValue = 10, ordinal = 0))
    private int acceleratedDamage$healFaster(final int original) {
        return VirtualTime.isEnabled(((Allay) (Object) this).level())
                ? original / VirtualTime.ACCELERATION
                : original;
    }
}

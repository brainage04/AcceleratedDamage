package io.github.brainage04.accelerateddamage.mixin.entity;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(InsideBlockEffectType.class)
public abstract class InsideBlockEffectTypeMixin {
    /** Powder snow build-up: {@code entity.freezeForTicks(1)} inside the FREEZE effect. */
    @Redirect(
            method = "lambda$static$0",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/Entity;freezeForTicks(I)V"))
    private static void staticLambda$freezeFaster(final Entity entity, final int ticks) {
        entity.freezeForTicks(
                VirtualTime.isEnabled(entity.level()) ? ticks + VirtualTime.LAST_OFFSET : ticks);
    }
}

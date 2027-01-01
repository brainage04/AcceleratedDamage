package io.github.brainage04.accelerateddamage.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.util.ServerContext;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.item.component.Consumable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Consumable.class)
public class ConsumableMixin {
    /** Something that takes time to eat still takes a tick, and what is instant stays instant. */
    @ModifyReturnValue(method = "consumeTicks", at = @At("RETURN"))
    private int consumeTicks$consumeFaster(final int original) {
        if (original <= 0
                || ServerContext.get() == null
                || !AcceleratedDamageConfigManager.config().fasterConsuming()) {
            return original;
        }
        return Math.max(1, Math.round((float) original / VirtualTime.ACCELERATION));
    }
}

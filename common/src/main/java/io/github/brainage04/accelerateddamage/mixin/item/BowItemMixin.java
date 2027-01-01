package io.github.brainage04.accelerateddamage.mixin.item;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.util.ServerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.BowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BowItem.class)
public class BowItemMixin {
    @Inject(method = "getPowerForTime(I)F", at = @At("HEAD"), cancellable = true)
    private static void getPowerForTime$chargeImmediately(
            final int useTicks, final CallbackInfoReturnable<Float> cir) {
        final MinecraftServer server = ServerContext.get();
        if (server != null && AcceleratedDamageConfigManager.config().instantShoot()) {
            cir.setReturnValue(1.0F);
        }
    }
}

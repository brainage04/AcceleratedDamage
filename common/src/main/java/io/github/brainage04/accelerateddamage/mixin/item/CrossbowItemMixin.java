package io.github.brainage04.accelerateddamage.mixin.item;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CrossbowItem.class)
public class CrossbowItemMixin {
    @Inject(
            method =
                    "getChargeDuration(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)I",
            at = @At("HEAD"),
            cancellable = true)
    private static void getChargeDuration$chargeImmediately(
            final ItemStack stack,
            final LivingEntity user,
            final CallbackInfoReturnable<Integer> cir) {
        if (user.level() instanceof ServerLevel
                && AcceleratedDamageConfigManager.config().instantShoot()) {
            cir.setReturnValue(0);
        }
    }
}

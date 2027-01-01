package io.github.brainage04.accelerateddamage.mixin.entity;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "getAttackStrengthScale", at = @At("HEAD"), cancellable = true)
    private void getAttackStrengthScale$fullyChargeAttacks(
            final float partialTick, final CallbackInfoReturnable<Float> cir) {
        final Player self = (Player) (Object) this;
        if (self.level() instanceof ServerLevel
                && AcceleratedDamageConfigManager.config().disableAttackCooldown()) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "cannotAttackWithItem", at = @At("HEAD"), cancellable = true)
    private void cannotAttackWithItem$allowImmediateItemAttacks(
            final ItemStack stack,
            final int ticksSinceLastAttack,
            final CallbackInfoReturnable<Boolean> cir) {
        final Player self = (Player) (Object) this;
        if (self.level() instanceof ServerLevel
                && AcceleratedDamageConfigManager.config().disableAttackCooldown()) {
            cir.setReturnValue(false);
        }
    }
}

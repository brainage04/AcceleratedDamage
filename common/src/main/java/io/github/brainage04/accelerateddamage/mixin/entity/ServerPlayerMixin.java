package io.github.brainage04.accelerateddamage.mixin.entity;

import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.food.FoodData;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    /**
     * The attribute's own maximum outweighs every weapon's slowness. One shared instance, since
     * {@code AttributeInstance.java:82} sends an update for any other.
     */
    @Unique
    private static final AttributeModifier accelerateddamage$NO_ATTACK_COOLDOWN =
            new AttributeModifier(
                    Identifier.fromNamespaceAndPath(
                            AcceleratedDamage.MOD_ID, "disable_attack_cooldown"),
                    ((RangedAttribute) Attributes.ATTACK_SPEED.value()).getMaxValue(),
                    AttributeModifier.Operation.ADD_VALUE);

    /**
     * A client works out the cooldown it shows from this attribute ({@code Player.java:1799}), so
     * one without the mod shows none either. The modifier is never saved with the player.
     */
    @Inject(method = "updatePlayerAttributes", at = @At("TAIL"))
    private void updatePlayerAttributes$hideAttackCooldown(final CallbackInfo ci) {
        final AttributeInstance attackSpeed =
                ((ServerPlayer) (Object) this).getAttribute(Attributes.ATTACK_SPEED);
        if (AcceleratedDamageConfigManager.config().disableAttackCooldown()) {
            attackSpeed.addOrUpdateTransientModifier(accelerateddamage$NO_ATTACK_COOLDOWN);
        } else {
            attackSpeed.removeModifier(accelerateddamage$NO_ATTACK_COOLDOWN);
        }
    }

    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;damageCooldownTime:I",
                            opcode = Opcodes.PUTFIELD))
    private void tick$decayInvulnerabilityFaster(final ServerPlayer self, final int vanillaValue) {
        self.damageCooldownTime =
                VirtualTime.isEnabled(self.level())
                        ? Math.max(0, vanillaValue - VirtualTime.LAST_OFFSET)
                        : vanillaValue;
    }

    /**
     * Natural regeneration, starvation and exhaustion all advance through one virtual tick per
     * call.
     */
    @Redirect(
            method = "doTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/food/FoodData;tick(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private void doTick$tickFoodFaster(final FoodData foodData, final ServerPlayer player) {
        if (!VirtualTime.isEnabled(player.level())) {
            foodData.tick(player);
            return;
        }
        for (int offset = 0; offset < VirtualTime.ACCELERATION; offset++) {
            final int previousOffset = VirtualTime.enter(offset);
            try {
                foodData.tick(player);
            } finally {
                VirtualTime.exit(previousOffset);
            }
        }
    }

    /**
     * Peaceful regeneration: health every 20 ticks and food every 10 ticks, on the compressed
     * timeline.
     */
    @ModifyConstant(
            method = "tickRegeneration",
            constant = {@Constant(intValue = 20), @Constant(intValue = 10)})
    private int tickRegeneration$shortenPeacefulRegeneration(final int original) {
        return VirtualTime.isEnabled(((ServerPlayer) (Object) this).level())
                ? original / VirtualTime.ACCELERATION
                : original;
    }
}

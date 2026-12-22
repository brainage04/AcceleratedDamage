package io.github.brainage04.accelerateddamage.mixin.effect;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectInstance.class)
public abstract class MobEffectInstanceMixin {
    @Shadow private int duration;

    @Unique private boolean accelerateddamage$replaying;

    @Unique private int accelerateddamage$infiniteTick;

    @Unique private boolean accelerateddamage$wasAcceleratingInfinite;

    @Shadow
    public abstract boolean tickServer(
            ServerLevel serverLevel, LivingEntity target, Runnable onEffectUpdate);

    @Shadow
    private void tickDownDuration() {
        throw new AssertionError();
    }

    @Shadow
    private boolean downgradeToHiddenEffect() {
        throw new AssertionError();
    }

    /** Runs the whole vanilla tick once per virtual tick, hidden effects and expiry included. */
    @Inject(method = "tickServer", at = @At("HEAD"), cancellable = true)
    private void tickServer$replayVirtualTicks(
            final ServerLevel level,
            final LivingEntity target,
            final Runnable onEffectUpdate,
            final CallbackInfoReturnable<Boolean> cir) {
        if (this.accelerateddamage$replaying || !VirtualTime.isEnabled()) {
            return;
        }
        boolean remains = true;
        this.accelerateddamage$replaying = true;
        try {
            for (int offset = 0; remains && offset < VirtualTime.ACCELERATION; offset++) {
                final int previousOffset = VirtualTime.enter(offset);
                try {
                    remains = this.tickServer(level, target, onEffectUpdate);
                } finally {
                    VirtualTime.exit(previousOffset);
                }
            }
        } finally {
            this.accelerateddamage$replaying = false;
        }
        cir.setReturnValue(remains);
    }

    /**
     * Vanilla times infinite effects by the entity's age, which only grows once per server tick, so
     * a replay counts its own ticks from the age at which it started.
     */
    @Redirect(
            method = "tickServer",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/effect/MobEffect;shouldApplyEffectTickThisTick(II)Z"))
    private boolean tickServer$timeInfiniteEffects(
            final MobEffect effect, final int tick, final int amplifier) {
        if (!this.accelerateddamage$replaying
                || this.duration != MobEffectInstance.INFINITE_DURATION) {
            this.accelerateddamage$wasAcceleratingInfinite = false;
            return effect.shouldApplyEffectTickThisTick(tick, amplifier);
        }
        if (!this.accelerateddamage$wasAcceleratingInfinite) {
            this.accelerateddamage$infiniteTick = tick + VirtualTime.offset();
            this.accelerateddamage$wasAcceleratingInfinite = true;
        }
        return effect.shouldApplyEffectTickThisTick(
                this.accelerateddamage$infiniteTick++, amplifier);
    }

    /** In singleplayer the client counts down on the accelerated timeline too. */
    @Inject(method = "tickClient", at = @At("HEAD"))
    private void tickClient$countDownFaster(final CallbackInfo ci) {
        if (!VirtualTime.isEnabled()) {
            return;
        }
        for (int extra = 0; extra < VirtualTime.LAST_OFFSET && this.duration > 1; extra++) {
            this.tickDownDuration();
            this.downgradeToHiddenEffect();
        }
    }
}

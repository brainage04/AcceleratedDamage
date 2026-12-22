package io.github.brainage04.accelerateddamage.mixin.effect;

import io.github.brainage04.accelerateddamage.util.EffectTickCadence;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MobEffectInstance.class)
public abstract class MobEffectInstanceMixin {
    @Shadow @Final private Holder<MobEffect> effect;

    @Shadow private int duration;

    @Shadow private int amplifier;

    @Unique private int accelerateddamage$pendingOffsets;

    @Unique private int accelerateddamage$ticksAdvanced;

    @Unique private int accelerateddamage$infiniteTick;

    @Unique private boolean accelerateddamage$wasAcceleratingInfinite;

    @Redirect(
            method = "tickServer",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/effect/MobEffect;shouldApplyEffectTickThisTick(II)Z"))
    private boolean tickServer$collectApplicationOffsets(
            final MobEffect effect, final int tick, final int amplifier) {
        this.accelerateddamage$pendingOffsets = 0;
        if (!VirtualTime.isEnabled()) {
            this.accelerateddamage$wasAcceleratingInfinite = false;
            return effect.shouldApplyEffectTickThisTick(tick, amplifier);
        }

        int currentTick = tick;
        int ticksAdvanced = Math.min(VirtualTime.ACCELERATION, Math.max(this.duration, 0));
        boolean ascending = false;
        if (this.duration == MobEffectInstance.INFINITE_DURATION) {
            if (!this.accelerateddamage$wasAcceleratingInfinite) {
                this.accelerateddamage$infiniteTick = tick;
                this.accelerateddamage$wasAcceleratingInfinite = true;
            }
            currentTick = this.accelerateddamage$infiniteTick;
            this.accelerateddamage$infiniteTick += VirtualTime.ACCELERATION;
            ticksAdvanced = VirtualTime.ACCELERATION;
            ascending = true;
        } else {
            this.accelerateddamage$wasAcceleratingInfinite = false;
        }

        this.accelerateddamage$ticksAdvanced = ticksAdvanced;
        for (int offset = 0; offset < ticksAdvanced; offset++) {
            final int scheduledTick =
                    EffectTickCadence.scheduledTick(currentTick, offset, ascending);
            if (effect.shouldApplyEffectTickThisTick(scheduledTick, amplifier)) {
                this.accelerateddamage$pendingOffsets |= 1 << offset;
            }
        }
        return this.accelerateddamage$pendingOffsets != 0;
    }

    @Shadow
    protected abstract boolean downgradeToHiddenEffect();

    /**
     * The weaker effect takes over partway through the server tick, so it applies on the virtual
     * ticks the expired effect left.
     */
    @Redirect(
            method = "tickServer",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/effect/MobEffectInstance;downgradeToHiddenEffect()Z"))
    private boolean tickServer$finishWithHiddenEffect(
            final MobEffectInstance self,
            final ServerLevel level,
            final LivingEntity entity,
            final Runnable onEffectUpdate) {
        if (!this.downgradeToHiddenEffect()) {
            return false;
        }
        if (VirtualTime.isEnabled() && this.duration > 0) {
            final MobEffect promoted = this.effect.value();
            final int durationAtTickStart = this.duration + VirtualTime.ACCELERATION;
            for (int offset = this.accelerateddamage$ticksAdvanced;
                    offset < VirtualTime.ACCELERATION;
                    offset++) {
                if (promoted.shouldApplyEffectTickThisTick(
                        durationAtTickStart - offset, this.amplifier)) {
                    final int previousOffset = VirtualTime.enter(offset);
                    try {
                        promoted.applyEffectTick(level, entity, this.amplifier);
                    } finally {
                        VirtualTime.exit(previousOffset);
                    }
                }
            }
        }
        return true;
    }

    @Redirect(
            method = "tickServer",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/effect/MobEffect;applyEffectTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;I)Z"))
    private boolean tickServer$applyAtEachOffset(
            final MobEffect effect,
            final ServerLevel level,
            final LivingEntity entity,
            final int amplifier) {
        int offsets = this.accelerateddamage$pendingOffsets;
        this.accelerateddamage$pendingOffsets = 0;
        if (offsets == 0) {
            return effect.applyEffectTick(level, entity, amplifier);
        }
        while (offsets != 0) {
            final int offset = Integer.numberOfTrailingZeros(offsets);
            offsets &= offsets - 1;
            final int previousOffset = VirtualTime.enter(offset);
            try {
                if (!effect.applyEffectTick(level, entity, amplifier)) {
                    return false;
                }
            } finally {
                VirtualTime.exit(previousOffset);
            }
        }
        return true;
    }

    @Redirect(
            method = "tickDownDuration",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/effect/MobEffectInstance;mapDuration(Lit/unimi/dsi/fastutil/ints/Int2IntFunction;)I"))
    private int tickDownDuration$decrementDurationFaster(
            final MobEffectInstance instance, final Int2IntFunction vanillaMapper) {
        if (VirtualTime.isEnabled()) {
            return instance.mapDuration(
                    duration -> Math.max(0, duration - VirtualTime.ACCELERATION));
        }
        return instance.mapDuration(vanillaMapper);
    }
}

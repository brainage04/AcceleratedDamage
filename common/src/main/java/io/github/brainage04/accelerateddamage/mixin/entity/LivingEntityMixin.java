package io.github.brainage04.accelerateddamage.mixin.entity;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.util.VanillaConstants;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    protected abstract int decreaseAirSupply(int currentSupply);

    @Shadow
    protected abstract int increaseAirSupply(int currentSupply);

    @Shadow
    protected abstract boolean shouldTakeDrowningDamage();

    /**
     * {@code damageCooldownTime} is the hurt cooldown (before 26.3 it was {@code
     * Entity.invulnerableTime}, which now only means temporary invulnerability). On the compressed
     * timeline it is measured in virtual ticks as of the end of the current server tick. A hit
     * simulated at an earlier virtual tick sees the extra virtual ticks that have not elapsed yet,
     * and records its fresh window relative to the end of the tick.
     */
    @Redirect(
            method = "hurtServer",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;damageCooldownTime:I",
                            opcode = Opcodes.GETFIELD))
    private int hurtServer$readInvulnerability(final LivingEntity self) {
        if (self.level() instanceof ServerLevel
                && AcceleratedDamageConfigManager.config().disableIFrames()) {
            self.damageCooldownTime =
                    Math.min(self.damageCooldownTime, VanillaConstants.HURT_DURATION_TICKS);
            self.hurtDuration = 0;
            self.hurtTime = 0;
            return self.damageCooldownTime;
        }
        return VirtualTime.isEnabled(self.level())
                ? self.damageCooldownTime + VirtualTime.remainingInTick()
                : self.damageCooldownTime;
    }

    @Redirect(
            method = "hurtServer",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;damageCooldownTime:I",
                            opcode = Opcodes.PUTFIELD))
    private void hurtServer$writeInvulnerability(final LivingEntity self, final int value) {
        self.damageCooldownTime =
                VirtualTime.isEnabled(self.level())
                        ? Math.max(0, value - VirtualTime.remainingInTick())
                        : value;
    }

    @Redirect(
            method = "baseTick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;damageCooldownTime:I",
                            opcode = Opcodes.PUTFIELD))
    private void baseTick$decayInvulnerabilityFaster(
            final LivingEntity self, final int vanillaValue) {
        self.damageCooldownTime =
                VirtualTime.isEnabled(self.level())
                        ? Math.max(0, vanillaValue - VirtualTime.LAST_OFFSET)
                        : vanillaValue;
    }

    @Redirect(
            method = "baseTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;decreaseAirSupply(I)I"))
    private int baseTick$drownFaster(final LivingEntity self, final int vanillaSupply) {
        int supply = vanillaSupply;
        if (!(self.level() instanceof ServerLevel level) || !VirtualTime.isEnabled(level)) {
            return this.decreaseAirSupply(supply);
        }
        // Replays the vanilla drowning step for all but the last virtual tick, which vanilla runs
        // itself.
        for (int offset = 0; offset < VirtualTime.LAST_OFFSET; offset++) {
            supply = this.decreaseAirSupply(supply);
            self.setAirSupply(supply);
            if (this.shouldTakeDrowningDamage()) {
                supply = 0;
                self.setAirSupply(0);
                level.broadcastEntityEvent(self, EntityEvent.DROWN_PARTICLES);
                final int previousOffset = VirtualTime.enter(offset);
                try {
                    self.hurtServer(level, self.damageSources().drown(), 2.0F);
                } finally {
                    VirtualTime.exit(previousOffset);
                }
            }
        }
        return this.decreaseAirSupply(supply);
    }

    @Redirect(
            method = "baseTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;increaseAirSupply(I)I"))
    private int baseTick$refillAirFaster(final LivingEntity self, final int vanillaSupply) {
        int supply = vanillaSupply;
        if (!VirtualTime.isEnabled(self.level())) {
            return this.increaseAirSupply(supply);
        }
        for (int tick = 0; tick < VirtualTime.ACCELERATION; tick++) {
            supply = this.increaseAirSupply(supply);
        }
        return supply;
    }

    @ModifyConstant(method = "aiStep", constant = @Constant(intValue = 40))
    private int aiStep$shortenFreezeInterval(final int original) {
        return VirtualTime.isEnabled(((LivingEntity) (Object) this).level())
                ? original / VirtualTime.ACCELERATION
                : original;
    }

    @Redirect(
            method = "aiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;setTicksFrozen(I)V"))
    private void aiStep$thawFaster(final LivingEntity entity, final int vanillaValue) {
        if (VirtualTime.isEnabled(entity.level())) {
            entity.setTicksFrozen(
                    Math.max(0, entity.getTicksFrozen() - (2 * VirtualTime.ACCELERATION)));
            return;
        }
        entity.setTicksFrozen(vanillaValue);
    }
}

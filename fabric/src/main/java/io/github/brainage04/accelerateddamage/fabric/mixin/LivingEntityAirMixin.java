package io.github.brainage04.accelerateddamage.fabric.mixin;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class LivingEntityAirMixin {
    @Shadow
    protected abstract int decreaseAirSupply(int currentSupply);

    @Shadow
    protected abstract int increaseAirSupply(int currentSupply);

    @Shadow
    protected abstract boolean shouldTakeDrowningDamage();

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
}

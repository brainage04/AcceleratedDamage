package io.github.brainage04.accelerateddamage.neoforge.mixin;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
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

    @Redirect(
            method = "baseTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/neoforged/neoforge/common/CommonHooks;onLivingBreathe(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/server/level/ServerLevel;II)V"))
    private void baseTick$breatheFaster(
            final LivingEntity self, final ServerLevel level, final int consume, final int refill) {
        if (!VirtualTime.isEnabled(level)) {
            CommonHooks.onLivingBreathe(self, level, consume, refill);
            return;
        }
        // NeoForge computes both candidate deltas before deciding whether to breathe. Neither
        // calculation may touch the live air supply, even when the entity is on land.
        final int start = self.getAirSupply();
        if (start >= 0) {
            // Ten steps cannot reach the -20 damage threshold. Keep one event in the common case.
            int depleted = start - consume;
            int replenished = start + refill;
            for (int tick = 1; tick < VirtualTime.ACCELERATION; tick++) {
                depleted = this.decreaseAirSupply(depleted);
                replenished = this.increaseAirSupply(replenished);
            }
            CommonHooks.onLivingBreathe(self, level, start - depleted, replenished - start);
            return;
        }
        // The hook owns drowning damage and the air reset. Continue from its actual result so
        // that crossing the threshold midway through a compressed tick loses no remaining steps.
        for (int tick = 0; tick < VirtualTime.ACCELERATION; tick++) {
            final int air = self.getAirSupply();
            final int previous = VirtualTime.enter(tick);
            try {
                CommonHooks.onLivingBreathe(
                        self,
                        level,
                        tick == 0 ? consume : air - this.decreaseAirSupply(air),
                        tick == 0 ? refill : this.increaseAirSupply(air) - air);
            } finally {
                VirtualTime.exit(previous);
            }
        }
    }
}

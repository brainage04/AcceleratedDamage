package io.github.brainage04.accelerateddamage.mixin.entity.attack.mob;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.projectile.EvokerFangs;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EvokerFangs.class)
public abstract class EvokerFangsMixin {
    @Unique private static final int accelerateddamage$MIN_WARMUP_DELAY_TICKS = -8;

    @Shadow private int warmupDelayTicks;

    @Shadow private int lifeTicks;

    /**
     * Warm-up {@code --warmupDelayTicks}; the fangs bite at exactly -8. Steps by 10 but stops on
     * -8.
     */
    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/EvokerFangs;warmupDelayTicks:I",
                            opcode = Opcodes.PUTFIELD))
    private void acceleratedDamage$warmUpFaster(final EvokerFangs self, final int vanillaValue) {
        if (!VirtualTime.isEnabled(self.level())) {
            this.warmupDelayTicks = vanillaValue;
            return;
        }
        final int accelerated = this.warmupDelayTicks - VirtualTime.ACCELERATION;
        this.warmupDelayTicks =
                this.warmupDelayTicks > accelerateddamage$MIN_WARMUP_DELAY_TICKS
                        ? Math.max(accelerateddamage$MIN_WARMUP_DELAY_TICKS, accelerated)
                        : accelerated;
    }

    /** Server-side lifetime {@code --lifeTicks} (22) after the bite starts. */
    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/EvokerFangs;lifeTicks:I",
                            opcode = Opcodes.PUTFIELD,
                            ordinal = 1))
    private void acceleratedDamage$expireFaster(final EvokerFangs self, final int vanillaValue) {
        this.lifeTicks =
                VirtualTime.isEnabled(self.level())
                        ? vanillaValue - VirtualTime.LAST_OFFSET
                        : vanillaValue;
    }
}

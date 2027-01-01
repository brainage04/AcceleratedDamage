package io.github.brainage04.accelerateddamage.mixin.entity.attack.mob;

import io.github.brainage04.accelerateddamage.util.VanillaConstants;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.projectile.EvokerFangs;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EvokerFangs.class)
public abstract class EvokerFangsMixin {
    @Shadow private int warmupDelayTicks;

    @Shadow private int lifeTicks;

    /**
     * Warm-up {@code --warmupDelayTicks}; the fangs bite at exactly -8. Steps by 10 but stops on
     * -8. Changes the value read, because vanilla branches on the decremented value it stores.
     */
    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/EvokerFangs;warmupDelayTicks:I",
                            opcode = Opcodes.GETFIELD,
                            ordinal = 0))
    private int tick$warmUpFaster(final EvokerFangs self) {
        if (!VirtualTime.isEnabled(self.level())) {
            return this.warmupDelayTicks;
        }
        final int accelerated = this.warmupDelayTicks - VirtualTime.LAST_OFFSET;
        return this.warmupDelayTicks > VanillaConstants.EVOKER_FANGS_BITE_TICK
                ? Math.max(VanillaConstants.EVOKER_FANGS_BITE_TICK + 1, accelerated)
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
    private void tick$expireFaster(final EvokerFangs self, final int vanillaValue) {
        this.lifeTicks =
                VirtualTime.isEnabled(self.level())
                        ? vanillaValue - VirtualTime.LAST_OFFSET
                        : vanillaValue;
    }
}

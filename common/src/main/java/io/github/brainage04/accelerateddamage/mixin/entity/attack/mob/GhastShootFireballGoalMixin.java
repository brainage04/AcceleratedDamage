package io.github.brainage04.accelerateddamage.mixin.entity.attack.mob;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.entity.monster.Ghast$GhastShootFireballGoal")
public abstract class GhastShootFireballGoalMixin {
    @Unique private static final int accelerateddamage$CHARGE_TIME_LIMIT_TICKS = 20;

    @Shadow public int chargeTime;

    /**
     * Fireball charge {@code chargeTime++}, which fires at exactly 20 and then restarts from -40.
     */
    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/monster/Ghast$GhastShootFireballGoal;chargeTime:I",
                            opcode = Opcodes.PUTFIELD,
                            ordinal = 0))
    private void acceleratedDamage$chargeFaster(@Coerce final Object self, final int vanillaValue) {
        this.chargeTime =
                VirtualTime.isEnabled()
                                && this.chargeTime < accelerateddamage$CHARGE_TIME_LIMIT_TICKS
                        ? Math.min(
                                accelerateddamage$CHARGE_TIME_LIMIT_TICKS,
                                this.chargeTime + VirtualTime.ACCELERATION)
                        : vanillaValue;
    }

    /** Charge decay {@code chargeTime--} while the target is out of sight. */
    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/monster/Ghast$GhastShootFireballGoal;chargeTime:I",
                            opcode = Opcodes.PUTFIELD,
                            ordinal = 2))
    private void acceleratedDamage$decayChargeFaster(
            @Coerce final Object self, final int vanillaValue) {
        this.chargeTime =
                VirtualTime.isEnabled()
                        ? Math.max(0, this.chargeTime - VirtualTime.ACCELERATION)
                        : vanillaValue;
    }
}

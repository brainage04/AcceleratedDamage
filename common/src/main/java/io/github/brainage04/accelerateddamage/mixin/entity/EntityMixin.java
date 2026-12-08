package io.github.brainage04.accelerateddamage.mixin.entity;

import io.github.brainage04.accelerateddamage.util.EffectTickCadence;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Unique private static final int accelerateddamage$FIRE_DAMAGE_INTERVAL_TICKS = 20;

    @Shadow private int remainingFireTicks;

    @Shadow
    public abstract void setRemainingFireTicks(int remainingFireTicks);

    @Redirect(
            method = "baseTick",
            at =
                    @At(
                            value = "FIELD",
                            target = "Lnet/minecraft/world/entity/Entity;remainingFireTicks:I",
                            opcode = Opcodes.GETFIELD,
                            ordinal = 1))
    private int acceleratedDamage$includeCrossedFireDamageTick(final Entity entity) {
        if (VirtualTime.isEnabled(entity.level())
                && EffectTickCadence.crossesScheduledTick(
                        this.remainingFireTicks,
                        accelerateddamage$FIRE_DAMAGE_INTERVAL_TICKS,
                        VirtualTime.ACCELERATION)) {
            return this.remainingFireTicks
                    - Math.floorMod(
                            this.remainingFireTicks, accelerateddamage$FIRE_DAMAGE_INTERVAL_TICKS);
        }
        return this.remainingFireTicks;
    }

    @Redirect(
            method = "baseTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"))
    private void acceleratedDamage$decrementFireFaster(
            final Entity entity, final int vanillaValue) {
        if (VirtualTime.isEnabled(entity.level())) {
            this.setRemainingFireTicks(
                    Math.max(0, this.remainingFireTicks - VirtualTime.ACCELERATION));
            return;
        }
        this.setRemainingFireTicks(vanillaValue);
    }
}

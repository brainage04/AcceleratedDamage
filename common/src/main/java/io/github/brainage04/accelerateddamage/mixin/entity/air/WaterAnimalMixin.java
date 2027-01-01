package io.github.brainage04.accelerateddamage.mixin.entity.air;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(WaterAnimal.class)
public abstract class WaterAnimalMixin {
    @Shadow
    protected abstract void handleAirSupply(ServerLevel level, int preTickAirSupply);

    /**
     * Runs the drowning-out-of-water step once per virtual tick; the first step uses the vanilla
     * pre-tick air supply.
     */
    @Redirect(
            method = "baseTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/animal/fish/WaterAnimal;handleAirSupply(Lnet/minecraft/server/level/ServerLevel;I)V"))
    private void baseTick$handleAirSupplyFaster(
            final WaterAnimal self, final ServerLevel level, final int vanillaAirSupply) {
        int preTickAirSupply = vanillaAirSupply;
        if (!VirtualTime.isEnabled(self.level())) {
            this.handleAirSupply(level, preTickAirSupply);
            return;
        }
        for (int offset = 0; offset < VirtualTime.ACCELERATION; offset++) {
            final int previousOffset = VirtualTime.enter(offset);
            try {
                this.handleAirSupply(level, preTickAirSupply);
            } finally {
                VirtualTime.exit(previousOffset);
            }
            preTickAirSupply = self.getAirSupply();
        }
    }
}

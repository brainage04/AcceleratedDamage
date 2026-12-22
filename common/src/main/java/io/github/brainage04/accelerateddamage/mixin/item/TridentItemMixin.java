package io.github.brainage04.accelerateddamage.mixin.item;

import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.util.ServerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.TridentItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(TridentItem.class)
public abstract class TridentItemMixin {
    @ModifyConstant(
            method =
                    "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)Z",
            constant = @Constant(intValue = 10))
    private int releaseUsing$useConfiguredThrowThreshold(final int original) {
        final MinecraftServer server = ServerContext.get();
        return server != null && AcceleratedDamageConfigManager.config().instantShoot()
                ? 0
                : original;
    }
}

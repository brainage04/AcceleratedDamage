package io.github.brainage04.accelerateddamage.mixin.network;

import io.github.brainage04.accelerateddamage.util.AttackSpeedSync;
import java.util.Collection;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientboundUpdateAttributesPacket.class)
public abstract class ClientboundUpdateAttributesPacketMixin {
    @Shadow @Final private List<ClientboundUpdateAttributesPacket.AttributeSnapshot> attributes;

    @Inject(method = "<init>(ILjava/util/Collection;)V", at = @At("TAIL"))
    private void acceleratedDamage$hideAttackCooldown(
            final int entityId, final Collection<AttributeInstance> values, final CallbackInfo ci) {
        this.attributes.replaceAll(AttackSpeedSync::clientSnapshot);
    }
}

package io.github.brainage04.accelerateddamage.util;

import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket.AttributeSnapshot;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Gives a player ten times its vanilla {@code ATTACK_SPEED} while {@code faster_effect_ticking} is
 * on, and tells every client the attribute's maximum while {@code disable_attack_cooldown} is on.
 *
 * <p>The attack cooldown is {@code 20 / ATTACK_SPEED} ticks ({@code Player.java:1816-1818}, 26.2),
 * and {@code ATTACK_SPEED} is client-syncable ({@code Attributes.java:19-21}), so the modifier
 * reaches a vanilla client and both sides compute the same shorter delay: the attack indicator and
 * the hand-swap animation read it, and so does a spear's stab gate ({@code Minecraft.java:1627}).
 * Dividing the delay inside {@code Player#getCurrentItemAttackStrengthDelay} instead would only
 * reach the server, because a client's level is a {@code ClientLevel} and {@link
 * VirtualTime#isEnabled} is false there.
 *
 * <p>The modifier is transient, so no player data holds it and {@code ServerPlayer.restoreFrom}
 * does not copy it onto a respawned player ({@code ServerPlayer.java:1606-1608}); that player's
 * first tick adds it again.
 *
 * <p>With {@code disable_attack_cooldown} on, the server answers {@code getAttackStrengthScale} and
 * {@code cannotAttackWithItem} itself ({@code PlayerMixin}), but a vanilla client computes both
 * from its own copy of the attribute and would show a cooldown the server does not enforce. The
 * snapshot the server sends for the attribute therefore carries the attribute's maximum and no
 * modifiers, so the client's delay is a fraction of a tick whatever the player holds or is affected
 * by, while the server's own attribute stays what it would be without the rule.
 */
public final class AttackSpeedSync {
    private static final Identifier MODIFIER_ID =
            Identifier.fromNamespaceAndPath(
                    AcceleratedDamage.MOD_ID, "faster_effect_ticking_attack_speed");

    // ADD_MULTIPLIED_TOTAL multiplies by 1 + amount (AttributeInstance.java:157-159, 26.2), so
    // ACCELERATION - 1 is exactly a tenfold value. The attribute's 1024 cap (Attributes.java:19-21)
    // is far above the largest result, the empty hand's 40.
    //
    // One shared instance, because addOrUpdateTransientModifier marks the attribute dirty only when
    // the modifier it replaces is a different object (AttributeInstance.java:84-89). A new instance
    // each tick would send one attribute packet per player per tick, forever.
    private static final AttributeModifier MODIFIER =
            new AttributeModifier(
                    MODIFIER_ID,
                    VirtualTime.ACCELERATION - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private AttackSpeedSync() {}

    public static void sync(final ServerPlayer player) {
        final AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);
        final GameRules rules = player.level().getGameRules();
        if (rules.get(ModGameRules.fasterEffectTicking)) {
            attackSpeed.addOrUpdateTransientModifier(MODIFIER);
        } else {
            attackSpeed.removeModifier(MODIFIER_ID);
        }

        // The server sends a snapshot only for a dirty attribute (ServerEntity.java:379-381,
        // 26.3), and nothing about the server's attribute changes when the rule does, so the
        // player's own copy of the rule says when the client's snapshot is out of date.
        final boolean spoofed = rules.get(ModGameRules.disableAttackCooldown);
        final IAttackSpeedSpoofState state = (IAttackSpeedSpoofState) player;
        if (state.isAttackSpeedSpoofed() != spoofed) {
            state.setAttackSpeedSpoofed(spoofed);
            player.getAttributes().getAttributesToSync().add(attackSpeed);
        }
    }

    /**
     * What a client is told about the attack speed: the attribute's maximum with no modifiers while
     * {@code disable_attack_cooldown} is on, and the real snapshot otherwise.
     *
     * <p>The client's charge is (ticks since the swing + partial tick) / delay, clamped to 1
     * ({@code Player.java:1810}, 26.3), and the crosshair and hotbar indicators read it at partial
     * tick 0 ({@code Hud.java:449}, {@code :610}). A swing resets the ticker to 0 in the key
     * handler, which runs before the player's tick adds 1 ({@code Minecraft.java:1789}, {@code
     * :1800}), so a delay of at most one tick draws a full bar on every frame except the one after
     * the held item changes, when {@code Player.tick} resets the ticker after it has advanced it
     * ({@code Player.java:270-275}) and no delay can lift 0 over it. Without modifiers, a weapon's
     * negative one (the mace's -3.4, {@code MaceItem.java:42}) or a multiplier of zero (Mining
     * Fatigue X, {@code MobEffects.java:34-39}) cannot pull the client's value down.
     */
    public static AttributeSnapshot clientSnapshot(final AttributeSnapshot snapshot) {
        if (snapshot.attribute().value() != Attributes.ATTACK_SPEED.value() || !spoofsClients()) {
            return snapshot;
        }
        return new AttributeSnapshot(
                snapshot.attribute(),
                ((RangedAttribute) snapshot.attribute().value()).getMaxValue(),
                List.of());
    }

    private static boolean spoofsClients() {
        final MinecraftServer server = ServerContext.get();
        return server != null && server.getGameRules().get(ModGameRules.disableAttackCooldown);
    }
}

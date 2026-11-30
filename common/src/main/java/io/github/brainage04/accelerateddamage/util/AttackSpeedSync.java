package io.github.brainage04.accelerateddamage.util;

import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Gives a player ten times its vanilla {@code ATTACK_SPEED} while {@code faster_effect_ticking} is
 * on.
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
 * <p>While {@code disable_attack_cooldown} is on, a second modifier raises it to the attribute's
 * maximum. The server never reads the value for a rule-on attack: its only readers are {@code
 * Player#getCurrentItemAttackStrengthDelay} through {@code getAttackStrengthScale} and {@code
 * cannotAttackWithItem} ({@code Player.java:1799-1814}, 26.3), and {@code PlayerMixin} answers both
 * before they read it. A vanilla client has no such override, so it computes a delay of a fraction
 * of a tick and keeps its attack indicator full and its hand raised.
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

    private static final Identifier NO_COOLDOWN_MODIFIER_ID =
            Identifier.fromNamespaceAndPath(
                    AcceleratedDamage.MOD_ID, "disable_attack_cooldown_attack_speed");

    // The client's charge is (ticks since the swing + partial tick) / delay, clamped to 1
    // (Player.java:1810, 26.3), and the crosshair and hotbar indicators read it at partial tick 0
    // (Hud.java:449, :610). A swing resets the ticker to 0 in the key handler, which runs before the
    // player's tick adds 1 (Minecraft.java:1789, :1800), so a delay of at most one tick draws a full
    // bar on every frame. The formula adds every ADD_VALUE modifier first and clamps only the final
    // result (AttributeInstance.java:148-165, 26.3), so the attribute's own maximum outweighs a
    // weapon's negative modifier (the mace's -3.4, MaceItem.java:42) and the result is that
    // maximum, 20 / 1024 ticks of delay.
    // The shared instance keeps the attribute from being marked dirty every tick, as for MODIFIER.
    private static final AttributeModifier NO_COOLDOWN_MODIFIER =
            new AttributeModifier(
                    NO_COOLDOWN_MODIFIER_ID,
                    ((RangedAttribute) Attributes.ATTACK_SPEED.value()).getMaxValue(),
                    AttributeModifier.Operation.ADD_VALUE);

    private AttackSpeedSync() {}

    public static void sync(ServerPlayer player) {
        AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);
        GameRules rules = player.level().getGameRules();
        if (rules.get(ModGameRules.FASTER_EFFECT_TICKING)) {
            attackSpeed.addOrUpdateTransientModifier(MODIFIER);
        } else {
            attackSpeed.removeModifier(MODIFIER_ID);
        }
        if (rules.get(ModGameRules.DISABLE_ATTACK_COOLDOWN)) {
            attackSpeed.addOrUpdateTransientModifier(NO_COOLDOWN_MODIFIER);
        } else {
            attackSpeed.removeModifier(NO_COOLDOWN_MODIFIER_ID);
        }
    }
}

package io.github.brainage04.accelerateddamage.util;

/**
 * Whether a player's client was last queued the spoofed attack speed, so {@link
 * AttackSpeedSync#sync} can queue a new snapshot when {@code disable_attack_cooldown} changes.
 * {@code ServerPlayerMixin} adds it to {@code ServerPlayer}.
 */
public interface IAttackSpeedSpoofState {
    boolean isAttackSpeedSpoofed();

    void setAttackSpeedSpoofed(boolean spoofed);
}

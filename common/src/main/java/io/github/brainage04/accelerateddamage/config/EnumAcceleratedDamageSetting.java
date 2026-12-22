package io.github.brainage04.accelerateddamage.config;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/** One boolean setting: its JSON key, which is also its command literal, and its accessors. */
public enum EnumAcceleratedDamageSetting {
    DISABLE_I_FRAMES(
            AcceleratedDamageConfig.DISABLE_I_FRAMES,
            AcceleratedDamageConfig::disableIFrames,
            AcceleratedDamageConfig::setDisableIFrames),
    FASTER_EFFECT_TICKING(
            AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
            AcceleratedDamageConfig::fasterEffectTicking,
            AcceleratedDamageConfig::setFasterEffectTicking),
    DISABLE_ATTACK_COOLDOWN(
            AcceleratedDamageConfig.DISABLE_ATTACK_COOLDOWN,
            AcceleratedDamageConfig::disableAttackCooldown,
            AcceleratedDamageConfig::setDisableAttackCooldown),
    INSTANT_SHOOT(
            AcceleratedDamageConfig.INSTANT_SHOOT,
            AcceleratedDamageConfig::instantShoot,
            AcceleratedDamageConfig::setInstantShoot);

    public static final List<EnumAcceleratedDamageSetting> ALL = List.of(values());

    private final String key;
    private final Predicate<AcceleratedDamageConfig> getter;
    private final BiConsumer<AcceleratedDamageConfig, Boolean> setter;

    EnumAcceleratedDamageSetting(
            final String key,
            final Predicate<AcceleratedDamageConfig> getter,
            final BiConsumer<AcceleratedDamageConfig, Boolean> setter) {
        this.key = key;
        this.getter = getter;
        this.setter = setter;
    }

    public String key() {
        return this.key;
    }

    public boolean get(final AcceleratedDamageConfig config) {
        return this.getter.test(config);
    }

    public void set(final AcceleratedDamageConfig config, final boolean value) {
        this.setter.accept(config, value);
    }

    public static @Nullable EnumAcceleratedDamageSetting byKey(final String key) {
        for (EnumAcceleratedDamageSetting setting : ALL) {
            if (setting.key.equals(key)) {
                return setting;
            }
        }
        return null;
    }
}

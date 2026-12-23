package io.github.brainage04.accelerateddamage.config;

import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public enum EnumAcceleratedDamageSetting {
    DISABLE_I_FRAMES(
            AcceleratedDamageConfig.DISABLE_I_FRAMES,
            "Disable I-Frames",
            AcceleratedDamageConfig::disableIFrames,
            AcceleratedDamageConfig::setDisableIFrames),
    FASTER_EFFECT_TICKING(
            AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
            "Faster Effect Ticking",
            AcceleratedDamageConfig::fasterEffectTicking,
            AcceleratedDamageConfig::setFasterEffectTicking),
    DISABLE_ATTACK_COOLDOWN(
            AcceleratedDamageConfig.DISABLE_ATTACK_COOLDOWN,
            "Disable Attack Cooldown",
            AcceleratedDamageConfig::disableAttackCooldown,
            AcceleratedDamageConfig::setDisableAttackCooldown),
    INSTANT_SHOOT(
            AcceleratedDamageConfig.INSTANT_SHOOT,
            "Instant Shoot",
            AcceleratedDamageConfig::instantShoot,
            AcceleratedDamageConfig::setInstantShoot),
    FASTER_CONSUMING(
            AcceleratedDamageConfig.FASTER_CONSUMING,
            "Faster Consuming",
            AcceleratedDamageConfig::fasterConsuming,
            AcceleratedDamageConfig::setFasterConsuming);

    public static final List<EnumAcceleratedDamageSetting> ALL = List.of(values());

    private final String key;
    private final String englishName;
    private final Predicate<AcceleratedDamageConfig> getter;
    private final BiConsumer<AcceleratedDamageConfig, Boolean> setter;

    EnumAcceleratedDamageSetting(
            final String key,
            final String englishName,
            final Predicate<AcceleratedDamageConfig> getter,
            final BiConsumer<AcceleratedDamageConfig, Boolean> setter) {
        this.key = key;
        this.englishName = englishName;
        this.getter = getter;
        this.setter = setter;
    }

    public String key() {
        return this.key;
    }

    /** The name players read, in English for a client without the mod. */
    public Component displayName() {
        return Component.translatableWithFallback(
                "config." + AcceleratedDamage.MOD_ID + "." + this.key, this.englishName);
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

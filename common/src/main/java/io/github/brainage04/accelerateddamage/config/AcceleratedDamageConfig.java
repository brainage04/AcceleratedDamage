package io.github.brainage04.accelerateddamage.config;

import com.google.gson.annotations.SerializedName;

/**
 * The settings in {@code accelerateddamage.json}. The fields are volatile so a command or reload
 * applies to mixins running on the server thread and to the command thread at once.
 */
public final class AcceleratedDamageConfig {
    public static final String DISABLE_I_FRAMES = "disable_i_frames";
    public static final String FASTER_EFFECT_TICKING = "faster_effect_ticking";
    public static final String DISABLE_ATTACK_COOLDOWN = "disable_attack_cooldown";
    public static final String INSTANT_SHOOT = "instant_shoot";

    @SerializedName(DISABLE_I_FRAMES)
    private volatile boolean disableIFrames;

    @SerializedName(FASTER_EFFECT_TICKING)
    private volatile boolean fasterEffectTicking;

    @SerializedName(DISABLE_ATTACK_COOLDOWN)
    private volatile boolean disableAttackCooldown;

    @SerializedName(INSTANT_SHOOT)
    private volatile boolean instantShoot;

    public boolean disableIFrames() {
        return this.disableIFrames;
    }

    public void setDisableIFrames(final boolean disableIFrames) {
        this.disableIFrames = disableIFrames;
    }

    public boolean fasterEffectTicking() {
        return this.fasterEffectTicking;
    }

    public void setFasterEffectTicking(final boolean fasterEffectTicking) {
        this.fasterEffectTicking = fasterEffectTicking;
    }

    public boolean disableAttackCooldown() {
        return this.disableAttackCooldown;
    }

    public void setDisableAttackCooldown(final boolean disableAttackCooldown) {
        this.disableAttackCooldown = disableAttackCooldown;
    }

    public boolean instantShoot() {
        return this.instantShoot;
    }

    public void setInstantShoot(final boolean instantShoot) {
        this.instantShoot = instantShoot;
    }
}

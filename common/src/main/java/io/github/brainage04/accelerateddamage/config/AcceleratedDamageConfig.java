package io.github.brainage04.accelerateddamage.config;

import com.google.gson.annotations.SerializedName;

public final class AcceleratedDamageConfig {
    public static final String DISABLE_I_FRAMES = "disable_i_frames";
    public static final String FASTER_EFFECT_TICKING = "faster_effect_ticking";
    public static final String DISABLE_ATTACK_COOLDOWN = "disable_attack_cooldown";
    public static final String INSTANT_SHOOT = "instant_shoot";
    public static final String FASTER_CONSUMING = "faster_consuming";

    @SerializedName(DISABLE_I_FRAMES)
    private volatile boolean disableIFrames = true;

    @SerializedName(FASTER_EFFECT_TICKING)
    private volatile boolean fasterEffectTicking = true;

    @SerializedName(DISABLE_ATTACK_COOLDOWN)
    private volatile boolean disableAttackCooldown = true;

    @SerializedName(INSTANT_SHOOT)
    private volatile boolean instantShoot = true;

    @SerializedName(FASTER_CONSUMING)
    private volatile boolean fasterConsuming = true;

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

    public boolean fasterConsuming() {
        return this.fasterConsuming;
    }

    public void setFasterConsuming(final boolean fasterConsuming) {
        this.fasterConsuming = fasterConsuming;
    }
}

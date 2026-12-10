package io.github.brainage04.accelerateddamage.util;

/// Values the accelerated replays must match, copied from vanilla because the originals are inlined
/// literals or not accessible from a mixin. Paths are under
/// `~/agent-work/mc-src/26.3/server/net/minecraft/world/entity/`.
public final class VanillaConstants {
    /// `animal/bee/Bee.java:377`
    public static final int BEE_STING_CHECK_INTERVAL = 5;

    /// `animal/bee/Bee.java:377`
    public static final int BEE_STING_ODDS_CEILING = 1200;

    /// `Entity.java:558`
    public static final int FIRE_DAMAGE_INTERVAL_TICKS = 20;

    /// `LivingEntity.java:451`
    public static final byte DROWN_PARTICLES_EVENT = 67;

    /// `LivingEntity.java:177`
    public static final int HURT_DURATION_TICKS = 10;

    /// `projectile/EvokerFangs.java:89`
    public static final int EVOKER_FANGS_BITE_TICK = -8;

    /// `monster/Ghast.java:365`
    public static final int GHAST_FULL_CHARGE_TICKS = 20;

    /// `boss/wither/WitherBoss.java:281`
    public static final int WITHER_IDLE_HEAD_DELAY_BASE_TICKS = 10;

    /// `boss/wither/WitherBoss.java:297`
    public static final int WITHER_SHOT_HEAD_DELAY_BASE_TICKS = 40;

    private VanillaConstants() {}
}

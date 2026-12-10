package io.github.brainage04.accelerateddamage.gamerule;

import io.github.brainage04.accelerateddamage.platform.IAcceleratedDamagePlatform;
import io.github.brainage04.accelerateddamage.util.ServerContext;
import java.util.List;
import net.minecraft.world.level.gamerules.GameRule;

public final class ModGameRules {

    public static GameRule<Boolean> disableIframes;
    public static GameRule<Boolean> fasterEffectTicking;
    public static GameRule<Boolean> disableAttackCooldown;
    public static GameRule<Boolean> instantShoot;

    public static List<GameRule<Boolean>> registered;

    private ModGameRules() {}

    public static void initialize(final IAcceleratedDamagePlatform platform) {
        disableIframes = platform.registerBooleanGameRule("disable_i_frames");
        fasterEffectTicking = platform.registerBooleanGameRule("faster_effect_ticking");
        disableAttackCooldown = platform.registerBooleanGameRule("disable_attack_cooldown");
        instantShoot = platform.registerBooleanGameRule("instant_shoot");
        registered =
                List.of(disableIframes, fasterEffectTicking, disableAttackCooldown, instantShoot);

        platform.registerServerStarted(ServerContext::set);
        platform.registerServerStopped(ServerContext::clear);
    }
}

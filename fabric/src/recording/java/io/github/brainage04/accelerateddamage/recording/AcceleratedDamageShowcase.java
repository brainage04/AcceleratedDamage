package io.github.brainage04.accelerateddamage.recording;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.accelerateddamage.AcceleratedDamage;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfig;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.accelerateddamage.config.EnumAcceleratedDamageSetting;
import io.github.brainage04.minecraftmodconventions.BlastStand;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.FilmMeasurements;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import io.github.brainage04.minecraftmodconventions.StageOptions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.SharedConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The film of Accelerated Damage's showcase. Every scene is filmed twice from the same spot with
 * the same inputs where vanilla allows them: first with every setting off, as in vanilla, and then
 * with the setting it is about. Every setting is on by default, so its first scene turns it off and
 * on with the command, on screen. A counter over the hotbar shows what each scene measures, and
 * each pair fails unless the two numbers differ as the setting promises.
 *
 * <p>Everything stands on strips of one platform, built before the client joins. Server-side calls
 * only build it, prepare a scene before its caption, wake its mob, and read what it did.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class AcceleratedDamageShowcase {
    private static final int FLOOR_Y = 100;

    /** How far the server sends chunks. */
    private static final int LOADED_DISTANCE = 32;

    /**
     * How far the client draws them. The next scene's view is then already loaded when the player
     * gets there: its strips are up to seven chunks apart.
     */
    private static final int RENDER_DISTANCE = 22;

    private static final int STAND_Y = FLOOR_Y + 1;
    private static final float NORTH = 180.0F;

    private static final int STRIP_NEAR_Z = 12;
    private static final int STRIP_FAR_Z = -60;
    private static final int STRIP_HALF_WIDTH = 8;
    private static final int STRIPE_LENGTH = 4;

    private static final int LEDGE_X = -40;
    private static final int POOL_X = -20;
    private static final int MAIN_X = 0;
    private static final int TANK_X = 20;
    private static final int CONDUIT_X = 40;
    private static final int SNOW_X = 60;

    private static final double STAND_Z = 0.5D;
    private static final int LEDGE_HEIGHT = 8;
    private static final int LEDGE_FAR_Z = 2;
    private static final int LEDGE_NEAR_Z = 5;
    private static final int TANK_RADIUS = 3;
    private static final int TANK_HEIGHT = 6;
    private static final int TANK_Z = -8;
    private static final int CONDUIT_Y = STAND_Y + 3;
    private static final int CONDUIT_FRAME_RADIUS = 2;
    private static final double CONDUIT_STAND_Z = 4.5D;

    /** Room for the camera behind the player, and for the whole walk in front of it. */
    private static final double TANK_STAND_Z = TANK_Z + TANK_RADIUS - 3.5D;

    private static final int LONG_TANK_NORTH = 9;
    private static final int SNOW_FAR_Z = -9;
    private static final float CONDUIT_PITCH = -6.0F;

    private static final double MELEE_DISTANCE = 2.4D;
    private static final double RAVAGER_DISTANCE = 3.7D;
    private static final double CROSSBOW_DISTANCE = 4.5D;
    private static final double RANGED_DISTANCE = 8.0D;
    private static final double SKELETON_DISTANCE = 5.0D;
    private static final double BLAZE_DISTANCE = 6.0D;

    /** Far enough for a block between the two, and still in reach. */
    private static final double CREEPER_DISTANCE = 3.1D;

    private static final float CREEPER_PITCH = 5.0F;
    private static final BlockPos CREEPER_GROUND = new BlockPos(MAIN_X, FLOOR_Y, 0);
    private static final BlockPos CREEPER_SHIELD = new BlockPos(MAIN_X, STAND_Y, -2);
    private static final float MELEE_PITCH = 12.0F;
    private static final float DROP_PITCH = 26.0F;
    private static final float OVER_HEAD_PITCH = 22.0F;

    private static final float BLAZE_PITCH = 10.0F;

    /** From behind, neither the player's head nor the stopwatch hides the blaze. */
    private static final int BLAZE_ASIDE = 2;

    private static final float LEAP_PITCH = -15.0F;

    /** One below the 18 from which a player heals by itself, which would hide lost health. */
    private static final int FOOD_WITHOUT_HEALING = 17;

    private static final String AXE = "axe";
    private static final String MULTISHOT = "multishot";
    private static final String BOW = "bow";
    private static final String CROSSBOW = "crossbow";
    private static final String DROWNING = "drowning";
    private static final String CREEPER = "creeper";
    private static final String CONDUIT = "conduit";
    private static final String SHIELD = "shield";
    private static final String BLAZE = "blaze";
    private static final String THORNS = "thorns";
    private static final String MACE = "mace";
    private static final String POISON = "poison";
    private static final String HEALING = "healing";
    private static final String FREEZING = "freezing";

    /** They would be over before their action, so each types its setting during the scene. */
    private static final Set<String> ACCELERATED_LATE = Set.of(DROWNING, CONDUIT);

    /** The scenes about the player itself, which the film shows from behind. */
    private static final Set<String> FROM_BEHIND =
            Set.of("riptide", POISON, DROWNING, FREEZING, SHIELD, BLAZE);

    /** A fully charged arrow leaves its critical particles right in front of the camera. */
    private static final Set<String> WITHOUT_PARTICLES = Set.of(MULTISHOT, BOW, CROSSBOW);

    /**
     * In every scene that clicks repeatedly. The client ignores faster clicks while it thinks the
     * player still draws a bow or loads a crossbow.
     */
    private static final int CLICKS_PER_SECOND = 5;

    private static final String WALKS_ON = "The player goes on walking while it happens";

    /** Why the player walks in a scene. */
    private static final Map<String, String> WALKS =
            Map.of(
                    MACE, "The player steps off the ledge",
                    FREEZING, "The player steps into the powder snow",
                    THORNS, "The ledge behind the player keeps the two together",
                    POISON, WALKS_ON,
                    HEALING, WALKS_ON,
                    DROWNING, WALKS_ON,
                    SHIELD, WALKS_ON,
                    BLAZE, WALKS_ON,
                    CONDUIT, WALKS_ON);

    private static final int AXE_CLICKS = 10;
    private static final int SMASH_CLICKS = 10;
    private static final int TRIDENT_CLICKS = 15;
    private static final int RIPTIDE_CLICKS = 5;
    private static final int BOW_TAPS = 10;
    private static final int CROSSBOW_CLICKS = 16;
    private static final int CROSSBOW_SHOTS = 3;
    private static final int SWORD_CLICKS = 15;
    private static final float TOUGH_TARGET_HEALTH = 200.0F;

    private static final int BETWEEN_SHOTS_TICKS = 4;
    private static final int BLAZE_BURNING_TICKS = 30;
    private static final int BLAZE_TICKS = 60;
    private static final int HEALING_TICKS = 20;
    private static final int DROWNING_TICKS = 33;
    private static final int FREEZING_TICKS = 35;
    private static final double BESIDE_SNOW_Z = 2.9D;
    private static final double CROSSBOW_ARROW_MOST_DAMAGE = 11.0D;
    private static final int HUNGRY_FOOD_LEVEL = 8;
    private static final float THORNS_HEALTH = 200.0F;
    private static final float DROWNED_HEALTH = 40.0F;

    private static final int SHOOTING_TICKS = 85;
    private static final int EFFECT_LIMIT_TICKS = 120;

    /** The fast fuse lasts three ticks, too short to see the creeper swell. */
    private static final int SLOWED_TICK_RATE = SharedConstants.TICKS_PER_SECOND / 10;

    private static final String SLOWED = "10 times slower";
    private static final String SLOWED_CAPTION = "Faster Effect Ticking, " + SLOWED;

    private static final int COMMAND_VISIBLE_TICKS = 4;
    private static final int AFTER_COMMAND_TICKS = 10;
    private static final int SETTLE_TICKS = 40;
    private static final int RESULT_TICKS = 4;
    private static final int HOLD_AFTER_END_TICKS = 6;
    private static final int LOADED_IDLE_TICKS = 15;
    private static final float LOOK_AROUND_PITCH = 10.0F;
    private static final int SPAWN_AREA_RADIUS = 128;
    private static final int MOVED_IDLE_TICKS = 2;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int ACTION_TIMEOUT_TICKS = 100;

    private static final int PROTECTION_LEVEL = 4;
    private static final List<Item> NETHERITE =
            List.of(
                    Items.NETHERITE_HELMET,
                    Items.NETHERITE_CHESTPLATE,
                    Items.NETHERITE_LEGGINGS,
                    Items.NETHERITE_BOOTS);
    private static final List<Item> LEATHER =
            List.of(
                    Items.LEATHER_HELMET,
                    Items.LEATHER_CHESTPLATE,
                    Items.LEATHER_LEGGINGS,
                    Items.LEATHER_BOOTS);

    private static final AABB PLATFORM =
            new AABB(
                    LEDGE_X - STRIP_HALF_WIDTH,
                    FLOOR_Y - 40,
                    STRIP_FAR_Z - 30,
                    SNOW_X + STRIP_HALF_WIDTH,
                    FLOOR_Y + 40,
                    STRIP_NEAR_Z + 10);

    /** Puts the player and its target in place, and returns the target's id. */
    @FunctionalInterface
    private interface ISetup {
        int prepare(ServerPlayer player);
    }

    /** What the player does while the camera runs. */
    @FunctionalInterface
    private interface IAct {
        void play(Take take);
    }

    /** Whether the numbers of the two takes differ as the setting promises. */
    @FunctionalInterface
    private interface IDifference {
        boolean shows(double off, double on);
    }

    /**
     * One pair of takes.
     *
     * @param setting the setting the scene is about, typed on camera the first time
     * @param with a second setting that is on in the take with the setting on, and for the axe in
     *     both, or an empty string
     * @param counter the text over the hotbar, which proves what the caption claims
     */
    private record Scene(
            String id,
            String title,
            String vanilla,
            String accelerated,
            String setting,
            String with,
            Function<Take, String> counter,
            ISetup setup,
            IAct act,
            ToDoubleFunction<Take> result,
            IDifference difference) {}

    /** The take whose numbers the server counts now. Only the server thread uses it. */
    private static Take running;

    /** Where the player stands through a blast. Only the server thread uses it. */
    private static @Nullable BlastStand blastStand;

    private AcceleratedDamageShowcase() {}

    public static Properties serverProperties() {
        final Properties properties = ClientGameTestServers.flatServerProperties();
        properties.setProperty("view-distance", Integer.toString(LOADED_DISTANCE));
        return properties;
    }

    /** Builds everything the film shows, before the client joins. */
    public static void buildStage(final MinecraftServer server) {
        // Every five minutes it would stall the server for a third of a second.
        server.setAutoSave(false);
        final ServerLevel level = server.overworld();
        removeGround(level);
        for (final int x : new int[] {LEDGE_X, POOL_X, MAIN_X, TANK_X, CONDUIT_X, SNOW_X}) {
            for (int z = STRIP_NEAR_Z; z >= STRIP_FAR_Z; z--) {
                fill(
                        level,
                        new BlockPos(x - STRIP_HALF_WIDTH, FLOOR_Y, z),
                        new BlockPos(x + STRIP_HALF_WIDTH, FLOOR_Y, z),
                        Math.floorDiv(z, STRIPE_LENGTH) % 2 == 0
                                ? Blocks.SMOOTH_QUARTZ
                                : Blocks.CONCRETE.black());
            }
        }
        fill(
                level,
                new BlockPos(LEDGE_X - 1, STAND_Y, LEDGE_FAR_Z),
                new BlockPos(LEDGE_X + 1, STAND_Y + LEDGE_HEIGHT - 1, LEDGE_NEAR_Z),
                Blocks.SMOOTH_QUARTZ);
        fill(
                level,
                new BlockPos(POOL_X - 1, FLOOR_Y - 1, -1),
                new BlockPos(POOL_X + 1, FLOOR_Y - 1, 1),
                Blocks.SMOOTH_QUARTZ);
        fill(
                level,
                new BlockPos(POOL_X - 1, FLOOR_Y, -1),
                new BlockPos(POOL_X + 1, FLOOR_Y, 1),
                Blocks.WATER);
        tank(level, TANK_X, LONG_TANK_NORTH);
        tank(level, CONDUIT_X, TANK_RADIUS);
        conduitFrame(level);
        fill(
                level,
                new BlockPos(SNOW_X - 1, STAND_Y, SNOW_FAR_Z),
                new BlockPos(SNOW_X + 1, STAND_Y, 1),
                Blocks.POWDER_SNOW);

        // film-setting: the whole film is at one time of day
        command(server, "gamerule advance_time false");
        // film-setting: the whole film has one weather
        command(server, "gamerule advance_weather false");
        command(server, "gamerule spawn_mobs false");
        command(server, "gamerule mob_griefing false");
        // Peaceful would take the hostile mobs away.
        command(server, "difficulty easy");
        // film-setting: the whole film has one weather
        command(server, "weather clear");
        // film-setting: the whole film is at one time of day
        command(server, "time set noon");
    }

    /** Films every scene, off and then on, and leaves every setting on, as it is by default. */
    public static void film(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        ClientGameTestStages.allowSettingForTake(
                context,
                "renderDistance",
                "Keep the whole view of every scene loaded from the first one on");
        ClientGameTestStages.allowSettingForTake(
                context, "cameraType", "Show the player when the scene is about the player");
        ClientGameTestStages.allowSettingForTake(
                context, "particles", "Keep the view clear where charged arrows leave the camera");
        context.runOnClient(
                client -> {
                    client.options.renderDistance().set(LOADED_DISTANCE);
                    // The server only sends chunks out to the render distance the client last told
                    // it.
                    client.options.broadcastOptions();
                });
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    command(minecraftServer, "op " + player.getScoreboardName());
                    command(minecraftServer, "advancement grant @a everything");
                    teleport(player, MAIN_X, 0.0F);
                });
        ClientGameTestWaits.waitForRegionLoaded(
                context,
                SectionPos.blockToSectionCoord(LEDGE_X - STRIP_HALF_WIDTH),
                SectionPos.blockToSectionCoord(STRIP_FAR_Z),
                SectionPos.blockToSectionCoord(SNOW_X + STRIP_HALF_WIDTH),
                SectionPos.blockToSectionCoord(STRIP_NEAR_Z),
                LOAD_TIMEOUT_TICKS);
        ClientGameTestWaits.waitForWholeView(context, LOADED_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        // Not broadcast, so the server keeps sending the larger area.
        context.runOnClient(client -> client.options.renderDistance().set(RENDER_DISTANCE));
        buildWholeView(context);

        ServerTickEvents.END_SERVER_TICK.register(
                minecraftServer -> {
                    if (running != null) {
                        running.onServerTick(minecraftServer);
                    }
                });
        try {
            filmScenes(context, server);
        } finally {
            // The typed commands saved their setting.
            server.runOnServer(
                    minecraftServer -> {
                        running = null;
                        EnumAcceleratedDamageSetting.ALL.forEach(
                                setting -> AcceleratedDamageConfigManager.set(setting, true));
                    });
        }
    }

    /** Leaves only air around the platform, so that no part of the view loads during a scene. */
    private static void removeGround(final ServerLevel level) {
        final FlatLevelGeneratorSettings settings =
                ((FlatLevelSource) level.getChunkSource().getGenerator()).settings();
        final int height = settings.getLayers().size();
        settings.getLayers().clear();
        // The chunks around the spawn point exist already.
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        -SPAWN_AREA_RADIUS,
                        level.getMinY(),
                        -SPAWN_AREA_RADIUS,
                        SPAWN_AREA_RADIUS,
                        level.getMinY() + height - 1,
                        SPAWN_AREA_RADIUS)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Only what the camera sees is built, so it looks all around before the first scene. */
    private static void buildWholeView(final ClientGameTestContext context) {
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            context.runOnClient(
                    client -> {
                        client.player.setYRot(side.toYRot());
                        client.player.setXRot(LOOK_AROUND_PITCH);
                    });
            context.waitTick();
            ClientGameTestWaits.waitForRenderSettled(
                    context, LOADED_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        }
    }

    private static void filmScenes(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final Set<String> typed = new HashSet<>();
        final List<String> failures = new ArrayList<>();
        for (final Scene scene : scenes()) {
            final boolean types = typed.add(scene.setting());
            final double off = film(context, server, scene, false, types, false);
            final double on = film(context, server, scene, true, types, false);
            if (scene.id().equals(CREEPER)) {
                film(context, server, scene, true, false, true);
            }
            AcceleratedDamage.LOGGER.info("{}: off {}, on {}", scene.id(), off, on);
            if (!scene.difference().shows(off, on)) {
                failures.add(scene.id() + ": off " + off + ", on " + on);
            }
        }
        check(failures.isEmpty(), "These scenes do not show their setting: " + failures);
    }

    private static List<Scene> scenes() {
        return List.of(
                new Scene(
                        AXE,
                        "Iron Axe",
                        "Vanilla cooldown with Disable I-Frames (a swing before the axe has recharged is weak)",
                        "Disable Attack Cooldown with Disable I-Frames: every swing hits at full strength",
                        AcceleratedDamageConfig.DISABLE_ATTACK_COOLDOWN,
                        AcceleratedDamageConfig.DISABLE_I_FRAMES,
                        take -> "Damage: %d".formatted(Math.round(take.damage())),
                        player -> {
                            hold(player, new ItemStack(Items.IRON_AXE));
                            teleport(player, MAIN_X, MELEE_PITCH);
                            return spawn(player, EntityTypes.RAVAGER, RAVAGER_DISTANCE);
                        },
                        take -> take.click(InputConstants.MOUSE_BUTTON_LEFT, AXE_CLICKS),
                        Take::damage,
                        (off, on) -> on > 1.5D * off && isExact(on, AXE_CLICKS * 9.0D)),
                new Scene(
                        MULTISHOT,
                        "Multishot crossbow",
                        "Vanilla behavior (the arrows together do the damage of a single arrow)",
                        "Disable I-Frames: every arrow hurts",
                        AcceleratedDamageConfig.DISABLE_I_FRAMES,
                        "",
                        take ->
                                "Damage: %d from %d arrows"
                                        .formatted(Math.round(take.damage()), take.seen.size()),
                        player -> {
                            hold(
                                    player,
                                    enchanted(
                                            player,
                                            Items.CROSSBOW,
                                            Enchantments.MULTISHOT,
                                            1,
                                            Enchantments.QUICK_CHARGE,
                                            3));
                            teleport(player, MAIN_X, 0.0F);
                            return spawn(player, EntityTypes.RAVAGER, CROSSBOW_DISTANCE);
                        },
                        Take::chargeAndShoot,
                        take -> {
                            check(
                                    take.seen.size() > 1
                                            && (!take.accelerated
                                                    || take.arrowsThatHurt == take.seen.size()),
                                    "All of several arrows must hurt, got "
                                            + take.arrowsThatHurt
                                            + " of "
                                            + take.seen.size());
                            return take.damage();
                        },
                        (off, on) -> off <= CROSSBOW_ARROW_MOST_DAMAGE && on > 1.5D * off),
                new Scene(
                        "sword",
                        "Diamond Sword",
                        "Vanilla behavior (most hits are weak or do nothing)",
                        "With Disable I-Frames: every click hits at full strength",
                        AcceleratedDamageConfig.DISABLE_ATTACK_COOLDOWN,
                        AcceleratedDamageConfig.DISABLE_I_FRAMES,
                        take -> "Damage: %d".formatted(Math.round(take.damage())),
                        player -> {
                            hold(player, new ItemStack(Items.DIAMOND_SWORD));
                            teleport(player, MAIN_X, MELEE_PITCH);
                            final int ravager =
                                    spawn(player, EntityTypes.RAVAGER, RAVAGER_DISTANCE);
                            // It outlives every hit, so each one counts.
                            giveHealth(player, ravager, TOUGH_TARGET_HEALTH);
                            return ravager;
                        },
                        take -> take.click(InputConstants.MOUSE_BUTTON_LEFT, SWORD_CLICKS),
                        take ->
                                take.damage()
                                        / take.player().getAttributeValue(Attributes.ATTACK_DAMAGE),
                        (off, on) -> isExact(on, SWORD_CLICKS) && off < on),
                new Scene(
                        MACE,
                        "Mace with Density, from a ledge",
                        "Vanilla behavior (a smash, then weak hits)",
                        "With Disable I-Frames: a smash, and full hits right after it",
                        AcceleratedDamageConfig.DISABLE_ATTACK_COOLDOWN,
                        AcceleratedDamageConfig.DISABLE_I_FRAMES,
                        take -> "Damage: %d".formatted(Math.round(take.damage())),
                        player -> {
                            hold(player, enchanted(player, Items.MACE, Enchantments.DENSITY, 5));
                            teleport(
                                    player,
                                    new Vec3(
                                            LEDGE_X + 0.5D,
                                            STAND_Y + LEDGE_HEIGHT,
                                            LEDGE_FAR_Z + 0.4D),
                                    DROP_PITCH);
                            return spawn(player, EntityTypes.RAVAGER, LEDGE_X, 3.2D);
                        },
                        Take::dropAndSmash,
                        Take::damage,
                        (off, on) -> on > 1.3D * off),
                new Scene(
                        BOW,
                        "Bow, tapped",
                        "Vanilla behavior (a tap does not shoot)",
                        "Instant Shoot with Disable I-Frames: every tap shoots at full power",
                        AcceleratedDamageConfig.INSTANT_SHOOT,
                        AcceleratedDamageConfig.DISABLE_I_FRAMES,
                        take ->
                                "Arrows shot: %d, damage: %d"
                                        .formatted(take.seen.size(), Math.round(take.damage())),
                        player -> {
                            hold(player, new ItemStack(Items.BOW));
                            teleport(player, MAIN_X, 0.0F);
                            final int ravager = spawn(player, EntityTypes.RAVAGER, RANGED_DISTANCE);
                            giveHealth(player, ravager, TOUGH_TARGET_HEALTH);
                            return ravager;
                        },
                        take -> take.click(InputConstants.MOUSE_BUTTON_RIGHT, BOW_TAPS),
                        take -> {
                            check(
                                    (take.accelerated
                                                    ? isExact(take.seen.size(), BOW_TAPS)
                                                    : take.seen.isEmpty())
                                            && take.seen.size() == take.fullyDrawn
                                            && take.seen.size() == take.arrowsThatHurt,
                                    "Every tap must shoot at full power and hit, or none may");
                            return take.arrowsThatHurt;
                        },
                        (off, on) -> off == 0.0D && on > 1.0D),
                new Scene(
                        CROSSBOW,
                        "Crossbow with Quick Charge",
                        "Vanilla behavior (every arrow has to be loaded first)",
                        "Instant Shoot with Disable I-Frames: a click loads, and the next shoots",
                        AcceleratedDamageConfig.INSTANT_SHOOT,
                        AcceleratedDamageConfig.DISABLE_I_FRAMES,
                        take ->
                                "Arrows a second: %d, damage: %d"
                                        .formatted(take.lastSecond(), Math.round(take.damage())),
                        player -> {
                            hold(
                                    player,
                                    enchanted(
                                            player, Items.CROSSBOW, Enchantments.QUICK_CHARGE, 3));
                            teleport(player, MAIN_X, 0.0F);
                            final int ravager = spawn(player, EntityTypes.RAVAGER, RANGED_DISTANCE);
                            giveHealth(player, ravager, TOUGH_TARGET_HEALTH);
                            return ravager;
                        },
                        take -> {
                            if (take.accelerated) {
                                take.click(InputConstants.MOUSE_BUTTON_RIGHT, CROSSBOW_CLICKS);
                            } else {
                                take.chargeAndShoot();
                                for (int arrow = 1; arrow < CROSSBOW_SHOTS; arrow++) {
                                    take.watch(BETWEEN_SHOTS_TICKS);
                                    take.chargeAndShoot();
                                }
                            }
                        },
                        take -> {
                            check(
                                    (take.accelerated
                                                    ? isExact(take.seen.size(), CROSSBOW_CLICKS / 2)
                                                    : take.seen.size() == CROSSBOW_SHOTS)
                                            && take.arrowsThatHurt == take.seen.size(),
                                    "Every shot must hurt, got "
                                            + take.arrowsThatHurt
                                            + " of "
                                            + take.seen.size());
                            return take.mostInASecond;
                        },
                        (off, on) -> off == 1.0D && on >= 2.0D),
                new Scene(
                        "trident",
                        "Trident with Loyalty, tapped",
                        "Vanilla behavior (a tap does not throw it)",
                        "Instant Shoot: a tap throws it, and it still comes back",
                        AcceleratedDamageConfig.INSTANT_SHOOT,
                        "",
                        take -> "Damage: %d".formatted(Math.round(take.damage())),
                        player -> {
                            hold(player, enchanted(player, Items.TRIDENT, Enchantments.LOYALTY, 3));
                            teleport(player, MAIN_X, 0.0F);
                            return spawn(player, EntityTypes.RAVAGER, CROSSBOW_DISTANCE);
                        },
                        take -> take.tap(TRIDENT_CLICKS),
                        Take::damage,
                        (off, on) -> off == 0.0D && on > 0.0D),
                new Scene(
                        "riptide",
                        "Trident with Riptide, tapped in water",
                        "Vanilla behavior (a tap does nothing)",
                        "Instant Shoot: a tap launches you",
                        AcceleratedDamageConfig.INSTANT_SHOOT,
                        "",
                        take -> "Blocks flown: %d".formatted(Math.round(take.blocksFlown())),
                        player -> {
                            hold(player, enchanted(player, Items.TRIDENT, Enchantments.RIPTIDE, 3));
                            teleport(player, new Vec3(POOL_X + 0.5D, FLOOR_Y, STAND_Z), LEAP_PITCH);
                            return player.getId();
                        },
                        take -> {
                            take.click(InputConstants.MOUSE_BUTTON_RIGHT, RIPTIDE_CLICKS);
                            if (take.accelerated) {
                                take.context.waitFor(
                                        client -> client.player.onGround(), ACTION_TIMEOUT_TICKS);
                            }
                        },
                        Take::blocksFlown,
                        (off, on) -> off < 1.0D && on > 8.0D),
                new Scene(
                        POISON,
                        "Poison",
                        "Vanilla behavior (it hurts bit by bit)",
                        "Faster Effect Ticking: the same poison, much faster",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take ->
                                "Poisoned for %.1f s, health lost: %d"
                                        .formatted(
                                                seconds(take.effectTicks),
                                                Math.round(take.damage())),
                        player -> {
                            teleport(player, MAIN_X, 0.0F);
                            return player.getId();
                        },
                        take -> {
                            take.onServer(
                                    _ ->
                                            take.timed =
                                                    player -> player.hasEffect(MobEffects.POISON));
                            ClientGameTestCommands.typeCommand(
                                    take.context,
                                    "effect give @s minecraft:poison 5 1",
                                    COMMAND_VISIBLE_TICKS);
                            take.holding(
                                    options -> options.keyUp,
                                    () -> take.watchUntilTimed("the poison wears off"));
                        },
                        take -> take.effectTicks,
                        (off, on) -> off == 100.0D && on == 10.0D),
                new Scene(
                        "fire",
                        "A hit with Fire Aspect",
                        "Vanilla behavior (it burns for a while)",
                        "Faster Effect Ticking: the same burn, much faster",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take ->
                                "Burned for %.1f s, damage: %d"
                                        .formatted(
                                                seconds(take.effectTicks),
                                                Math.round(take.damage())),
                        player -> {
                            hold(
                                    player,
                                    enchanted(
                                            player,
                                            Items.WOODEN_SWORD,
                                            Enchantments.FIRE_ASPECT,
                                            1));
                            teleport(player, MAIN_X, MELEE_PITCH);
                            return spawn(player, EntityTypes.HUSK, MELEE_DISTANCE);
                        },
                        take -> {
                            take.context.getInput().pressKey(options -> options.keyAttack);
                            // The tick of the click burns too.
                            take.effectTicks = 1;
                            take.time(player -> take.target().isOnFire(), "the husk stops burning");
                        },
                        take -> take.effectTicks,
                        (off, on) -> isTimed(off, 80) && isTimed(on, 8)),
                new Scene(
                        "consuming",
                        "Eating a Steak",
                        "Vanilla behavior",
                        "Faster Consuming",
                        AcceleratedDamageConfig.FASTER_CONSUMING,
                        "",
                        take -> "Eating time: %.2f s".formatted(seconds(take.effectTicks)),
                        player -> {
                            hold(player, new ItemStack(Items.COOKED_BEEF));
                            player.getFoodData().setFoodLevel(HUNGRY_FOOD_LEVEL);
                            teleport(player, MAIN_X, 0.0F);
                            return player.getId();
                        },
                        Take::eat,
                        take -> take.effectTicks,
                        (off, on) -> off == 32.0D && on == 3.0D),
                new Scene(
                        HEALING,
                        "Eating a Golden Apple",
                        "Vanilla behavior (you heal bit by bit)",
                        "Faster Effect Ticking with Faster Consuming: eaten and healed at once",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        AcceleratedDamageConfig.FASTER_CONSUMING,
                        take -> "Health: %d".formatted(Math.round(take.player().getHealth())),
                        player -> {
                            hold(player, new ItemStack(Items.GOLDEN_APPLE));
                            player.setHealth(4.0F);
                            // The floor in view moves on every frame of the walk.
                            teleport(player, MAIN_X, DROP_PITCH);
                            return player.getId();
                        },
                        take -> {
                            take.eat();
                            take.holdUntilEnd(options -> options.keyUp);
                            take.watch(take.accelerated ? RESULT_TICKS : HEALING_TICKS);
                        },
                        take -> take.player().getHealth(),
                        (off, on) -> on > off + 3.0D),
                new Scene(
                        DROWNING,
                        "Under water",
                        "Vanilla behavior (your air runs out slowly)",
                        "Faster Effect Ticking: your air runs out fast, and you drown",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take ->
                                "Air left: %.2f of %.0f s"
                                                .formatted(
                                                        seconds(
                                                                Math.max(
                                                                        0,
                                                                        take.player()
                                                                                .getAirSupply())),
                                                        seconds(take.player().getMaxAirSupply()))
                                        + (take.effectTicks == 0
                                                ? ""
                                                : ", after %.2f s"
                                                        .formatted(seconds(take.effectTicks))),
                        player -> {
                            // Protection slows drowning, so the player lives through the scene.
                            wear(player, NETHERITE, Enchantments.PROTECTION);
                            teleport(player, new Vec3(TANK_X + 0.5D, STAND_Y, TANK_STAND_Z), 0.0F);
                            return player.getId();
                        },
                        take -> {
                            take.onServer(
                                    player -> {
                                        take.airAtStart = player.getAirSupply();
                                        take.timed =
                                                taker ->
                                                        taker.getAirSupply() > 0
                                                                && AcceleratedDamageConfigManager
                                                                                .config()
                                                                                .fasterEffectTicking()
                                                                        == take.accelerated;
                                    });
                            take.accelerate();
                            take.holdUntilEnd(options -> options.keyUp);
                            take.watch(DROWNING_TICKS);
                        },
                        take -> {
                            final ServerPlayer player = take.player();
                            check(
                                    take.accelerated
                                            || take.airAtStart - player.getAirSupply()
                                                    == take.effectTicks,
                                    "The air used must match the time shown");
                            return take.damage();
                        },
                        (off, on) -> off == 0.0D && on > 1.0D),
                new Scene(
                        FREEZING,
                        "In powder snow",
                        "Vanilla behavior (you freeze slowly)",
                        "Faster Effect Ticking: you freeze fast, and it hurts",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take ->
                                "Frozen: %d%%, after %.1f s"
                                        .formatted(
                                                Math.round(
                                                        100.0F * take.player().getPercentFrozen()),
                                                seconds(take.effectTicks)),
                        player -> {
                            teleport(player, new Vec3(SNOW_X + 0.5D, STAND_Y, BESIDE_SNOW_Z), 0.0F);
                            return player.getId();
                        },
                        take -> {
                            take.onServer(
                                    _ ->
                                            take.timed =
                                                    player ->
                                                            player.getTicksFrozen() > 0
                                                                    && !player.isFullyFrozen());
                            take.holding(
                                    options -> options.keyUp, () -> take.watch(FREEZING_TICKS));
                        },
                        Take::damage,
                        (off, on) -> off == 0.0D && on > 3.0D),
                new Scene(
                        THORNS,
                        "A husk attacks Thorns armor",
                        "Vanilla behavior (it attacks now and then)",
                        "Faster Effect Ticking: it attacks without a pause, and Thorns answers",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take ->
                                "Attacks a second: %d, damage: %d"
                                        .formatted(take.lastSecond(), Math.round(take.damage())),
                        player -> {
                            wear(player, NETHERITE, Enchantments.PROTECTION);
                            player.setItemSlot(
                                    EquipmentSlot.CHEST,
                                    enchanted(
                                            player,
                                            Items.NETHERITE_CHESTPLATE,
                                            Enchantments.THORNS,
                                            3));
                            // With the ledge behind the player, no hit parts the two.
                            teleport(
                                    player,
                                    new Vec3(LEDGE_X + 0.5D, STAND_Y, LEDGE_FAR_Z - 0.4D),
                                    MELEE_PITCH);
                            final int husk =
                                    spawn(player, EntityTypes.HUSK, LEDGE_X, MELEE_DISTANCE - 1.0D);
                            // It outlives the scene, so its smoke never covers the view.
                            giveHealth(player, husk, THORNS_HEALTH);
                            return husk;
                        },
                        // Pressed against the ledge, the player stands its ground.
                        take -> take.holding(options -> options.keyDown, () -> take.watch(60)),
                        take -> take.mostInASecond,
                        (off, on) -> on > 5.0D * off),
                new Scene(
                        SHIELD,
                        "A skeleton shoots at a raised shield",
                        "Vanilla behavior (an arrow at a time)",
                        "Faster Effect Ticking: a stream of arrows, and still no health lost",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take ->
                                "Arrows shot: %d, health lost: %d"
                                        .formatted(take.seen.size(), Math.round(take.healthLost())),
                        player -> {
                            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                            // Looking down lifts the camera, which then sees over the player's
                            // head.
                            teleport(player, MAIN_X, OVER_HEAD_PITCH);
                            final int skeleton =
                                    spawn(player, EntityTypes.SKELETON, SKELETON_DISTANCE);
                            final Mob mob = (Mob) player.level().getEntity(skeleton);
                            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
                            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                            return skeleton;
                        },
                        take -> take.advance(SHOOTING_TICKS),
                        take -> {
                            check(
                                    take.player().getHealth() == take.player().getMaxHealth(),
                                    "No arrow may hurt the player, but it lost "
                                            + take.healthLost());
                            return take.seen.size();
                        },
                        (off, on) -> off > 0.0D && on > 2.0D * off),
                new Scene(
                        CREEPER,
                        "Lighting a creeper",
                        "Vanilla behavior (it hisses before it explodes)",
                        "Faster Effect Ticking: it explodes at once",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take -> "Fuse: %.2f s".formatted(seconds(take.effectTicks)),
                        player -> {
                            wear(player, NETHERITE, Enchantments.BLAST_PROTECTION);
                            hold(player, new ItemStack(Items.FLINT_AND_STEEL));
                            teleport(player, MAIN_X, CREEPER_PITCH);
                            final int creeper =
                                    spawn(player, EntityTypes.CREEPER, CREEPER_DISTANCE);
                            blastStand =
                                    BlastStand.behind(
                                            player,
                                            CREEPER_SHIELD,
                                            player.level().getEntity(creeper).position());
                            return creeper;
                        },
                        Take::lightCreeper,
                        take -> take.effectTicks,
                        (off, on) -> off == 30.0D && on == 3.0D),
                new Scene(
                        BLAZE,
                        "A blaze attacks",
                        "Vanilla behavior (a few fireballs, then a long pause)",
                        "Faster Effect Ticking: many more fireballs in the same time",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take -> "Fireballs: %d".formatted(take.seen.size()),
                        player -> {
                            wear(player, LEATHER, Enchantments.FIRE_PROTECTION);
                            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                            teleport(player, MAIN_X, BLAZE_PITCH);
                            return spawn(
                                    player,
                                    EntityTypes.BLAZE,
                                    MAIN_X - BLAZE_ASIDE,
                                    BLAZE_DISTANCE);
                        },
                        take -> take.advance(BLAZE_TICKS),
                        take -> take.seen.size(),
                        (off, on) -> off == 3.0D && on > 2.0D * off),
                new Scene(
                        CONDUIT,
                        "A conduit attacks a drowned",
                        "Vanilla behavior (a hit now and then)",
                        "Faster Effect Ticking: hit after hit",
                        AcceleratedDamageConfig.FASTER_EFFECT_TICKING,
                        "",
                        take ->
                                "Damage: %d".formatted(Math.round(take.damage()))
                                        + (take.hitGapTicks == 0
                                                ? ""
                                                : ", every %.1f s"
                                                        .formatted(seconds(take.hitGapTicks))),
                        player -> {
                            // Placed only now: it reaches the drowning scene's tank too, where
                            // it would let the player breathe.
                            player.level()
                                    .setBlockAndUpdate(
                                            new BlockPos(CONDUIT_X, CONDUIT_Y, TANK_Z),
                                            Blocks.CONDUIT.defaultBlockState());
                            teleport(
                                    player,
                                    new Vec3(CONDUIT_X + 0.5D, STAND_Y, CONDUIT_STAND_Z),
                                    CONDUIT_PITCH);
                            final int drowned =
                                    spawn(
                                            player,
                                            EntityTypes.DROWNED,
                                            CONDUIT_X,
                                            STAND_Z - (TANK_Z + TANK_RADIUS) - 0.5D);
                            // It outlives the hits that land while the command is typed.
                            giveHealth(player, drowned, DROWNED_HEALTH);
                            return drowned;
                        },
                        take -> {
                            take.accelerate();
                            take.sneaking(options -> options.keyUp, () -> take.watchUntilDead(90));
                        },
                        take -> take.hitGapTicks,
                        (off, on) -> off == 40.0D && on == 4.0D));
    }

    private static double film(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Scene scene,
            final boolean accelerated,
            final boolean typesCommand,
            final boolean slowed) {
        // Otherwise the target rejects most swings, whatever the cooldown.
        final boolean withInBoth = scene.id().equals(AXE);
        final int target =
                server.computeOnServer(
                        minecraftServer -> {
                            useSettings("", "");
                            final ServerPlayer player = player(minecraftServer);
                            reset(player);
                            // On Easy, some arrows drop onto the player's head from behind,
                            // which no shield blocks.
                            command(
                                    minecraftServer,
                                    "difficulty " + (scene.id().equals(SHIELD) ? "hard" : "easy"));
                            final int id = scene.setup().prepare(player);
                            player.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                            return id;
                        });
        final Vec3 stand =
                server.computeOnServer(minecraftServer -> player(minecraftServer).position());
        context.waitFor(
                client ->
                        client.player.position().distanceTo(stand) < 0.5D
                                && client.level.getEntity(target) != null,
                LOAD_TIMEOUT_TICKS);
        ClientGameTestCommands.clearChat(context);
        context.runOnClient(
                client -> {
                    client.options.setCameraType(
                            FROM_BEHIND.contains(scene.id())
                                    ? CameraType.THIRD_PERSON_BACK
                                    : CameraType.FIRST_PERSON);
                    client.options
                            .particles()
                            .set(
                                    WITHOUT_PARTICLES.contains(scene.id())
                                            ? ParticleStatus.MINIMAL
                                            : ParticleStatus.ALL);
                });
        // The weapon charges before the cut.
        context.waitTicks(SETTLE_TICKS);
        ClientGameTestWaits.waitForRenderSettled(context, MOVED_IDLE_TICKS, LOAD_TIMEOUT_TICKS);

        // Air and warmth run out while the scene settles, so the scene starts with both full.
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    player.setAirSupply(player.getMaxAirSupply());
                    player.setTicksFrozen(0);
                    useSettings(
                            accelerated != typesCommand && !ACCELERATED_LATE.contains(scene.id())
                                    ? scene.setting()
                                    : "",
                            withInBoth || accelerated && !typesCommand ? scene.with() : "");
                });

        // The last scene's smoke can outlive the cut.
        context.runOnClient(client -> client.particleEngine.clearParticles());

        final Take take = new Take(context, server, scene, target, accelerated, slowed);
        try {
            return play(take, typesCommand, withInBoth);
        } finally {
            take.releaseHeldKey();
        }
    }

    private static double play(
            final Take take, final boolean typesCommand, final boolean withInBoth) {
        final ClientGameTestContext context = take.context;
        final TestDedicatedServerContext server = take.server;
        final Scene scene = take.scene;
        final boolean accelerated = take.accelerated;
        final boolean shoots = scene.id().equals(BLAZE) || scene.id().equals(SHIELD);
        if (shoots) {
            // The shield is up before the first shot, and the mob shoots before the cut.
            take.holdUntilEnd(options -> options.keyUse);
            ClientGameTestWaits.waitForServer(
                    context,
                    server,
                    minecraftServer -> player(minecraftServer).isBlocking(),
                    ACTION_TIMEOUT_TICKS,
                    "the player blocks with the shield");
        }
        if (shoots || scene.id().equals(THORNS)) {
            take.wake();
        }
        if (scene.id().equals(BLAZE) && !accelerated) {
            // Vanilla's blaze burns for three seconds before it shoots.
            context.waitTicks(BLAZE_BURNING_TICKS);
        }
        final String id = take.stageId();
        ClientGameTestStages.markStage(id, StageOptions.DEFAULT.withLiveCaption());
        if (!accelerated) {
            ClientGameTestStages.allowNewStart(
                    context, "Another weapon or effect, with its own target and distance");
        }
        final String walk = WALKS.get(scene.id());
        if (walk != null) {
            ClientGameTestStages.allowWalk(context, walk);
        }
        if (take.slowed) {
            FilmMeasurements.showNamedStep(
                    context,
                    id,
                    scene.title(),
                    take.caption(),
                    "",
                    SLOWED,
                    "the tick rate that the scene types is a tenth of the normal one");
        } else {
            ClientGameTestRecorder.showStep(context, id, scene.title(), take.caption());
        }
        if (typesCommand) {
            typeSetting(context, scene.setting(), accelerated);
            if (accelerated && !withInBoth && !scene.with().isEmpty()) {
                typeSetting(context, scene.with(), true);
            }
        }
        if (take.slowed) {
            ClientGameTestCommands.typeCommand(
                    context, "tick rate " + SLOWED_TICK_RATE, COMMAND_VISIBLE_TICKS);
            context.waitFor(
                    client -> client.level.tickRateManager().tickrate() == SLOWED_TICK_RATE,
                    ACTION_TIMEOUT_TICKS);
        }
        server.runOnServer(minecraftServer -> running = take);
        scene.act().play(take);
        take.watch(RESULT_TICKS);
        final double result = take.result();
        if (take.slowed) {
            // Typed at this speed, the way back would take longer than the blast.
            server.runOnServer(
                    minecraftServer ->
                            minecraftServer
                                    .tickRateManager()
                                    .setTickRate(SharedConstants.TICKS_PER_SECOND));
        }
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
        if (shoots) {
            // The shield stays up until the last shots have landed, which may not hurt either.
            take.rest();
            take.watch(RESULT_TICKS);
            take.result();
        }
        server.runOnServer(minecraftServer -> running = null);
        AcceleratedDamage.LOGGER.info("{}: {}, events {}", id, take.counter, take.events);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    check(player.isAlive(), "The player must survive " + id);
                    if (blastStand != null) {
                        blastStand.requireUnharmed(player);
                    }
                });
        return result;
    }

    private static void typeSetting(
            final ClientGameTestContext context, final String setting, final boolean enabled) {
        ClientGameTestCommands.typeCommand(
                context,
                "accelerateddamage config " + setting + (enabled ? " enable" : " disable"),
                COMMAND_VISIBLE_TICKS);
        ClientGameTestCommands.awaitChat(
                context,
                EnumAcceleratedDamageSetting.byKey(setting).displayName().getString()
                        + " is now "
                        + (enabled ? "On" : "Off"));
        ClientGameTestStages.hold(context, AFTER_COMMAND_TICKS);
    }

    /** One filmed take: its inputs, its counter and what it measured. */
    private static final class Take {
        private final ClientGameTestContext context;
        private final TestDedicatedServerContext server;
        private final Scene scene;
        private final int target;
        private final boolean accelerated;
        private final boolean slowed;
        private MinecraftServer minecraftServer;
        private String counter = "";
        private int tick;
        private double lastDamage;

        /** The projectiles that have flown in this take. */
        private final Set<Integer> seen = new HashSet<>();

        /** When each projectile was shot, or each attack on the player landed. */
        private final List<Integer> events = new ArrayList<>();

        private int fullyDrawn;
        private int arrowsThatHurt;
        private int mostInASecond;
        private int lastAttack;
        private int lastHitTick;
        private int hitGapTicks;
        private boolean hasObserved;

        private Function<Options, KeyMapping> heldKey;
        private boolean isTiming;
        private boolean timedOnServer;
        private boolean hasTimed;
        private Predicate<ServerPlayer> timed = _ -> false;
        private int effectTicks;
        private int airAtStart;

        private Take(
                final ClientGameTestContext context,
                final TestDedicatedServerContext server,
                final Scene scene,
                final int target,
                final boolean accelerated,
                final boolean slowed) {
            this.context = context;
            this.server = server;
            this.scene = scene;
            this.target = target;
            this.accelerated = accelerated;
            this.slowed = slowed;
        }

        private String stageId() {
            return "accelerateddamage."
                    + this.scene.id()
                    + (this.slowed ? ".slow" : this.accelerated ? ".on" : ".off");
        }

        private String caption() {
            return this.slowed
                    ? SLOWED_CAPTION
                    : this.accelerated ? this.scene.accelerated() : this.scene.vanilla();
        }

        private ServerPlayer player() {
            return AcceleratedDamageShowcase.player(this.minecraftServer);
        }

        private double damage() {
            final Entity entity = this.player().level().getEntity(this.target);
            if (entity instanceof Player player) {
                return player.getMaxHealth() - player.getHealth();
            }
            return entity instanceof Mob mob
                    ? mob.getMaxHealth() - mob.getHealth()
                    : this.lastDamage;
        }

        private double healthLost() {
            return this.player().getMaxHealth() - this.player().getHealth();
        }

        private double blocksFlown() {
            return Math.max(0.0D, STAND_Z - this.player().getZ());
        }

        private Entity target() {
            return this.player().level().getEntity(this.target);
        }

        private int lastSecond() {
            return (int)
                    this.events.stream()
                            .filter(event -> this.tick - event < SharedConstants.TICKS_PER_SECOND)
                            .count();
        }

        private double result() {
            return this.server.computeOnServer(
                    current -> {
                        this.minecraftServer = current;
                        return this.scene.result().applyAsDouble(this);
                    });
        }

        private void observe() {
            final ServerPlayer player = this.player();
            for (final Projectile projectile :
                    player.level().getEntitiesOfClass(Projectile.class, PLATFORM)) {
                if (this.seen.add(projectile.getId())) {
                    if (projectile instanceof AbstractArrow arrow && arrow.isCritArrow()) {
                        this.fullyDrawn++;
                    }
                    this.events.add(this.tick - projectile.tickCount);
                }
            }
            if (player.getLastHurtByMob() != null
                    && player.getLastHurtByMobTimestamp() != this.lastAttack) {
                this.lastAttack = player.getLastHurtByMobTimestamp();
                this.events.add(this.lastAttack);
            }
            this.mostInASecond = Math.max(this.mostInASecond, this.lastSecond());
            if (this.target() instanceof Mob mob) {
                this.arrowsThatHurt = mob.getArrowCount();
                final double damage = mob.getMaxHealth() - mob.getHealth();
                if (damage > this.lastDamage && this.hasObserved) {
                    if (this.lastHitTick > 0) {
                        this.hitGapTicks = this.tick - this.lastHitTick;
                    }
                    this.lastHitTick = this.tick;
                }
                this.hasObserved = true;
                this.lastDamage = damage;
            }
        }

        /** Every server tick writes the scene's numbers over the hotbar when they changed. */
        private void onServerTick(final MinecraftServer current) {
            this.minecraftServer = current;
            this.tick = this.player().tickCount;
            this.observe();
            this.timeServerTick();
            final String text = this.scene.counter().apply(this);
            if (!text.equals(this.counter)) {
                this.counter = text;
                this.player().sendOverlayMessage(Component.literal(text));
            }
        }

        private void timeServerTick() {
            if (this.hasTimed) {
                return;
            }
            final boolean lasts = this.timed.test(this.player());
            if (lasts) {
                this.timedOnServer = true;
            }
            if (this.timedOnServer) {
                this.effectTicks++;
                this.hasTimed = !lasts;
            }
        }

        private void tick() {
            this.context.waitTick();
        }

        /** Counts the ticks the effect lasts, from when it is first seen unless it already runs. */
        private void time(final Predicate<ServerPlayer> effect, final String end) {
            this.tick();
            this.awaitEnd(
                    () -> {
                        final boolean lasts = effect.test(this.player());
                        if (this.isTiming) {
                            this.effectTicks++;
                            this.hasTimed = !lasts;
                        }
                        this.isTiming |= lasts;
                        return this.hasTimed;
                    },
                    end);
        }

        private void awaitEnd(final BooleanSupplier hasEnded, final String end) {
            ClientGameTestWaits.waitForServer(
                    this.context,
                    this.server,
                    _ -> hasEnded.getAsBoolean(),
                    EFFECT_LIMIT_TICKS,
                    end);
        }

        private void watch(final int ticks) {
            this.context.waitTicks(ticks);
        }

        private void watchUntilTimed(final String end) {
            this.tick();
            this.awaitEnd(() -> this.hasTimed, end);
        }

        private void watchUntilDead(final int ticks) {
            for (int tick = 0; tick < ticks && this.isTargetAlive(); tick++) {
                this.tick();
            }
        }

        private boolean isTargetAlive() {
            return this.server.computeOnServer(
                    current ->
                            AcceleratedDamageShowcase.player(current).level().getEntity(this.target)
                                            instanceof Mob mob
                                    && mob.isAlive());
        }

        private void onServer(final Consumer<ServerPlayer> action) {
            this.server.runOnServer(
                    current -> action.accept(AcceleratedDamageShowcase.player(current)));
        }

        private void wake() {
            this.onServer(
                    player -> {
                        final Mob mob = (Mob) player.level().getEntity(this.target);
                        mob.setNoAi(false);
                        mob.setTarget(player);
                    });
        }

        private void accelerate() {
            if (this.accelerated) {
                typeSetting(this.context, this.scene.setting(), true);
            }
        }

        /** The mob stops, so that nothing hits the player once the shield is down. */
        private void rest() {
            this.onServer(
                    player -> {
                        ((Mob) player.level().getEntity(this.target)).setNoAi(true);
                    });
        }

        /** The caption states the rate and the CPS counter shows it. */
        private void click(final int button, final int count) {
            FilmMeasurements.click(
                    this.context,
                    this.stageId(),
                    this.scene.title() + ". " + this.caption(),
                    button,
                    CLICKS_PER_SECOND,
                    count);
        }

        /** Clicks at the same rate where some clicks do nothing: the trident is still away. */
        private void tap(final int count) {
            for (int tap = 0; tap < count; tap++) {
                this.context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                this.tick();
                this.context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                this.watch(SharedConstants.TICKS_PER_SECOND / CLICKS_PER_SECOND - 1);
            }
        }

        private void holding(final Function<Options, KeyMapping> key, final Runnable action) {
            this.context.getInput().holdKey(key);
            try {
                action.run();
            } finally {
                this.context.getInput().releaseKey(key);
            }
        }

        /**
         * Keeps a walk going past the end of the scene, so that it does not end in a slow drift.
         */
        private void holdUntilEnd(final Function<Options, KeyMapping> key) {
            this.context.getInput().holdKey(key);
            this.heldKey = key;
        }

        private void releaseHeldKey() {
            if (this.heldKey != null) {
                this.context.getInput().releaseKey(this.heldKey);
            }
        }

        private void advance(final int ticks) {
            this.holding(options -> options.keyUp, () -> this.watch(ticks));
        }

        private void sneaking(final Function<Options, KeyMapping> key, final Runnable action) {
            this.holding(options -> options.keyShift, () -> this.holding(key, action));
        }

        private void use(final int ticks) {
            this.holding(options -> options.keyUse, () -> this.watch(ticks));
        }

        /** Loads a Quick Charge III crossbow, which takes ten ticks, and shoots it. */
        private void chargeAndShoot() {
            this.use(13);
            this.watch(3);
            this.use(2);
        }

        private void eat() {
            this.context.getInput().holdKey(options -> options.keyUse);
            // The first tick of eating has passed when it is first seen.
            this.effectTicks = 1;
            try {
                this.time(LivingEntity::isUsingItem, "the food is eaten");
            } finally {
                this.context.getInput().releaseKey(options -> options.keyUse);
            }
        }

        private void dropAndSmash() {
            this.context.getInput().holdKey(options -> options.keyUp);
            try {
                this.context.waitFor(
                        client -> client.player.getY() < STAND_Y + LEDGE_HEIGHT - 0.5D,
                        ACTION_TIMEOUT_TICKS);
            } finally {
                this.context.getInput().releaseKey(options -> options.keyUp);
            }
            this.context.waitFor(client -> isTarget(client, this.target), ACTION_TIMEOUT_TICKS);
            this.click(InputConstants.MOUSE_BUTTON_LEFT, SMASH_CLICKS);
        }

        private void lightCreeper() {
            ClientGameTestPlayerActions.requireLookingAtEntity(this.context, this.target);
            this.onServer(
                    _ ->
                            this.timed =
                                    _ ->
                                            this.target() instanceof Creeper creeper
                                                    && creeper.isIgnited());
            this.context.getInput().pressKey(options -> options.keyUse);
            this.watchUntilTimed("the creeper explodes");
        }
    }

    private static boolean isTarget(final Minecraft client, final int entityId) {
        return client.hitResult instanceof EntityHitResult hit
                && hit.getEntity().getId() == entityId;
    }

    /** Turns on the two named settings, and everything else off. */
    private static void useSettings(final String setting, final String with) {
        for (final EnumAcceleratedDamageSetting candidate : EnumAcceleratedDamageSetting.ALL) {
            candidate.set(
                    AcceleratedDamageConfigManager.config(),
                    candidate.key().equals(setting) || candidate.key().equals(with));
        }
    }

    /**
     * A film shows exactly what its caption states. Without a graphics card the server and the
     * client drift apart by a tick now and then, so a plain test does not count that closely.
     */
    private static boolean isExact(final double measured, final double stated) {
        return measured == stated || !GameTestRecorderEnvironment.isFilm();
    }

    private static boolean isTimed(final double ticks, final int expected) {
        return ticks == expected || ticks == expected - 1;
    }

    private static double seconds(final int ticks) {
        return (double) ticks / SharedConstants.TICKS_PER_SECOND;
    }

    private static void hold(final ServerPlayer player, final ItemStack stack) {
        player.getInventory().setItem(0, stack);
    }

    private static ItemStack enchanted(
            final ServerPlayer player,
            final Item item,
            final ResourceKey<Enchantment> enchantment,
            final int level) {
        final ItemStack stack = new ItemStack(item);
        enchant(player, stack, enchantment, level);
        return stack;
    }

    private static ItemStack enchanted(
            final ServerPlayer player,
            final Item item,
            final ResourceKey<Enchantment> first,
            final int firstLevel,
            final ResourceKey<Enchantment> second,
            final int secondLevel) {
        final ItemStack stack = enchanted(player, item, first, firstLevel);
        enchant(player, stack, second, secondLevel);
        return stack;
    }

    private static void enchant(
            final ServerPlayer player,
            final ItemStack stack,
            final ResourceKey<Enchantment> enchantment,
            final int level) {
        stack.enchant(
                player.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(enchantment),
                level);
    }

    private static void wear(
            final ServerPlayer player,
            final List<Item> armor,
            final ResourceKey<Enchantment> enchantment) {
        final List<EquipmentSlot> slots =
                List.of(
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET);
        for (int index = 0; index < slots.size(); index++) {
            player.setItemSlot(
                    slots.get(index),
                    enchanted(player, armor.get(index), enchantment, PROTECTION_LEVEL));
        }
    }

    private static void giveHealth(final ServerPlayer player, final int mobId, final float health) {
        final Mob mob = (Mob) player.level().getEntity(mobId);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth(health);
    }

    private static int spawn(
            final ServerPlayer player,
            final EntityType<? extends Mob> type,
            final double distance) {
        return spawn(player, type, MAIN_X, distance);
    }

    /** Spawns a still mob north of the strip's start, facing the player. */
    private static int spawn(
            final ServerPlayer player,
            final EntityType<? extends Mob> type,
            final int stripX,
            final double distance) {
        final Mob mob = type.create(player.level(), EntitySpawnReason.COMMAND);
        check(mob != null, "Failed to create " + type);
        mob.setPos(new Vec3(stripX + 0.5D, STAND_Y, STAND_Z - distance));
        mob.setYRot(0.0F);
        mob.setYBodyRot(0.0F);
        mob.setYHeadRot(0.0F);
        mob.setNoAi(true);
        // It stays in reach, whatever hits it.
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
        mob.setPersistenceRequired();
        check(player.level().addFreshEntity(mob), "Failed to spawn " + type);
        return mob.getId();
    }

    /** Walls that do not show keep the water in and the view clear. */
    private static void tank(final ServerLevel level, final int x, final int north) {
        final BlockPos low = new BlockPos(x - TANK_RADIUS, STAND_Y, TANK_Z - north);
        final BlockPos high =
                new BlockPos(x + TANK_RADIUS, STAND_Y + TANK_HEIGHT, TANK_Z + TANK_RADIUS);
        fill(level, low.offset(-1, 0, -1), high.offset(1, 0, 1), Blocks.BARRIER);
        fill(level, low, high, Blocks.WATER);
    }

    /** The full frame of three rings, which lets the conduit inside it attack. */
    private static void conduitFrame(final ServerLevel level) {
        final BlockPos centre = new BlockPos(CONDUIT_X, CONDUIT_Y, TANK_Z);
        final int radius = CONDUIT_FRAME_RADIUS;
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        centre.offset(-radius, -radius, -radius),
                        centre.offset(radius, radius, radius))) {
            final int x = Math.abs(pos.getX() - centre.getX());
            final int y = Math.abs(pos.getY() - centre.getY());
            final int z = Math.abs(pos.getZ() - centre.getZ());
            final boolean onAxisPlane = x == 0 || y == 0 || z == 0;
            if (onAxisPlane && Math.max(x, Math.max(y, z)) == radius) {
                level.setBlock(pos, Blocks.PRISMARINE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void fill(
            final ServerLevel level, final BlockPos from, final BlockPos to, final Block block) {
        for (final BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void reset(final ServerPlayer player) {
        final Predicate<Entity> leftover = entity -> !(entity instanceof Player);
        player.level().getEntities(player, PLATFORM, leftover).forEach(Entity::discard);
        blastStand = null;
        fill(player.level(), CREEPER_SHIELD, CREEPER_SHIELD, Blocks.AIR);
        fill(player.level(), CREEPER_GROUND, CREEPER_GROUND, Blocks.SMOOTH_QUARTZ);
        // The last scene's number would still be fading over the hotbar.
        player.sendOverlayMessage(Component.empty());
        player.stopUsingItem();
        player.getInventory().clearContent();
        player.getInventory().setSelectedSlot(0);
        player.setGameMode(GameType.SURVIVAL);
        player.removeAllEffects();
        player.setAbsorptionAmount(0.0F);
        player.setHealth(player.getMaxHealth());
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
        player.getFoodData().setFoodLevel(FOOD_WITHOUT_HEALING);
        player.getFoodData().setSaturation(0.0F);
        player.setAirSupply(player.getMaxAirSupply());
        player.setTicksFrozen(0);
        player.clearFire();
        player.setArrowCount(0);
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void teleport(final ServerPlayer player, final int stripX, final float pitch) {
        teleport(player, new Vec3(stripX + 0.5D, STAND_Y, STAND_Z), pitch);
    }

    private static void teleport(final ServerPlayer player, final Vec3 stand, final float pitch) {
        player.teleportTo(player.level(), stand.x, stand.y, stand.z, Set.of(), NORTH, pitch, true);
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void command(final MinecraftServer server, final String command) {
        final CommandSourceStack source =
                server.createCommandSourceStack()
                        .withPermission(PermissionSet.ALL_PERMISSIONS)
                        .withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, command);
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}

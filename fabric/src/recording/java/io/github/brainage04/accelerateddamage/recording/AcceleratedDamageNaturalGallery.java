package io.github.brainage04.accelerateddamage.recording;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.InputOverlay;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CloudStatus;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

/// Captures four 1920x1080 natural-Overworld before/after gallery screenshots (mid-air arrow
/// streams and rapid melee combo bursts) with zero test HUD overlays and cleared chat.
@SuppressWarnings("UnstableApiUsage")
public final class AcceleratedDamageNaturalGallery implements FabricClientGameTest {
    private static final String OUTPUT_DIR_PROPERTY = "accelerateddamage.gallery.outputDir";
    private static final String NATURAL_WORLD_SEED = "accelerateddamage-meadow-42";
    private static final int IMAGE_WIDTH = 1920;
    private static final int IMAGE_HEIGHT = 1080;
    private static final int CLEAR_WEATHER_TICKS = 100_000;
    private static final int BIOME_SEARCH_RADIUS = 1600;
    private static final int CLEARING_SCAN_RADIUS = 64;
    private static final int CLEARING_SCAN_STEP = 4;
    private static final int RENDER_CHUNK_WINDOW_RADIUS = 10;
    private static final int CHUNK_WINDOW_TIMEOUT_TICKS = 400;
    private static final int RENDER_SETTLED_IDLE_TICKS = 10;
    private static final int RENDER_SETTLED_TIMEOUT_TICKS = 200;
    private static final String GALLERY_TEAM = "natural_gallery";
    private static final double ARROW_GRAVITY_AIM_LIFT = 0.45D;

    private static final UUID ARCHER_ONE_UUID =
            UUID.fromString("11111111-2222-3333-4444-555555555501");
    private static final UUID ARCHER_TWO_UUID =
            UUID.fromString("11111111-2222-3333-4444-555555555502");
    private static final UUID ARROW_TARGET_UUID =
            UUID.fromString("11111111-2222-3333-4444-555555555503");
    private static final UUID MELEE_ATTACKER_UUID =
            UUID.fromString("11111111-2222-3333-4444-555555555504");
    private static final UUID MELEE_TARGET_UUID =
            UUID.fromString("11111111-2222-3333-4444-555555555505");

    @Override
    public void runTest(final ClientGameTestContext context) {
        final Path outputDir = resolveOutputDir();
        ensureEulaAccepted();
        final Properties serverProperties = naturalServerProperties();

        context.runOnClient(
                client -> {
                    InputOverlay.setEnabled(false);
                    client.options.renderDistance().set(12);
                    client.options.cloudStatus().set(CloudStatus.FANCY);
                    client.options.particles().set(ParticleStatus.ALL);
                    client.options.guiScale().set(3);
                    client.options.fov().set(70);
                });

        // Disable TestWorldBuilder's consistent-settings preset (which forces Superflat) so the
        // server creates a naturally generated normal Overworld.
        try (TestDedicatedServerContext server =
                context.worldBuilder()
                        .setUseConsistentSettings(false)
                        .adjustSettings(ui -> ui.setSeed(NATURAL_WORLD_SEED))
                        .createServer(serverProperties)) {
            final BlockPos origin =
                    server.computeOnServer(AcceleratedDamageNaturalGallery::prepareNaturalWorld);
            try {
                ClientGameTestServers.connectToDedicatedServer(
                        context, server, "Accelerated Damage Natural Gallery");
                ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);

                final int viewerId =
                        server.computeOnServer(current -> setupViewerPlayer(current, origin));
                // Select hotbar slot 9 (empty) on the client so no held tool obstructs the right
                // side of the combat scene while keeping the survival hotbar intact.
                context.getInput().pressKey(options -> options.keyHotbarSlots[8]);
                waitForChunksRendered(context);
                server.runOnServer(
                        current -> {
                            final ServerPlayer viewer = player(current, viewerId);
                            viewer.getAbilities().flying = false;
                            viewer.getAbilities().mayfly = false;
                            viewer.onUpdateAbilities();
                            viewer.resetFallDistance();
                            viewer.setHealth(viewer.getMaxHealth());
                        });
                context.waitTicks(4);

                captureArrowStreamPair(context, server, viewerId, origin, outputDir);
                captureMeleeComboPair(context, server, viewerId, origin, outputDir);
            } finally {
                ClientGameTestServers.disconnectFromDedicatedServer(context);
            }
        }
    }

    private static void ensureEulaAccepted() {
        try {
            Files.writeString(Path.of("eula.txt"), "eula=true\n");
        } catch (final IOException exception) {
            throw new AssertionError("Failed to write eula.txt for gallery server", exception);
        }
    }

    private static Path resolveOutputDir() {
        final String configured = System.getProperty(OUTPUT_DIR_PROPERTY);
        if (configured == null || configured.isBlank()) {
            throw new IllegalStateException(
                    "Required system property '" + OUTPUT_DIR_PROPERTY + "' is not set.");
        }
        final Path dir = Path.of(configured).toAbsolutePath();
        try {
            Files.createDirectories(dir);
        } catch (final IOException exception) {
            throw new AssertionError(
                    "Failed to create gallery output directory: " + dir, exception);
        }
        return dir;
    }

    private static Properties naturalServerProperties() {
        final Properties props = new Properties();
        props.setProperty(
                "server-port", Integer.toString(ClientGameTestServers.findAvailablePort()));
        props.setProperty("level-type", "minecraft:normal");
        props.setProperty("level-seed", NATURAL_WORLD_SEED);
        props.setProperty("generate-structures", "true");
        props.setProperty("view-distance", "12");
        props.setProperty("simulation-distance", "8");
        props.setProperty("spawn-protection", "0");
        props.setProperty("pvp", "true");
        props.setProperty("difficulty", "normal");
        return props;
    }

    private static BlockPos prepareNaturalWorld(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        if (level.isFlat()) {
            throw new AssertionError("Expected a naturally generated Overworld, not superflat.");
        }

        final GameRules rules = level.getGameRules();
        rules.set(GameRules.PVP, true, server);
        rules.set(GameRules.ADVANCE_TIME, false, server);
        rules.set(GameRules.ADVANCE_WEATHER, false, server);
        rules.set(GameRules.SPAWN_MOBS, false, server);
        rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, false, server);
        rules.set(ModGameRules.disableIframes, false, server);
        rules.set(ModGameRules.disableAttackCooldown, false, server);
        rules.set(ModGameRules.instantShoot, false, server);
        rules.set(ModGameRules.fasterEffectTicking, false, server);

        server.clockManager()
                .moveToTimeMarker(
                        level.dimensionType().defaultClock().orElseThrow(), ClockTimeMarkers.NOON);
        server.setWeatherParameters(CLEAR_WEATHER_TICKS, 0, false, false);

        final Scoreboard scoreboard = server.getScoreboard();
        final PlayerTeam team =
                scoreboard.getPlayerTeam(GALLERY_TEAM) != null
                        ? scoreboard.getPlayerTeam(GALLERY_TEAM)
                        : scoreboard.addPlayerTeam(GALLERY_TEAM);
        team.setNameTagVisibility(Team.Visibility.NEVER);
        team.setAllowFriendlyFire(true);

        final BlockPos origin = findScenicClearing(level);
        clearNearbyMobs(level, origin);
        return origin;
    }

    /// Finds a naturally level grass clearing facing North (-Z) toward trees and rolling terrain,
    /// so attackers at lower X appear on the left and targets at higher X appear on the right.
    private static BlockPos findScenicClearing(final ServerLevel level) {
        final Pair<BlockPos, Holder<Biome>> biomeHit =
                level.findClosestBiome3d(
                        holder ->
                                holder.is(Biomes.PLAINS)
                                        || holder.is(Biomes.MEADOW)
                                        || holder.is(Biomes.SUNFLOWER_PLAINS),
                        BlockPos.ZERO,
                        BIOME_SEARCH_RADIUS,
                        32,
                        64);
        if (biomeHit == null) {
            throw new AssertionError(
                    "No plains, meadow, or sunflower plains biome found within "
                            + BIOME_SEARCH_RADIUS
                            + " blocks of world origin.");
        }
        final BlockPos anchor = biomeHit.getFirst();

        BlockPos bestPos = null;
        int bestScore = Integer.MIN_VALUE;
        for (int dx = -CLEARING_SCAN_RADIUS; dx <= CLEARING_SCAN_RADIUS; dx += CLEARING_SCAN_STEP) {
            for (int dz = -CLEARING_SCAN_RADIUS;
                    dz <= CLEARING_SCAN_RADIUS;
                    dz += CLEARING_SCAN_STEP) {
                final int x = anchor.getX() + dx;
                final int z = anchor.getZ() + dz;
                final int score = scoreClearing(level, x, z);
                if (score > bestScore) {
                    bestScore = score;
                    bestPos = new BlockPos(x, groundY(level, x, z), z);
                }
            }
        }
        if (bestPos == null) {
            throw new AssertionError(
                    "Could not find a natural grassy clearing with scenic backdrop near " + anchor);
        }
        return bestPos;
    }

    private static int scoreClearing(final ServerLevel level, final int ox, final int oz) {
        final int baseY = groundY(level, ox + 6, oz);
        int minY = baseY;
        int maxY = baseY;
        int grassCount = 0;

        // Combat lane spans dx in [-1..13], dz in [-2..2]; camera sits south at dz in [4..8]
        // looking north (-Z) toward trees and rolling hills.
        for (int dx = -1; dx <= 13; dx++) {
            for (int dz = -2; dz <= 8; dz++) {
                final int x = ox + dx;
                final int z = oz + dz;
                final int surfaceY = groundY(level, x, z);
                final int worldSurfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                final BlockPos groundPos = new BlockPos(x, surfaceY - 1, z);
                final BlockState ground = level.getBlockState(groundPos);
                if (!ground.getFluidState().isEmpty()
                        || !level.getBlockState(new BlockPos(x, surfaceY, z))
                                .getFluidState()
                                .isEmpty()) {
                    return Integer.MIN_VALUE;
                }
                // Allow wildflowers and 2-block tall grass/sunflowers, reject overhanging trees.
                if (worldSurfaceY > surfaceY + 3) {
                    return Integer.MIN_VALUE;
                }
                if (ground.is(Blocks.GRASS_BLOCK)) {
                    grassCount++;
                }
                if (dz <= 2) {
                    minY = Math.min(minY, surfaceY);
                    maxY = Math.max(maxY, surfaceY);
                    if (maxY - minY > 3) {
                        return Integer.MIN_VALUE;
                    }
                } else if (Math.abs(surfaceY - baseY) > 4) {
                    return Integer.MIN_VALUE;
                }
            }
        }

        int treesInBackdrop = 0;
        int hillsInBackdrop = 0;
        for (int dx = -14; dx <= 26; dx += 2) {
            for (int dz = -36; dz <= -6; dz += 2) {
                final int x = ox + dx;
                final int z = oz + dz;
                final int surfaceY = groundY(level, x, z);
                final int worldSurfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                if (worldSurfaceY > surfaceY + 3) {
                    final BlockState canopy =
                            level.getBlockState(new BlockPos(x, worldSurfaceY - 1, z));
                    if (canopy.is(BlockTags.LEAVES) || canopy.is(BlockTags.LOGS)) {
                        treesInBackdrop++;
                    }
                }
                if (surfaceY >= baseY + 2 && surfaceY <= baseY + 20) {
                    hillsInBackdrop++;
                }
            }
        }
        return grassCount
                - (maxY - minY) * 18
                + Math.min(treesInBackdrop, 35) * 6
                + Math.min(hillsInBackdrop, 35) * 3;
    }

    private static void clearNearbyMobs(final ServerLevel level, final BlockPos origin) {
        final AABB box = new AABB(origin).inflate(28.0D, 16.0D, 28.0D);
        for (final Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            mob.discard();
        }
    }

    private static int setupViewerPlayer(final MinecraftServer server, final BlockPos origin) {
        final ServerLevel level = server.overworld();
        final ServerPlayer viewer = server.getPlayerList().getPlayers().getFirst();
        viewer.setGameMode(GameType.SURVIVAL);
        viewer.addEffect(
                new MobEffectInstance(MobEffects.RESISTANCE, 2000, 4, false, false, false));
        viewer.getAbilities().mayfly = true;
        viewer.getAbilities().flying = true;
        viewer.onUpdateAbilities();
        viewer.resetFallDistance();
        viewer.setDeltaMovement(Vec3.ZERO);
        viewer.setHealth(viewer.getMaxHealth());
        viewer.getFoodData().setFoodLevel(20);
        viewer.getFoodData().setSaturation(5.0F);
        viewer.setExperienceLevels(18);
        viewer.setExperiencePoints(20);
        viewer.getInventory().clearContent();

        equipArmor(
                viewer,
                new ItemStack(Items.IRON_HELMET),
                new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.IRON_LEGGINGS),
                new ItemStack(Items.IRON_BOOTS));

        viewer.getInventory()
                .setItem(0, enchanted(server, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 4));
        viewer.getInventory().setItem(1, enchanted(server, Items.BOW, Enchantments.POWER, 4));
        viewer.getInventory().setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));
        viewer.getInventory().setItem(3, new ItemStack(Items.COOKED_BEEF, 24));
        viewer.getInventory().setItem(4, new ItemStack(Items.GOLDEN_APPLE, 4));
        viewer.getInventory().setItem(5, new ItemStack(Items.COBBLESTONE, 48));
        viewer.getInventory().setItem(6, new ItemStack(Items.TORCH, 32));
        viewer.getInventory().setItem(7, new ItemStack(Items.ARROW, 52));
        viewer.getInventory().setSelectedSlot(8);

        final int camX = origin.getX() + 6;
        final int camZ = origin.getZ() + 7;
        final double camY = groundY(level, camX, camZ);
        teleportViewer(
                viewer,
                level,
                new Vec3(camX + 0.5D, camY, camZ + 0.5D),
                new Vec3(
                        origin.getX() + 6.0D,
                        groundY(level, origin.getX() + 6, origin.getZ()) + 1.2D,
                        origin.getZ() - 0.5D));
        return viewer.getId();
    }

    private static void captureArrowStreamPair(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int viewerId,
            final BlockPos origin,
            final Path outputDir) {
        final int[] actorIds =
                server.computeOnServer(
                        current -> {
                            final ServerLevel level = current.overworld();
                            final GameRules rules = level.getGameRules();
                            rules.set(ModGameRules.instantShoot, true, current);
                            rules.set(ModGameRules.disableIframes, true, current);
                            rules.set(ModGameRules.disableAttackCooldown, false, current);
                            clearNearbyMobs(level, origin);

                            final double archer1X = origin.getX() - 0.2D;
                            final double archer1Z = origin.getZ() + 0.4D;
                            final double archer2X = origin.getX() + 0.9D;
                            final double archer2Z = origin.getZ() - 1.1D;
                            final double targetX = origin.getX() + 11.4D;
                            final double targetZ = origin.getZ() - 0.2D;

                            final Vec3 archer1Pos =
                                    new Vec3(
                                            archer1X,
                                            groundY(
                                                    level,
                                                    (int) Math.floor(archer1X),
                                                    (int) Math.floor(archer1Z)),
                                            archer1Z);
                            final Vec3 archer2Pos =
                                    new Vec3(
                                            archer2X,
                                            groundY(
                                                    level,
                                                    (int) Math.floor(archer2X),
                                                    (int) Math.floor(archer2Z)),
                                            archer2Z);
                            final Vec3 targetPos =
                                    new Vec3(
                                            targetX,
                                            groundY(
                                                    level,
                                                    (int) Math.floor(targetX),
                                                    (int) Math.floor(targetZ)),
                                            targetZ);

                            final ServerPlayer archer1 =
                                    spawnActor(current, ARCHER_ONE_UUID, "Kai", archer1Pos);
                            equipArmor(
                                    archer1,
                                    new ItemStack(Items.IRON_HELMET),
                                    new ItemStack(Items.DIAMOND_CHESTPLATE),
                                    new ItemStack(Items.IRON_LEGGINGS),
                                    new ItemStack(Items.IRON_BOOTS));
                            archer1.setItemInHand(
                                    InteractionHand.MAIN_HAND,
                                    enchanted(current, Items.BOW, Enchantments.UNBREAKING, 3));
                            archer1.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));

                            final ServerPlayer archer2 =
                                    spawnActor(current, ARCHER_TWO_UUID, "Noor", archer2Pos);
                            equipArmor(
                                    archer2,
                                    new ItemStack(Items.CHAINMAIL_HELMET),
                                    new ItemStack(Items.IRON_CHESTPLATE),
                                    new ItemStack(Items.IRON_LEGGINGS),
                                    new ItemStack(Items.DIAMOND_BOOTS));
                            archer2.setItemInHand(
                                    InteractionHand.MAIN_HAND,
                                    enchanted(current, Items.BOW, Enchantments.UNBREAKING, 3));
                            archer2.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));

                            final ServerPlayer target =
                                    spawnActor(current, ARROW_TARGET_UUID, "Ari", targetPos);
                            equipArmor(
                                    target,
                                    ItemStack.EMPTY,
                                    enchanted(
                                            current,
                                            Items.DIAMOND_CHESTPLATE,
                                            Enchantments.PROTECTION,
                                            4),
                                    enchanted(
                                            current,
                                            Items.DIAMOND_LEGGINGS,
                                            Enchantments.PROTECTION,
                                            4),
                                    enchanted(
                                            current,
                                            Items.DIAMOND_BOOTS,
                                            Enchantments.PROTECTION,
                                            4));
                            target.setItemInHand(
                                    InteractionHand.MAIN_HAND,
                                    enchanted(
                                            current,
                                            Items.DIAMOND_SWORD,
                                            Enchantments.SHARPNESS,
                                            3));
                            target.setItemInHand(
                                    InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                            target.addEffect(
                                    new MobEffectInstance(
                                            MobEffects.ABSORPTION, 600, 15, false, false));

                            aimAt(
                                    archer1,
                                    target.getBoundingBox()
                                            .getCenter()
                                            .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D));
                            aimAt(
                                    archer2,
                                    target.getBoundingBox()
                                            .getCenter()
                                            .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D));
                            aimAt(target, archer1.getEyePosition());

                            archer1.startUsingItem(InteractionHand.MAIN_HAND);
                            archer2.startUsingItem(InteractionHand.MAIN_HAND);

                            final ServerPlayer viewer = player(current, viewerId);
                            viewer.setHealth(viewer.getMaxHealth());
                            final int camX = origin.getX() + 6;
                            final int camZ = origin.getZ() + 7;
                            final double camY = groundY(level, camX, camZ);
                            final Vec3 lookCenter =
                                    new Vec3(
                                            origin.getX() + 5.8D,
                                            (archer1Pos.y + targetPos.y) * 0.5D + 1.45D,
                                            origin.getZ() - 0.3D);
                            teleportViewer(
                                    viewer,
                                    level,
                                    new Vec3(camX + 0.5D, camY + 0.35D, camZ + 0.5D),
                                    lookCenter);
                            return new int[] {archer1.getId(), archer2.getId(), target.getId()};
                        });

        context.waitTicks(2);
        server.runOnServer(
                current -> {
                    final ServerPlayer viewer = player(current, viewerId);
                    for (final int id : actorIds) {
                        broadcastEquipment(current.overworld(), viewer, player(current, id));
                    }
                });
        waitForChunksRendered(context);

        final float initialEffectiveHealth =
                server.computeOnServer(current -> effectiveHealth(player(current, actorIds[2])));

        // Fire rapid full-power arrows across 3 consecutive ticks so 6 arrows queue tightly
        // mid-air across the sunlit clearing just before the lead arrows reach the target.
        for (int volley = 0; volley < 3; volley++) {
            server.runOnServer(
                    current -> {
                        final ServerPlayer archer1 = player(current, actorIds[0]);
                        final ServerPlayer archer2 = player(current, actorIds[1]);
                        final ServerPlayer target = player(current, actorIds[2]);
                        final Vec3 aimPoint =
                                target.getBoundingBox()
                                        .getCenter()
                                        .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D);
                        fireInstantArrow(archer1, aimPoint);
                        fireInstantArrow(archer2, aimPoint);
                    });
            context.waitTicks(1);
        }

        final int[] beforeState =
                server.computeOnServer(
                        current -> {
                            final ServerPlayer target = player(current, actorIds[2]);
                            return new int[] {target.hurtTime, target.getArrowCount()};
                        });
        if (beforeState[0] != 0 || beforeState[1] != 0) {
            throw new AssertionError(
                    "Expected before-shot target to be unhurt before arrows arrive; hurtTime="
                            + beforeState[0]
                            + ", stuckArrows="
                            + beforeState[1]);
        }

        takeCleanScreenshot(context, outputDir, "01-arrow-stream-before");

        for (int tick = 0; tick < 6; tick++) {
            final int step = tick;
            server.runOnServer(
                    current -> {
                        final ServerPlayer archer1 = player(current, actorIds[0]);
                        final ServerPlayer archer2 = player(current, actorIds[1]);
                        final ServerPlayer target = player(current, actorIds[2]);
                        final Vec3 aimPoint =
                                target.getBoundingBox()
                                        .getCenter()
                                        .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D);
                        if (step < 4) {
                            fireInstantArrow(archer1, aimPoint);
                            fireInstantArrow(archer2, aimPoint);
                        }
                        if (target.hurtTime > 0) {
                            nudgeKnockback(target, new Vec3(0.16D, step == 4 ? 0.22D : 0.0D, 0.0D));
                        }
                    });
            context.waitTicks(1);
        }

        final float[] afterStats =
                server.computeOnServer(
                        current -> {
                            final ServerPlayer target = player(current, actorIds[2]);
                            return new float[] {
                                initialEffectiveHealth - effectiveHealth(target),
                                target.getArrowCount(),
                                target.hurtTime,
                                target.isAlive() ? 1.0F : 0.0F
                            };
                        });
        if (afterStats[0] < 12.0F || afterStats[1] < 3.0F || afterStats[3] < 0.5F) {
            throw new AssertionError(
                    "Expected rapid arrow stream to land multiple consecutive hits on living target; damage="
                            + afterStats[0]
                            + ", stuckArrows="
                            + afterStats[1]
                            + ", hurtTime="
                            + afterStats[2]
                            + ", alive="
                            + afterStats[3]);
        }

        takeCleanScreenshot(context, outputDir, "02-arrow-stream-after");

        server.runOnServer(
                current -> {
                    for (final int id : actorIds) {
                        removeActor(current, id);
                    }
                    discardLooseEntities(current.overworld(), origin);
                });
        context.waitTicks(4);
    }

    private static void captureMeleeComboPair(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int viewerId,
            final BlockPos origin,
            final Path outputDir) {
        final int[] actorIds =
                server.computeOnServer(
                        current -> {
                            final ServerLevel level = current.overworld();
                            final GameRules rules = level.getGameRules();
                            rules.set(ModGameRules.disableIframes, true, current);
                            rules.set(ModGameRules.disableAttackCooldown, true, current);
                            rules.set(ModGameRules.instantShoot, false, current);
                            clearNearbyMobs(level, origin);

                            final double attackerX = origin.getX() + 4.2D;
                            final double attackerZ = origin.getZ() + 0.1D;
                            final double targetX = origin.getX() + 7.0D;
                            final double targetZ = origin.getZ() - 0.2D;

                            final double attackerGroundY =
                                    groundY(
                                            level,
                                            (int) Math.floor(attackerX),
                                            (int) Math.floor(attackerZ));
                            final double targetGroundY =
                                    groundY(
                                            level,
                                            (int) Math.floor(targetX),
                                            (int) Math.floor(targetZ));

                            // Place attacker mid-leap closing in for the opening strike.
                            final ServerPlayer attacker =
                                    spawnActor(
                                            current,
                                            MELEE_ATTACKER_UUID,
                                            "Kai",
                                            new Vec3(
                                                    attackerX, attackerGroundY + 0.55D, attackerZ));
                            equipArmor(
                                    attacker,
                                    new ItemStack(Items.DIAMOND_HELMET),
                                    new ItemStack(Items.DIAMOND_CHESTPLATE),
                                    new ItemStack(Items.DIAMOND_LEGGINGS),
                                    new ItemStack(Items.DIAMOND_BOOTS));
                            attacker.setItemInHand(
                                    InteractionHand.MAIN_HAND,
                                    enchanted(
                                            current,
                                            Items.DIAMOND_SWORD,
                                            Enchantments.SHARPNESS,
                                            5));
                            attacker.setItemInHand(
                                    InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                            attacker.setOnGround(false);

                            final ServerPlayer target =
                                    spawnActor(
                                            current,
                                            MELEE_TARGET_UUID,
                                            "Ari",
                                            new Vec3(targetX, targetGroundY, targetZ));
                            equipArmor(
                                    target,
                                    ItemStack.EMPTY,
                                    new ItemStack(Items.IRON_CHESTPLATE),
                                    new ItemStack(Items.IRON_LEGGINGS),
                                    new ItemStack(Items.IRON_BOOTS));
                            target.setItemInHand(
                                    InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
                            target.setItemInHand(
                                    InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                            final AttributeInstance maxHealth =
                                    target.getAttribute(Attributes.MAX_HEALTH);
                            if (maxHealth != null) {
                                maxHealth.setBaseValue(60.0D);
                            }
                            target.setHealth(60.0F);

                            aimAt(attacker, target.getBoundingBox().getCenter());
                            aimAt(target, attacker.getEyePosition());

                            final ServerPlayer viewer = player(current, viewerId);
                            viewer.setHealth(viewer.getMaxHealth());
                            final double camX = origin.getX() + 5.7D;
                            final double camZ = origin.getZ() + 4.4D;
                            final double camY =
                                    groundY(level, (int) Math.floor(camX), (int) Math.floor(camZ));
                            final Vec3 lookCenter =
                                    new Vec3(
                                            origin.getX() + 5.7D,
                                            targetGroundY + 1.30D,
                                            origin.getZ() - 0.1D);
                            teleportViewer(
                                    viewer, level, new Vec3(camX, camY + 0.25D, camZ), lookCenter);
                            return new int[] {attacker.getId(), target.getId()};
                        });

        context.waitTicks(2);
        server.runOnServer(
                current -> {
                    final ServerPlayer viewer = player(current, viewerId);
                    for (final int id : actorIds) {
                        broadcastEquipment(current.overworld(), viewer, player(current, id));
                    }
                });
        waitForChunksRendered(context);
        takeCleanScreenshot(context, outputDir, "03-melee-combo-before");

        final float initialEffectiveHealth =
                server.computeOnServer(current -> effectiveHealth(player(current, actorIds[1])));

        // Land three grounded Sharpness V sweep hits followed by a falling crit strike in 5 ticks
        // so sweep arcs, crit stars, enchanted sparks, damage hearts and red hurt flash appear
        // together from AcceleratedDamage hits.
        int hitsLanded = 0;
        float previousHealth = initialEffectiveHealth;
        for (int hit = 0; hit < 4; hit++) {
            final int hitIndex = hit;
            final float healthAfterHit =
                    server.computeOnServer(
                            current -> {
                                final ServerLevel level = current.overworld();
                                final ServerPlayer attacker = player(current, actorIds[0]);
                                final ServerPlayer target = player(current, actorIds[1]);
                                final boolean critHit = hitIndex == 3;
                                final double lungeX = target.getX() - 2.15D;
                                final double lungeZ = target.getZ() + 0.15D;
                                final double lungeGroundY =
                                        groundY(level, Mth.floor(lungeX), Mth.floor(lungeZ));
                                final double lungeY = critHit ? lungeGroundY + 0.45D : lungeGroundY;
                                attacker.teleportTo(
                                        level,
                                        lungeX,
                                        lungeY,
                                        lungeZ,
                                        Set.of(),
                                        attacker.getYRot(),
                                        attacker.getXRot(),
                                        false);
                                attacker.setOnGround(!critHit);
                                attacker.setSprinting(false);
                                attacker.fallDistance = critHit ? 1.0D : 0.0D;
                                aimAt(attacker, target.getBoundingBox().getCenter());
                                attacker.swing(
                                        InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                                attacker.attack(target);
                                if (hitIndex >= 2) {
                                    nudgeKnockback(
                                            target,
                                            new Vec3(0.42D, critHit ? 0.38D : 0.10D, -0.06D));
                                }
                                return effectiveHealth(target);
                            });
            if (healthAfterHit < previousHealth) {
                hitsLanded++;
            }
            previousHealth = healthAfterHit;
            context.waitTicks(hit < 2 ? 2 : 1);
        }

        final float totalDamage = initialEffectiveHealth - previousHealth;
        if (hitsLanded < 3 || totalDamage < 12.0F) {
            throw new AssertionError(
                    "Expected rapid melee combo to deal at least 3 consecutive hits; hits="
                            + hitsLanded
                            + ", damage="
                            + totalDamage);
        }

        takeCleanScreenshot(context, outputDir, "04-melee-combo-after");

        server.runOnServer(
                current -> {
                    for (final int id : actorIds) {
                        removeActor(current, id);
                    }
                    discardLooseEntities(current.overworld(), origin);
                });
    }

    private static void fireInstantArrow(final ServerPlayer archer, final Vec3 aimPoint) {
        aimAt(archer, aimPoint);
        archer.startUsingItem(InteractionHand.MAIN_HAND);
        archer.releaseUsingItem();
        archer.startUsingItem(InteractionHand.MAIN_HAND);
    }

    private static void takeCleanScreenshot(
            final ClientGameTestContext context, final Path outputDir, final String name) {
        context.runOnClient(
                client -> {
                    client.gui.hud.getChat().clearMessages(true);
                    client.gui.toastManager().clear();
                    InputOverlay.setEnabled(false);
                });
        final int[] windowSize =
                context.computeOnClient(
                        client ->
                                new int[] {
                                    client.getWindow().getWidth(), client.getWindow().getHeight()
                                });
        final TestScreenshotOptions options =
                TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(outputDir);
        if (windowSize[0] != IMAGE_WIDTH || windowSize[1] != IMAGE_HEIGHT) {
            options.withSize(IMAGE_WIDTH, IMAGE_HEIGHT);
        }
        context.takeScreenshot(options);
    }

    private static void waitForChunksRendered(final ClientGameTestContext context) {
        ClientGameTestWaits.waitForChunkWindow(
                context, RENDER_CHUNK_WINDOW_RADIUS, CHUNK_WINDOW_TIMEOUT_TICKS);
        ClientGameTestWaits.waitForRenderSettled(
                context, RENDER_SETTLED_IDLE_TICKS, RENDER_SETTLED_TIMEOUT_TICKS);
    }

    private static ServerPlayer spawnActor(
            final MinecraftServer server, final UUID uuid, final String name, final Vec3 position) {
        final ServerLevel level = server.overworld();
        final CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(uuid, name), false);
        final ServerPlayer actor =
                new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, actor, cookie);
        actor.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        actor.setGameMode(GameType.SURVIVAL);
        actor.teleportTo(level, position.x, position.y, position.z, Set.of(), 0.0F, 0.0F, false);
        actor.setHealth(actor.getMaxHealth());
        actor.setCustomNameVisible(false);

        final Scoreboard scoreboard = server.getScoreboard();
        final PlayerTeam team = scoreboard.getPlayerTeam(GALLERY_TEAM);
        if (team != null) {
            scoreboard.addPlayerToTeam(actor.getScoreboardName(), team);
        }
        return actor;
    }

    private static void broadcastEquipment(
            final ServerLevel level, final ServerPlayer viewer, final ServerPlayer actor) {
        final List<Pair<EquipmentSlot, ItemStack>> slots = new ArrayList<>();
        for (final EquipmentSlot slot : EquipmentSlot.VALUES) {
            slots.add(Pair.of(slot, actor.getItemBySlot(slot).copy()));
        }
        final ClientboundSetEquipmentPacket packet =
                new ClientboundSetEquipmentPacket(actor.getId(), slots);
        level.getChunkSource().sendToTrackingPlayers(actor, packet);
        viewer.connection.send(packet);
    }

    private static void removeActor(final MinecraftServer server, final int entityId) {
        final Entity entity = server.overworld().getEntity(entityId);
        if (entity instanceof ServerPlayer actor) {
            server.getPlayerList().remove(actor);
        } else if (entity != null) {
            entity.discard();
        }
    }

    private static void discardLooseEntities(final ServerLevel level, final BlockPos origin) {
        final AABB box = new AABB(origin).inflate(32.0D, 16.0D, 32.0D);
        for (final AbstractArrow arrow : level.getEntitiesOfClass(AbstractArrow.class, box)) {
            arrow.discard();
        }
        for (final ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            item.discard();
        }
    }

    private static void equipArmor(
            final ServerPlayer player,
            final ItemStack head,
            final ItemStack chest,
            final ItemStack legs,
            final ItemStack feet) {
        player.setItemSlot(EquipmentSlot.HEAD, head);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.FEET, feet);
    }

    private static ItemStack enchanted(
            final MinecraftServer server,
            final net.minecraft.world.item.Item item,
            final ResourceKey<Enchantment> enchantmentKey,
            final int level) {
        final ItemStack stack = new ItemStack(item);
        final Registry<Enchantment> registry =
                server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        stack.enchant(registry.getOrThrow(enchantmentKey), level);
        return stack;
    }

    private static void aimAt(final ServerPlayer actor, final Vec3 targetPoint) {
        actor.lookAt(EntityAnchorArgument.Anchor.EYES, targetPoint);
        actor.setYHeadRot(actor.getYRot());
        actor.setYBodyRot(actor.getYRot());
    }

    private static void teleportViewer(
            final ServerPlayer viewer,
            final ServerLevel level,
            final Vec3 position,
            final Vec3 lookTarget) {
        final Vec3 eyePos = position.add(0.0D, viewer.getEyeHeight(), 0.0D);
        final Vec3 delta = lookTarget.subtract(eyePos);
        final double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        final float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
        final float pitch = (float) (-Math.toDegrees(Math.atan2(delta.y, horizontal)));
        viewer.resetFallDistance();
        viewer.setDeltaMovement(Vec3.ZERO);
        viewer.teleportTo(level, position.x, position.y, position.z, Set.of(), yaw, pitch, false);
        viewer.resetFallDistance();
    }

    // Player movement is client-authoritative (Player.java:1141-1145 restores server deltaMovement
    // after queuing ClientboundSetEntityMotionPacket), so headless EmbeddedChannel actors never
    // send movement packets and need explicit displacement to show knockback on screen.
    private static void nudgeKnockback(final ServerPlayer target, final Vec3 offset) {
        final double destX = target.getX() + offset.x;
        final double destZ = target.getZ() + offset.z;
        final double destGroundY = groundY(target.level(), Mth.floor(destX), Mth.floor(destZ));
        final double destY = Math.max(target.getY() + offset.y, destGroundY);
        target.teleportTo(
                target.level(),
                destX,
                destY,
                destZ,
                Set.of(),
                target.getYRot(),
                target.getXRot(),
                false);
        target.setOnGround(destY <= destGroundY);
    }

    private static float effectiveHealth(final ServerPlayer player) {
        return player.getHealth() + player.getAbsorptionAmount();
    }

    private static int groundY(final ServerLevel level, final int x, final int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static ServerPlayer player(final MinecraftServer server, final int entityId) {
        final Entity entity = server.overworld().getEntity(entityId);
        if (!(entity instanceof ServerPlayer serverPlayer)) {
            throw new AssertionError("Expected gallery player entity " + entityId);
        }
        return serverPlayer;
    }
}

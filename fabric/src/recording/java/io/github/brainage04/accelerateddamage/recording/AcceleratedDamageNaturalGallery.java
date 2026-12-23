package io.github.brainage04.accelerateddamage.recording;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.datafixers.util.Pair;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.InputOverlay;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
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

/// Captures four 1920x1080 natural-Overworld 1v1 before/after gallery screenshots with real Mojang
/// player skins and distinct natural biomes: a spectator arrow-stream pair in plains/meadow and a
/// first-person melee-combo pair in a desert biome.
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class AcceleratedDamageNaturalGallery implements FabricClientGameTest {
    private static final String OUTPUT_DIR_PROPERTY = "accelerateddamage.gallery.outputDir";
    private static final String NATURAL_WORLD_SEED = System.getProperty("gallery.seed");
    private static final int IMAGE_WIDTH = 1920;
    private static final int IMAGE_HEIGHT = 1080;
    private static final int CLEAR_WEATHER_TICKS = 100_000;
    private static final int ARROW_BIOME_SEARCH_RADIUS = 1600;
    private static final int MELEE_BIOME_SEARCH_RADIUS = 6400;
    private static final int GALLERY_DISTANCE_CHUNKS = 32;
    private static final int CLEARING_SCAN_RADIUS =
            SectionPos.sectionToBlockCoord(GALLERY_DISTANCE_CHUNKS / 2);
    private static final int CLEARING_SCAN_STEP = 6;
    private static final int MAX_LANE_HEIGHT_DELTA = 1;
    private static final int GALLERY_SIMULATION_DISTANCE_CHUNKS = 8;
    private static final int RENDER_CHUNK_WINDOW_RADIUS = 10;
    private static final int CHUNK_WINDOW_TIMEOUT_TICKS = 400;
    private static final int RENDER_SETTLED_IDLE_TICKS = 10;
    private static final int RENDER_SETTLED_TIMEOUT_TICKS = 200;
    private static final int SKIN_LOAD_TIMEOUT_TICKS = 240;
    private static final String GALLERY_TEAM = "natural_gallery";
    private static final double ARROW_GRAVITY_AIM_LIFT = 0.42D;
    private static final int BARRAGE_ARROWS_PER_TICK = 12;
    private static final int BARRAGE_NEAR_ARROWS = 8;
    private static final int BARRAGE_TICKS = 3;
    private static final int MIN_NATURAL_EMBEDDED_ARROWS = 4;
    private static final int EMBEDDED_ARROW_TARGET_COUNT = 24;
    private static final int MIN_BARRAGE_IN_FLIGHT_ARROWS = 24;
    private static final double MIN_IN_FLIGHT_SPEED_SQR = 1.0E-4D;
    private static final float MIN_ARROW_AFTER_DAMAGE = 20.0F;
    private static final int MIN_MELEE_AFTER_HITS = 6;
    private static final float MIN_MELEE_AFTER_DAMAGE = 24.0F;
    private static final int MELEE_BURST_TICKS = 3;
    private static final int MELEE_HITS_PER_TICK = 2;
    private static final double MELEE_CENTER_X_OFFSET = 6.0D;
    private static final double MELEE_VIEWER_Z_OFFSET = 2.9D;
    private static final double MELEE_OPPONENT_Z_OFFSET = -0.1D;
    private static final int MELEE_FLAT_MIN_DX = 4;
    private static final int MELEE_FLAT_MAX_DX = 8;
    private static final int MELEE_FLAT_MIN_DZ = -1;
    private static final int MELEE_FADEOUT_WAIT_TICKS = 16;
    private static final double MELEE_RECOIL_Z = -0.14D;
    private static final double MELEE_LIFT_INITIAL_Y = 0.10D;
    private static final double MELEE_LIFT_FOLLOWUP_Y = 0.16D;
    private static final float MELEE_FINAL_OPPONENT_PITCH = -22.0F;
    private static final double MAX_COMBAT_AIM_ERROR_DEGREES = 1.0D;
    private static final int MIN_DESERT_SAND_BLOCKS = 60;
    private static final int SLOT_SWORD = 0;
    private static final int SLOT_AXE = 1;
    private static final int SLOT_SHOVEL = 2;
    private static final int SLOT_PICKAXE = 3;
    private static final int SLOT_FOOD = 4;
    private static final int SLOT_GOLDEN_APPLE = 5;
    private static final int SLOT_LAVA = 6;
    private static final int SLOT_BLOCKS = 7;
    private static final int SLOT_WATER = 8;
    private static final int SLOT_ARROWS = 9;
    private static final int MELEE_SWORD_SHARPNESS = 4;
    private static final int MELEE_SWORD_UNBREAKING = 3;
    private static final int MELEE_SWORD_DAMAGE = 64;
    private static final int MELEE_AXE_DAMAGE = 41;
    private static final int MELEE_SHOVEL_DAMAGE = 23;
    private static final int MELEE_PICKAXE_DAMAGE = 92;
    private static final int MELEE_BEEF_COUNT = 24;
    private static final int MELEE_GAPPLE_COUNT = 4;
    private static final int MELEE_SANDSTONE_COUNT = 48;
    private static final int MELEE_ARROW_COUNT = 32;
    private static final float MELEE_VIEWER_HEALTH = 18.0F;
    private static final int MELEE_VIEWER_FOOD = 18;
    private static final int MELEE_VIEWER_XP_LEVEL = 22;
    private static final float MELEE_VIEWER_XP_PROGRESS = 0.58F;
    private static final double[][] MELEE_BURST_EARLY_SWEEP_OFFSETS = {
        {-0.95D, 0.35D, 0.45D},
        {0.00D, 0.72D, 0.45D},
        {0.95D, 0.35D, 0.45D}
    };
    private static final double[][] MELEE_BURST_LATE_SWEEP_OFFSETS = {
        {-0.65D, 0.05D, 0.55D},
        {0.00D, 0.25D, 0.55D},
        {0.65D, 0.05D, 0.55D}
    };
    private static final int MELEE_BURST_ENCHANTED_COUNT = 56;
    private static final int MELEE_BURST_CRIT_COUNT = 48;
    private static final int MELEE_BURST_HEART_COUNT = 18;
    private static final double MELEE_BURST_SPARK_Y_OFFSET = 0.10D;
    private static final double MELEE_BURST_HEART_Y_OFFSET = 0.20D;
    private static final double MELEE_BURST_SPARK_SPREAD_X = 0.65D;
    private static final double MELEE_BURST_SPARK_SPREAD_Y = 0.60D;
    private static final double MELEE_BURST_SPARK_SPREAD_Z = 0.45D;
    private static final double MELEE_BURST_ENCHANTED_SPEED = 0.20D;
    private static final double MELEE_BURST_CRIT_SPEED = 0.18D;
    private static final double MELEE_BURST_HEART_SPREAD_X = 0.50D;
    private static final double MELEE_BURST_HEART_SPREAD_Y = 0.40D;
    private static final double MELEE_BURST_HEART_SPREAD_Z = 0.35D;
    private static final double MELEE_BURST_HEART_SPEED = 0.12D;
    private static final double ACTOR_TANK_MAX_HEALTH = 200.0D;
    private static final double MELEE_ACTOR_MAX_HEALTH = 120.0D;

    private static final GalleryPlayerProfile ARROW_LEFT_PROFILE =
            new GalleryPlayerProfile(
                    UUID.fromString("bfc42df4-5025-483f-8601-5ed1206d5f9b"),
                    "Brainage",
                    "ewogICJ0aW1lc3RhbXAiIDogMTc5NzA0NDQwNDk0MywKICAicHJvZmlsZUlkIiA6ICJiZmM0"
                            + "MmRmNDUwMjU0ODNmODYwMTVlZDEyMDZkNWY5YiIsCiAgInByb2ZpbGVOYW1lIiA6"
                            + "ICJCcmFpbmFnZSIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRl"
                            + "eHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDov"
                            + "L3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS84OWU2ZDliYWFmNzFmMDMx"
                            + "NmJmODRmNWFhZDUyNWRmNTY1NjE5ODBjZWFjMGVhNzZlMDRlMTk0NmM1MzBiMTcz"
                            + "IgogICAgfQogIH0KfQ==",
                    "ubdcIPyxxa9vkvmorekcKkN50Y89phsiPuFJo6SmUsdERk7UDeQYw5RHP9GziPq97usVC0bL"
                            + "r+soDkahrT112hDNfUaZJMxsfAvbGpKLTl4xXZPadwYW0F/Fy+3sjn+L4GA1LvOA"
                            + "UMxaPzsNzdLBm5ZZNPoZjPCaBYje7FcdhwCfyFuUPY+z3lLTiqBR8Blu7N/p43qC"
                            + "7Qm76UEXVGwA35jo9h7jA5WZR/QWKDP904NVtw6g0eKr6TZG7nEPGK7/m1APfiWq"
                            + "G/F4JAnBiRhEmiXG/VCzEFHIwgv1067YS5B5dE5ZLbUHVj740t0H78YE+mI1WfVV"
                            + "nRJT2x6u7fZx0m7R8KGhYG9YEPEqPKW3o2oR+3cv618KsmCl/aQbPKp0oWqoaRyx"
                            + "4LIguKvscnA1jCTKajOz5VH6xEddrlnmRlwHJ4YDMqVvlJpdkp0MiPeIcfDUukDC"
                            + "yqnouLVfRtsbZ5Ca1Le/PPoH9WXgvfZGDCdOEiwkup8fcpt3eFs8bQmj09OMXQIC"
                            + "VBvY72yC5ij2ip5XHJQT1AF2Gs5h2c/eL8G5Ad7iJrOZMW4kdgHn4Z2JsW1S29c8"
                            + "H+ACB/fUDwxgaZ6TObHoRQrTe1zv1jZCh6VOKUeG5Ib8XKOedG2wIFN1cBAtShFf"
                            + "M3b/R5xKDxY0rLAb5nd7H60MkiZlsCgA/+U=");

    private static final GalleryPlayerProfile ARROW_RIGHT_PROFILE =
            new GalleryPlayerProfile(
                    UUID.fromString("f2a5b2fc-8351-4104-9849-c3143992f779"),
                    "d3rLord3",
                    "ewogICJ0aW1lc3RhbXAiIDogMTc5NzA0NDQwODYwNiwKICAicHJvZmlsZUlkIiA6ICJmMmE1"
                            + "YjJmYzgzNTE0MTA0OTg0OWMzMTQzOTkyZjc3OSIsCiAgInByb2ZpbGVOYW1lIiA6"
                            + "ICJkM3JMb3JkMyIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRl"
                            + "eHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDov"
                            + "L3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS9iMDFiYTk1NWY3ZDdlMTNl"
                            + "YjJjYzdjOTQzMDE1YmU2ZDg1ZjhmNDllZTdkYjU1NTRlZTUzZjJkMTQ1YzIyMDBj"
                            + "IgogICAgfQogIH0KfQ==",
                    "vVfQCW7uYBKVOSNr+zCu6bdW3LRoviwsN07W2ALesqX2ySe4mStAMzgESnkFHF0o/IVQwWxm"
                            + "MD1ueqNdndJC4p2SPAIaxD1E45fdYtxGxGrtI/Io2cY+GoC67faDDwTHREr130S8"
                            + "gWPr47kvNjfdL6s1jD2GvVmVivvQiO1CnQ12LsOik9jIsGdN1uY5P3D9tf29LcGF"
                            + "Znjr2B+geYU43WOTReHfYzZLpFfQLaNyUUUpyafAO31vRxLg6laxwKiP/0jE829t"
                            + "MBP5cqKeJWOh7grZ3LoqC5AIh9CgvmCrS+bOFs2SIlFM7HIGcB1gAQWx0MNFj7Jk"
                            + "xQCeqH4eExt6auMostNzb2NfERHskCtR3x5szikJN6fjzDrlxy9v3FchVqP5qm2o"
                            + "4L6MDGoghnXI/W+5gq+aI0N9z6WHerZW6duUI1X1Pa3JIxBs59fdh0Dp1e0QBQ9r"
                            + "69JNyIixMWOQzO+LJOq9ezm8DlZcvpzbHMifStpiVCh3RWiZmEvBCfTwv+sUUm6W"
                            + "BhYoUZMU6pYHzxkzPBN+Hs4QVoykYtnOX5iFUTNrg+1sStmNApTaJgToZwz56/1H"
                            + "w0L7eoFOTyAGqcP3g/8edKdGrKY3jjl/znWKNyWPhuEH40W3v0Oqa6BjwgPl9Jzx"
                            + "GtycMT10HgpLdff9yA4P2OQHiHof9oNldmU=");

    private static final GalleryPlayerProfile MELEE_OPPONENT_PROFILE =
            new GalleryPlayerProfile(
                    UUID.fromString("6e59967e-93e2-4e70-a5ec-ec23af86088e"),
                    "NineTailDemonFox",
                    "ewogICJ0aW1lc3RhbXAiIDogMTc5NzA0NDQxOTkwNCwKICAicHJvZmlsZUlkIiA6ICI2ZTU5"
                            + "OTY3ZTkzZTI0ZTcwYTVlY2VjMjNhZjg2MDg4ZSIsCiAgInByb2ZpbGVOYW1lIiA6"
                            + "ICJOaW5lVGFpbERlbW9uRm94IiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1"
                            + "ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6"
                            + "ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzMzMmY4ODUy"
                            + "ZjhiZmMxNGJiNzcxNGNiYzU0ZGMxOWZhNjU2NzFkMDQxNjIxYzZiZDYxMzBmMGQx"
                            + "MWQ3M2Q1ZDMiLAogICAgICAibWV0YWRhdGEiIDogewogICAgICAgICJtb2RlbCIg"
                            + "OiAic2xpbSIKICAgICAgfQogICAgfQogIH0KfQ==",
                    "sByWjHDobjYYzs7MZx9rhX5+H0IJVrYiYm/uzionJEwqOGkZSQQHybKNoq6cpLxP2KXd3U9M"
                            + "oow3WjQwmDm6It+OllMyJuElAEa+SZBmnNT3bXa6k0yuXzBAo43IRHVDuLhzthzU"
                            + "Ljng/+kcpV3QlZEotQLwnXV6ComgUmlXNG3a2fzrIAFS9K2CwxILlWKtZplIUq2i"
                            + "qbXZBx1ftXUZBdBJRiA3JPa9tvn6M+shkBULnrHTd+g+h+aYb3kND3hP8VqM4nKK"
                            + "b7qrj4ru80EzZo+7b3fwJhXH4lTcoomosglIgnPKqzIlkRJurTN8NnEg+e20KTKv"
                            + "jnWe/g/Ba7kubAVl8UKz+TGTCGHv+IAJ17yL6tPEQuohunj++Iwj5vADfyq5aQBc"
                            + "x0DTENUHfueRl02CuirrByPZsdhcELoLa91owu53bGYdd8waavVArsYI+Ne5LgDT"
                            + "+MnaKa+yCBim3aIIi9hSpCz9JkZEyibNtq6pHhe4rNUzRmPPgwrrtE5CT+8miLph"
                            + "4uaKzarY+3ZWNEdul36b0zMF0e7rrHoHYPZBME3FeKDDTBVEuvIQf99zVZdQ3F9o"
                            + "f9A+39PeCqsPCWnFMTSXQY+jS78ve+1fvfYzT/TWFbXI/Mm6qdJRJvPGMHSRlf01"
                            + "bmDVUq1j1XTtG1A/U1MLmJAXhJgfryn9laI=");

    private record GalleryPlayerProfile(
            UUID uuid, String name, String texturesValue, String texturesSignature) {
        GameProfile toGameProfile() {
            final Property texturesProperty =
                    new Property("textures", this.texturesValue, this.texturesSignature);
            final PropertyMap properties =
                    new PropertyMap(ImmutableMultimap.of("textures", texturesProperty));
            return new GameProfile(this.uuid, this.name, properties);
        }
    }

    private record GalleryLocations(BlockPos arrowOrigin, BlockPos meleeOrigin) {}

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (NATURAL_WORLD_SEED == null || NATURAL_WORLD_SEED.isBlank()) {
            throw new IllegalStateException(
                    "Missing gallery.seed: run with MMC gallery.init.gradle");
        }
        final Path outputDir = resolveOutputDir();
        ensureEulaAccepted();
        final Properties serverProperties = naturalServerProperties();

        context.runOnClient(
                client -> {
                    InputOverlay.setEnabled(false);
                    // film-setting: the picture shows the landscape this far
                    client.options.renderDistance().set(GALLERY_DISTANCE_CHUNKS);
                    // film-setting: the sky is part of the picture
                    client.options.cloudStatus().set(CloudStatus.FANCY);
                    // film-setting: the picture shows every particle
                    client.options.particles().set(ParticleStatus.ALL);
                    // film-setting: the picture has its own interface size
                    client.options.guiScale().set(3);
                    // film-setting: the picture uses this field of view
                    client.options.fov().set(70);
                });

        // Disable TestWorldBuilder's consistent-settings preset (which forces Superflat) so the
        // server creates a naturally generated normal Overworld.
        try (TestDedicatedServerContext server =
                context.worldBuilder()
                        .setUseConsistentSettings(false)
                        .adjustSettings(ui -> ui.setSeed(NATURAL_WORLD_SEED))
                        .createServer(serverProperties)) {
            final GalleryLocations locations =
                    server.computeOnServer(AcceleratedDamageNaturalGallery::prepareNaturalWorld);
            try {
                ClientGameTestServers.connectToDedicatedServer(
                        context, server, "Accelerated Damage Natural Gallery");
                ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                java.util.ServiceLoader.load(FabricClientGameTest.class).stream()
                        .filter(
                                provider ->
                                        provider.type()
                                                .getName()
                                                .equals(
                                                        "io.github.brainage04.gallery.GalleryTerrain"))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Missing GalleryTerrain: run with MMC gallery.init.gradle"))
                        .get()
                        .runTest(context);

                final int viewerId =
                        server.computeOnServer(
                                current -> setupSpectatorViewer(current, locations.arrowOrigin()));
                context.waitTicks(4);

                captureArrowStreamPair(
                        context, server, viewerId, locations.arrowOrigin(), outputDir);
                captureMeleeComboPair(
                        context, server, viewerId, locations.meleeOrigin(), outputDir);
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
        props.setProperty("view-distance", Integer.toString(GALLERY_DISTANCE_CHUNKS));
        props.setProperty(
                "simulation-distance", Integer.toString(GALLERY_SIMULATION_DISTANCE_CHUNKS));
        props.setProperty("spawn-protection", "0");
        props.setProperty("pvp", "true");
        props.setProperty("difficulty", "normal");
        // Disable the 60 s server watchdog (DedicatedServer.java:263) because software llvmpipe
        // chunk compilation pauses the Fabric client-gametest thread sync across long frames.
        props.setProperty("max-tick-time", "-1");
        return props;
    }

    private static GalleryLocations prepareNaturalWorld(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        if (level.getSeed() != Long.parseLong(NATURAL_WORLD_SEED)) {
            throw new IllegalStateException("Wrong gallery world seed: " + level.getSeed());
        }
        if (level.isFlat()) {
            throw new AssertionError("Expected a naturally generated Overworld, not superflat.");
        }

        final GameRules rules = level.getGameRules();
        rules.set(GameRules.PVP, true, server);
        // film-setting: the pictures keep one time of day
        rules.set(GameRules.ADVANCE_TIME, false, server);
        // film-setting: the pictures keep one weather
        rules.set(GameRules.ADVANCE_WEATHER, false, server);
        rules.set(GameRules.SPAWN_MOBS, false, server);
        rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, false, server);
        rules.set(GameRules.LOCATOR_BAR, false, server);
        AcceleratedDamageConfigManager.config().setDisableIFrames(false);
        AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);
        AcceleratedDamageConfigManager.config().setInstantShoot(false);
        AcceleratedDamageConfigManager.config().setFasterEffectTicking(false);

        // film-setting: the pictures keep one time of day
        server.clockManager()
                .moveToTimeMarker(
                        level.dimensionType().defaultClock().orElseThrow(), ClockTimeMarkers.NOON);
        // film-setting: the pictures keep one weather
        server.setWeatherParameters(CLEAR_WEATHER_TICKS, 0, false, false);

        final Scoreboard scoreboard = server.getScoreboard();
        final PlayerTeam existingTeam = scoreboard.getPlayerTeam(GALLERY_TEAM);
        final PlayerTeam team =
                existingTeam != null ? existingTeam : scoreboard.addPlayerTeam(GALLERY_TEAM);
        team.setNameTagVisibility(Team.Visibility.NEVER);
        team.setAllowFriendlyFire(true);

        final BlockPos arrowOrigin =
                findScenicClearing(
                        level,
                        BlockPos.ZERO,
                        ARROW_BIOME_SEARCH_RADIUS,
                        holder ->
                                holder.is(Biomes.PLAINS)
                                        || holder.is(Biomes.MEADOW)
                                        || holder.is(Biomes.SUNFLOWER_PLAINS),
                        false,
                        "plains, meadow, or sunflower plains");
        final BlockPos meleeOrigin =
                findScenicClearing(
                        level,
                        arrowOrigin,
                        MELEE_BIOME_SEARCH_RADIUS,
                        holder -> holder.is(Biomes.DESERT),
                        true,
                        "desert");

        final Holder<Biome> arrowBiome = level.getBiome(arrowOrigin);
        final Holder<Biome> meleeBiome = level.getBiome(meleeOrigin);
        if (!meleeBiome.is(Biomes.DESERT)) {
            throw new AssertionError(
                    "Melee gallery scene must be in a desert biome, got "
                            + meleeBiome.getRegisteredName());
        }
        if (arrowBiome.equals(meleeBiome)) {
            throw new AssertionError(
                    "Arrow and melee gallery scenes must use distinct natural biomes, both got "
                            + arrowBiome.getRegisteredName());
        }
        final int minSurfaceY = level.getSeaLevel() - 4;
        if (arrowOrigin.getY() < minSurfaceY || meleeOrigin.getY() < minSurfaceY) {
            throw new AssertionError(
                    "Expected sunlit surface clearings above sea level; arrowY="
                            + arrowOrigin.getY()
                            + ", meleeY="
                            + meleeOrigin.getY());
        }

        clearNearbyMobs(level, arrowOrigin);
        clearNearbyMobs(level, meleeOrigin);
        return new GalleryLocations(arrowOrigin, meleeOrigin);
    }

    private static BlockPos findScenicClearing(
            final ServerLevel level,
            final BlockPos searchStart,
            final int searchRadius,
            final Predicate<Holder<Biome>> biomePredicate,
            final boolean desertTheme,
            final String biomeLabel) {
        final Pair<BlockPos, Holder<Biome>> biomeHit =
                level.findClosestBiome3d(biomePredicate, searchStart, searchRadius, 32, 64);
        if (biomeHit == null) {
            throw new AssertionError(
                    "No "
                            + biomeLabel
                            + " biome found within "
                            + searchRadius
                            + " blocks of "
                            + searchStart);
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
                final int score = scoreClearing(level, x, z, biomePredicate, desertTheme);
                if (score > bestScore) {
                    bestScore = score;
                    bestPos = new BlockPos(x, groundY(level, x, z), z);
                }
            }
        }
        if (bestPos == null) {
            throw new AssertionError(
                    "Could not find a natural "
                            + biomeLabel
                            + " clearing with scenic backdrop near "
                            + anchor);
        }
        return bestPos;
    }

    private static int scoreClearing(
            final ServerLevel level,
            final int ox,
            final int oz,
            final Predicate<Holder<Biome>> biomePredicate,
            final boolean desertTheme) {
        final int probeY = level.getSeaLevel();
        if (!biomePredicate.test(level.getBiome(new BlockPos(ox, probeY, oz)))
                || !biomePredicate.test(level.getBiome(new BlockPos(ox + 6, probeY, oz)))
                || !biomePredicate.test(level.getBiome(new BlockPos(ox + 12, probeY, oz)))
                || !biomePredicate.test(level.getBiome(new BlockPos(ox + 6, probeY, oz - 16)))) {
            return Integer.MIN_VALUE;
        }
        final int baseY = groundY(level, ox + 6, oz);
        int minY = baseY;
        int maxY = baseY;
        int centerMinY = baseY;
        int centerMaxY = baseY;
        int themedGroundCount = 0;

        // Combat lane spans dx in [-1..13], dz in [-3..3]. Camera sits south at dz in [4..8]
        // looking north (-Z) so the left player stands at lower X and the right player at higher X.
        for (int dx = -1; dx <= 13; dx++) {
            for (int dz = -3; dz <= 8; dz++) {
                final int x = ox + dx;
                final int z = oz + dz;
                final int surfaceY = groundY(level, x, z);
                final int worldSurfaceY = worldSurfaceY(level, x, z);
                final BlockPos groundPos = new BlockPos(x, surfaceY - 1, z);
                final BlockState ground = level.getBlockState(groundPos);
                final BlockState above = level.getBlockState(new BlockPos(x, surfaceY, z));
                if (!ground.getFluidState().isEmpty()
                        || !above.getFluidState().isEmpty()
                        || ground.is(BlockTags.ICE)) {
                    return Integer.MIN_VALUE;
                }
                if (worldSurfaceY > surfaceY + 3) {
                    return Integer.MIN_VALUE;
                }
                if (desertTheme) {
                    if (ground.is(Blocks.CACTUS) || above.is(Blocks.CACTUS)) {
                        return Integer.MIN_VALUE;
                    }
                    if (ground.is(BlockTags.SAND) || ground.is(Blocks.SANDSTONE)) {
                        themedGroundCount++;
                    }
                } else if (ground.is(Blocks.GRASS_BLOCK)) {
                    themedGroundCount++;
                }
                if (dz <= 3) {
                    minY = Math.min(minY, surfaceY);
                    maxY = Math.max(maxY, surfaceY);
                    if (maxY - minY > MAX_LANE_HEIGHT_DELTA) {
                        return Integer.MIN_VALUE;
                    }
                    if (dx >= MELEE_FLAT_MIN_DX
                            && dx <= MELEE_FLAT_MAX_DX
                            && dz >= MELEE_FLAT_MIN_DZ) {
                        centerMinY = Math.min(centerMinY, surfaceY);
                        centerMaxY = Math.max(centerMaxY, surfaceY);
                    }
                } else if (surfaceY > baseY + 1 || surfaceY < baseY - 3) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        if (desertTheme
                && (themedGroundCount < MIN_DESERT_SAND_BLOCKS || centerMaxY > centerMinY)) {
            return Integer.MIN_VALUE;
        }

        // Keep the near backdrop open so no dirt cliff wall rises directly behind the fighters.
        for (int dx = 0; dx <= 12; dx += 2) {
            for (int dz = -12; dz <= -4; dz += 2) {
                final int nearY = groundY(level, ox + dx, oz + dz);
                if (nearY > baseY + 3) {
                    return Integer.MIN_VALUE;
                }
            }
        }

        int treesInBackdrop = 0;
        int hillsInBackdrop = 0;
        for (int dx = -14; dx <= 26; dx += 2) {
            for (int dz = -42; dz <= -12; dz += 2) {
                final int x = ox + dx;
                final int z = oz + dz;
                final int surfaceY = groundY(level, x, z);
                final int worldSurfaceY = worldSurfaceY(level, x, z);
                if (worldSurfaceY > surfaceY + 3) {
                    final BlockState canopy =
                            level.getBlockState(new BlockPos(x, worldSurfaceY - 1, z));
                    if (canopy.is(BlockTags.LEAVES) || canopy.is(BlockTags.LOGS)) {
                        treesInBackdrop++;
                    }
                }
                if (surfaceY >= baseY + 2 && surfaceY <= baseY + 24) {
                    hillsInBackdrop++;
                }
            }
        }
        final int flatnessBonus = maxY == minY ? 80 : 0;
        return themedGroundCount
                + flatnessBonus
                - (maxY - minY) * 32
                + Math.min(treesInBackdrop, 35) * 6
                + Math.min(hillsInBackdrop, 35) * 3;
    }

    private static void clearNearbyMobs(final ServerLevel level, final BlockPos origin) {
        final AABB box = new AABB(origin).inflate(32.0D, 16.0D, 32.0D);
        for (final Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            mob.discard();
        }
    }

    private static int setupSpectatorViewer(final MinecraftServer server, final BlockPos origin) {
        final ServerLevel level = server.overworld();
        final ServerPlayer viewer = server.getPlayerList().getPlayers().getFirst();
        viewer.setGameMode(GameType.SPECTATOR);
        viewer.removeAllEffects();
        viewer.getInventory().clearContent();
        viewer.resetFallDistance();
        viewer.setDeltaMovement(Vec3.ZERO);

        final int camX = origin.getX() + 6;
        final int camZ = origin.getZ() + 8;
        final double midY = groundY(level, origin.getX() + 6, origin.getZ());
        teleportViewer(
                viewer,
                level,
                new Vec3(camX, midY + 1.85D, camZ + 0.5D),
                new Vec3(origin.getX() + 6.0D, midY + 1.35D, origin.getZ()));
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
                            AcceleratedDamageConfigManager.config().setInstantShoot(false);
                            AcceleratedDamageConfigManager.config().setDisableIFrames(false);
                            AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);
                            clearNearbyMobs(level, origin);

                            final double leftX = origin.getX() + 0.2D;
                            final double leftZ = origin.getZ();
                            final double rightX = origin.getX() + 11.8D;
                            final double rightZ = origin.getZ();

                            final Vec3 leftPos =
                                    new Vec3(
                                            leftX,
                                            groundY(level, Mth.floor(leftX), Mth.floor(leftZ)),
                                            leftZ);
                            final Vec3 rightPos =
                                    new Vec3(
                                            rightX,
                                            groundY(level, Mth.floor(rightX), Mth.floor(rightZ)),
                                            rightZ);

                            final ServerPlayer leftPlayer =
                                    spawnActor(current, ARROW_LEFT_PROFILE, leftPos);
                            equipArmor(
                                    leftPlayer,
                                    ItemStack.EMPTY,
                                    new ItemStack(Items.IRON_CHESTPLATE),
                                    new ItemStack(Items.IRON_LEGGINGS),
                                    new ItemStack(Items.DIAMOND_BOOTS));
                            leftPlayer.setItemInHand(
                                    InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                            leftPlayer.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                            leftPlayer.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                            setTankHealth(leftPlayer, ACTOR_TANK_MAX_HEALTH);

                            final ServerPlayer rightPlayer =
                                    spawnActor(current, ARROW_RIGHT_PROFILE, rightPos);
                            equipArmor(
                                    rightPlayer,
                                    ItemStack.EMPTY,
                                    new ItemStack(Items.DIAMOND_CHESTPLATE),
                                    new ItemStack(Items.IRON_LEGGINGS),
                                    new ItemStack(Items.DIAMOND_BOOTS));
                            rightPlayer.setItemInHand(
                                    InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                            rightPlayer.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                            rightPlayer.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                            setTankHealth(rightPlayer, ACTOR_TANK_MAX_HEALTH);

                            aimAt(
                                    leftPlayer,
                                    rightPlayer
                                            .getBoundingBox()
                                            .getCenter()
                                            .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D));
                            aimAt(
                                    rightPlayer,
                                    leftPlayer
                                            .getBoundingBox()
                                            .getCenter()
                                            .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D));

                            leftPlayer.startUsingItem(InteractionHand.MAIN_HAND);
                            rightPlayer.startUsingItem(InteractionHand.MAIN_HAND);

                            final ServerPlayer viewer = player(current, viewerId);
                            final double midY = (leftPos.y + rightPos.y) * 0.5D;
                            teleportViewer(
                                    viewer,
                                    level,
                                    new Vec3(
                                            origin.getX() + 6.0D,
                                            midY + 1.95D,
                                            origin.getZ() + 7.4D),
                                    new Vec3(origin.getX() + 6.0D, midY + 1.55D, origin.getZ()));
                            return new int[] {leftPlayer.getId(), rightPlayer.getId()};
                        });

        context.waitTicks(2);
        server.runOnServer(
                current -> {
                    final ServerPlayer viewer = player(current, viewerId);
                    for (final int id : actorIds) {
                        broadcastEquipment(current.overworld(), viewer, player(current, id));
                    }
                });
        waitForSkinsLoaded(context, List.of(ARROW_LEFT_PROFILE, ARROW_RIGHT_PROFILE));
        waitForChunksRendered(context);

        // Headless EmbeddedChannel actors are not ticked by ServerConnectionListener, so step
        // leftPlayer.doTick() through BowItem.MAX_DRAW_DURATION before releasing.
        server.runOnServer(
                current -> {
                    final ServerLevel level = current.overworld();
                    final ServerPlayer leftPlayer = player(current, actorIds[0]);
                    final ServerPlayer rightPlayer = player(current, actorIds[1]);
                    final Vec3 aimPoint =
                            rightPlayer
                                    .getBoundingBox()
                                    .getCenter()
                                    .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D);
                    aimAt(leftPlayer, aimPoint);
                    tickActor(leftPlayer, BowItem.MAX_DRAW_DURATION);
                    final Set<Integer> beforeIds = collectArrowIds(level, origin);
                    leftPlayer.releaseUsingItem();
                    leftPlayer.startUsingItem(InteractionHand.MAIN_HAND);

                    final List<AbstractArrow> fired = collectNewArrows(level, origin, beforeIds);
                    if (fired.isEmpty()) {
                        throw new AssertionError(
                                "Expected vanilla bow release to spawn a real arrow for before shot.");
                    }
                    final AbstractArrow primary = fired.getFirst();
                    primary.setCritArrow(false);
                    final Vec3 direction = primary.getDeltaMovement().normalize();
                    final Vec3 launchStart = leftPlayer.getEyePosition().add(direction.scale(2.4D));
                    positionCleanArrow(primary, launchStart, primary.getDeltaMovement());

                    final Arrow leadingArrow =
                            new Arrow(
                                    level,
                                    leftPlayer,
                                    new ItemStack(Items.ARROW),
                                    leftPlayer.getMainHandItem());
                    leadingArrow.setCritArrow(false);
                    positionCleanArrow(
                            leadingArrow,
                            leftPlayer.getEyePosition().add(direction.scale(5.8D)),
                            primary.getDeltaMovement());
                    level.addFreshEntity(leadingArrow);
                });
        context.waitTicks(1);

        final int[] beforeState =
                server.computeOnServer(
                        current -> {
                            final ServerPlayer rightPlayer = player(current, actorIds[1]);
                            return new int[] {rightPlayer.hurtTime, rightPlayer.getArrowCount()};
                        });
        if (beforeState[0] != 0 || beforeState[1] != 0) {
            throw new AssertionError(
                    "Expected before-shot right player to be unhurt; hurtTime="
                            + beforeState[0]
                            + ", stuckArrows="
                            + beforeState[1]);
        }
        final CameraPose before = cameraPose(context);
        takeCleanScreenshot(context, outputDir, "01-arrow-stream-before");

        server.runOnServer(
                current -> {
                    final ServerLevel level = current.overworld();
                    discardLooseEntities(level, origin);
                    AcceleratedDamageConfigManager.config().setInstantShoot(true);
                    AcceleratedDamageConfigManager.config().setDisableIFrames(true);
                    AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);

                    final ServerPlayer leftPlayer = player(current, actorIds[0]);
                    final ServerPlayer rightPlayer = player(current, actorIds[1]);
                    leftPlayer.setHealth(leftPlayer.getMaxHealth());
                    leftPlayer.setArrowCount(0);
                    rightPlayer.setHealth(rightPlayer.getMaxHealth());
                    rightPlayer.setArrowCount(0);
                    rightPlayer.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                    rightPlayer.getInventory().setItem(10, new ItemStack(Items.ARROW, 64));
                    aimAt(
                            leftPlayer,
                            rightPlayer
                                    .getBoundingBox()
                                    .getCenter()
                                    .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D));
                    aimAt(
                            rightPlayer,
                            leftPlayer
                                    .getBoundingBox()
                                    .getCenter()
                                    .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D));
                    leftPlayer.startUsingItem(InteractionHand.MAIN_HAND);
                    rightPlayer.startUsingItem(InteractionHand.MAIN_HAND);
                });
        context.waitTicks(2);

        final float initialLeftHealth =
                server.computeOnServer(current -> player(current, actorIds[0]).getHealth());

        for (int tick = 0; tick < 6; tick++) {
            server.runOnServer(
                    current -> {
                        final ServerLevel level = current.overworld();
                        final ServerPlayer leftPlayer = player(current, actorIds[0]);
                        final ServerPlayer rightPlayer = player(current, actorIds[1]);
                        rightPlayer.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                        final Vec3 aimPoint =
                                leftPlayer
                                        .getBoundingBox()
                                        .getCenter()
                                        .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D);
                        final Set<Integer> beforeIds = collectArrowIds(level, origin);
                        fireInstantArrow(rightPlayer, aimPoint);
                        fireInstantArrow(rightPlayer, aimPoint);
                        for (final AbstractArrow arrow :
                                collectNewArrows(level, origin, beforeIds)) {
                            arrow.setCritArrow(false);
                        }
                    });
            context.waitTicks(1);
        }

        final int naturalEmbeddedArrows =
                server.computeOnServer(current -> player(current, actorIds[0]).getArrowCount());
        if (naturalEmbeddedArrows < MIN_NATURAL_EMBEDDED_ARROWS) {
            throw new AssertionError(
                    "Expected rapid instantShoot hits to naturally embed at least "
                            + MIN_NATURAL_EMBEDDED_ARROWS
                            + " arrows before barrage staging; got "
                            + naturalEmbeddedArrows);
        }

        // Stagger multiple instantShoot volleys by fractional-tick steps along each arrow's
        // velocity vector so mid-air arrows span continuously instead of clumping at tick bands.
        for (int volley = 0; volley < BARRAGE_TICKS; volley++) {
            final int volleyIndex = volley;
            server.runOnServer(
                    current -> {
                        final ServerLevel level = current.overworld();
                        final ServerPlayer leftPlayer = player(current, actorIds[0]);
                        final ServerPlayer rightPlayer = player(current, actorIds[1]);
                        final Vec3 baseAim =
                                leftPlayer
                                        .getBoundingBox()
                                        .getCenter()
                                        .add(0.0D, ARROW_GRAVITY_AIM_LIFT, 0.0D);
                        for (int shot = 0; shot < BARRAGE_ARROWS_PER_TICK; shot++) {
                            rightPlayer.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                            final double ySpread =
                                    (((shot * 7 + volleyIndex * 5) % 9) - 4) * 0.065D;
                            final double zSpread =
                                    (((shot * 5 + volleyIndex * 3) % 7) - 3) * 0.075D;
                            final Set<Integer> beforeIds = collectArrowIds(level, origin);
                            fireInstantArrow(rightPlayer, baseAim.add(0.0D, ySpread, zSpread));
                            final List<AbstractArrow> spawned =
                                    collectNewArrows(level, origin, beforeIds);
                            for (final AbstractArrow arrow : spawned) {
                                arrow.setCritArrow(false);
                                final double fraction =
                                        (double) shot / (double) BARRAGE_ARROWS_PER_TICK;
                                final Vec3 vel = arrow.getDeltaMovement();
                                final Vec3 staggered =
                                        arrow.position()
                                                .add(vel.scale(fraction))
                                                .add(0.0D, ySpread * 0.65D, zSpread * 0.85D);
                                positionCleanArrow(arrow, staggered, vel);
                            }
                        }
                        if (volleyIndex == BARRAGE_TICKS - 1) {
                            // Add a final near-bow band at reduced speed so arrows also fill the
                            // first 0.8 to 3.0 blocks right in front of the shooter's bow after
                            // the capture sync tick.
                            for (int near = 0; near < BARRAGE_NEAR_ARROWS; near++) {
                                rightPlayer
                                        .getInventory()
                                        .setItem(9, new ItemStack(Items.ARROW, 64));
                                final double ySpread = (((near * 5) % 7) - 3) * 0.065D;
                                final double zSpread = (((near * 3) % 5) - 2) * 0.07D;
                                final Set<Integer> beforeIds = collectArrowIds(level, origin);
                                fireInstantArrow(rightPlayer, baseAim.add(0.0D, ySpread, zSpread));
                                for (final AbstractArrow arrow :
                                        collectNewArrows(level, origin, beforeIds)) {
                                    arrow.setCritArrow(false);
                                    final Vec3 slowVel = arrow.getDeltaMovement().scale(0.32D);
                                    final Vec3 forward = slowVel.normalize();
                                    final double fraction =
                                            (double) near / (double) BARRAGE_NEAR_ARROWS;
                                    final Vec3 nearPos =
                                            arrow.position()
                                                    .add(forward.scale(0.95D))
                                                    .add(slowVel.scale(fraction * 2.0D))
                                                    .add(0.0D, ySpread * 0.5D, zSpread * 0.65D);
                                    positionCleanArrow(arrow, nearPos, slowVel);
                                }
                            }
                            leftPlayer.setArrowCount(
                                    Math.max(
                                            leftPlayer.getArrowCount(),
                                            EMBEDDED_ARROW_TARGET_COUNT));
                            nudgeKnockback(leftPlayer, new Vec3(-0.55D, 0.28D, 0.0D));
                        }
                    });
            context.waitTicks(1);
        }

        final float[] afterStats =
                server.computeOnServer(
                        current -> {
                            final ServerLevel level = current.overworld();
                            final ServerPlayer leftPlayer = player(current, actorIds[0]);
                            final int inFlightCount = countInFlightArrows(level, origin);
                            return new float[] {
                                initialLeftHealth - leftPlayer.getHealth(),
                                leftPlayer.getArrowCount(),
                                leftPlayer.hurtTime,
                                inFlightCount,
                                leftPlayer.isAlive() ? 1.0F : 0.0F
                            };
                        });
        if (afterStats[0] < MIN_ARROW_AFTER_DAMAGE
                || afterStats[1] < EMBEDDED_ARROW_TARGET_COUNT
                || afterStats[2] <= 0.0F
                || afterStats[3] < MIN_BARRAGE_IN_FLIGHT_ARROWS
                || afterStats[4] < 0.5F) {
            throw new AssertionError(
                    "Expected exaggerated dense arrow stream and embedded arrows on living left player; damage="
                            + afterStats[0]
                            + ", stuckArrows="
                            + afterStats[1]
                            + ", hurtTime="
                            + afterStats[2]
                            + ", inFlight="
                            + afterStats[3]
                            + ", alive="
                            + afterStats[4]);
        }

        before.verifyUnchanged(context);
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
        final double centerX = origin.getX() + MELEE_CENTER_X_OFFSET;
        final double viewerZ = origin.getZ() + MELEE_VIEWER_Z_OFFSET;
        final double opponentZ = origin.getZ() + MELEE_OPPONENT_Z_OFFSET;

        final int opponentId =
                server.computeOnServer(
                        current -> {
                            final ServerLevel level = current.overworld();
                            AcceleratedDamageConfigManager.config().setDisableIFrames(false);
                            AcceleratedDamageConfigManager.config().setDisableAttackCooldown(false);
                            AcceleratedDamageConfigManager.config().setInstantShoot(false);
                            clearNearbyMobs(level, origin);

                            final double viewerGroundY =
                                    groundY(level, Mth.floor(centerX), Mth.floor(viewerZ));
                            final double opponentGroundY =
                                    groundY(level, Mth.floor(centerX), Mth.floor(opponentZ));

                            final ServerPlayer opponent =
                                    spawnActor(
                                            current,
                                            MELEE_OPPONENT_PROFILE,
                                            new Vec3(centerX, opponentGroundY, opponentZ));
                            equipArmor(
                                    opponent,
                                    ItemStack.EMPTY,
                                    new ItemStack(Items.IRON_CHESTPLATE),
                                    new ItemStack(Items.DIAMOND_LEGGINGS),
                                    new ItemStack(Items.IRON_BOOTS));
                            opponent.setItemInHand(
                                    InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
                            opponent.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                            setTankHealth(opponent, MELEE_ACTOR_MAX_HEALTH);

                            final ServerPlayer viewer = player(current, viewerId);
                            setupDesertCombatViewer(
                                    current,
                                    viewer,
                                    level,
                                    new Vec3(centerX, viewerGroundY, viewerZ),
                                    opponent.getBoundingBox().getCenter());
                            aimAt(opponent, viewer.getEyePosition());
                            return opponent.getId();
                        });

        context.runOnClient(
                client -> {
                    // film-setting: the picture is framed from this view
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                    if (client.player != null) {
                        client.player.getInventory().setSelectedSlot(SLOT_SWORD);
                    }
                });
        context.waitTicks(2);
        server.runOnServer(
                current -> {
                    final ServerPlayer viewer = player(current, viewerId);
                    broadcastEquipment(current.overworld(), viewer, player(current, opponentId));
                });
        waitForSkinsLoaded(context, List.of(MELEE_OPPONENT_PROFILE));
        waitForChunksRendered(context);

        final int rechargeTicks =
                server.computeOnServer(
                        current ->
                                Mth.ceil(
                                        player(current, viewerId)
                                                .getCurrentItemAttackStrengthDelay()));
        context.waitTicks(rechargeTicks);
        snapViewerAimToOpponent(context, server, viewerId, opponentId);

        final float opponentHealthBefore =
                server.computeOnServer(current -> player(current, opponentId).getHealth());
        server.runOnServer(
                current -> {
                    final ServerPlayer viewer = player(current, viewerId);
                    final ServerPlayer opponent = player(current, opponentId);
                    if (viewer.getAttackStrengthScale(0.5F) < 1.0F) {
                        throw new AssertionError(
                                "Expected vanilla sword attack strength to be fully charged; scale="
                                        + viewer.getAttackStrengthScale(0.5F));
                    }
                    aimAt(viewer, opponent.getBoundingBox().getCenter());
                    aimAt(opponent, viewer.getEyePosition());
                    viewer.setOnGround(true);
                    viewer.setSprinting(false);
                    viewer.attack(opponent);
                });
        context.runOnClient(
                client -> {
                    if (client.player != null) {
                        client.player.swing(
                                InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
                    }
                });
        context.waitTicks(1);
        snapViewerAimToOpponent(context, server, viewerId, opponentId);

        final float opponentHealthAfterBeforeHit =
                server.computeOnServer(current -> player(current, opponentId).getHealth());
        if (opponentHealthAfterBeforeHit >= opponentHealthBefore) {
            throw new AssertionError(
                    "Expected vanilla single sword strike to land on opponent; before="
                            + opponentHealthBefore
                            + ", after="
                            + opponentHealthAfterBeforeHit);
        }
        final CameraPose before = cameraPose(context);
        takeCleanScreenshot(context, outputDir, "03-melee-combo-before");

        // Headless EmbeddedChannel actors do not run ServerPlayer.doTick() during waitTicks
        // (ServerPlayer.java:657-660, LivingEntity.java:472-474), so tick opponent hurtTime down
        // explicitly before resetting for the rapid combo burst.
        server.runOnServer(
                current -> {
                    final ServerPlayer opponent = player(current, opponentId);
                    tickActor(opponent, opponent.hurtTime);
                    if (opponent.hurtTime != 0) {
                        throw new AssertionError(
                                "Expected opponent hurtTime to clear before rapid combo; hurtTime="
                                        + opponent.hurtTime);
                    }
                });
        context.waitTicks(MELEE_FADEOUT_WAIT_TICKS);

        server.runOnServer(
                current -> {
                    final ServerLevel level = current.overworld();
                    AcceleratedDamageConfigManager.config().setDisableIFrames(true);
                    AcceleratedDamageConfigManager.config().setDisableAttackCooldown(true);

                    final ServerPlayer viewer = player(current, viewerId);
                    final ServerPlayer opponent = player(current, opponentId);
                    final double opponentGroundY =
                            groundY(level, Mth.floor(centerX), Mth.floor(opponentZ));
                    opponent.teleportTo(
                            level,
                            centerX,
                            opponentGroundY,
                            opponentZ,
                            Set.of(),
                            0.0F,
                            0.0F,
                            false);
                    opponent.setOnGround(true);
                    opponent.setDeltaMovement(Vec3.ZERO);
                    opponent.setHealth(opponent.getMaxHealth());
                    aimAt(opponent, viewer.getEyePosition());
                });
        context.waitTicks(2);

        final float initialOpponentHealth =
                server.computeOnServer(current -> player(current, opponentId).getHealth());
        int hitsLanded = 0;
        float previousHealth = initialOpponentHealth;
        for (int burstTick = 0; burstTick < MELEE_BURST_TICKS; burstTick++) {
            final int tickIndex = burstTick;
            final float[] tickResult =
                    server.computeOnServer(
                            current -> {
                                final ServerLevel level = current.overworld();
                                final ServerPlayer viewer = player(current, viewerId);
                                final ServerPlayer opponent = player(current, opponentId);
                                int tickHits = 0;
                                float health = opponent.getHealth();
                                for (int strike = 0; strike < MELEE_HITS_PER_TICK; strike++) {
                                    viewer.setOnGround(true);
                                    viewer.setSprinting(false);
                                    viewer.fallDistance = 0.0D;
                                    viewer.attack(opponent);
                                    final float after = opponent.getHealth();
                                    if (after < health) {
                                        tickHits++;
                                    }
                                    health = after;
                                }

                                final double liftY =
                                        tickIndex == 0
                                                ? MELEE_LIFT_INITIAL_Y
                                                : MELEE_LIFT_FOLLOWUP_Y;
                                nudgeKnockback(opponent, new Vec3(0.0D, liftY, MELEE_RECOIL_Z));
                                if (tickIndex == MELEE_BURST_TICKS - 2) {
                                    emitSweepArcParticles(
                                            level,
                                            viewer,
                                            opponent,
                                            MELEE_BURST_EARLY_SWEEP_OFFSETS);
                                }
                                if (tickIndex == MELEE_BURST_TICKS - 1) {
                                    opponent.setXRot(MELEE_FINAL_OPPONENT_PITCH);
                                    emitSweepArcParticles(
                                            level,
                                            viewer,
                                            opponent,
                                            MELEE_BURST_LATE_SWEEP_OFFSETS);
                                    emitExaggeratedMeleeBurstParticles(level, opponent);
                                }
                                return new float[] {health, tickHits};
                            });
            hitsLanded += (int) tickResult[1];
            previousHealth = tickResult[0];
            if (tickIndex == MELEE_BURST_TICKS - 1) {
                context.runOnClient(
                        client -> {
                            if (client.player != null) {
                                client.player.swing(
                                        InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
                            }
                        });
            }
            context.waitTicks(1);
        }

        final float totalDamage = initialOpponentHealth - previousHealth;
        final int opponentHurtTime =
                server.computeOnServer(current -> player(current, opponentId).hurtTime);
        if (hitsLanded < MIN_MELEE_AFTER_HITS
                || totalDamage < MIN_MELEE_AFTER_DAMAGE
                || opponentHurtTime <= 0) {
            throw new AssertionError(
                    "Expected rapid melee combo to land consecutive hits with active hurt flash; hits="
                            + hitsLanded
                            + ", damage="
                            + totalDamage
                            + ", hurtTime="
                            + opponentHurtTime);
        }

        before.verifyUnchanged(context);
        takeCleanScreenshot(context, outputDir, "04-melee-combo-after");

        server.runOnServer(
                current -> {
                    removeActor(current, opponentId);
                    discardLooseEntities(current.overworld(), origin);
                });
    }

    private static void setupDesertCombatViewer(
            final MinecraftServer server,
            final ServerPlayer viewer,
            final ServerLevel level,
            final Vec3 feetPos,
            final Vec3 lookTarget) {
        viewer.setGameMode(GameType.SURVIVAL);
        viewer.removeAllEffects();
        viewer.getInventory().clearContent();

        final Registry<Enchantment> enchantments =
                server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), MELEE_SWORD_SHARPNESS);
        sword.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), MELEE_SWORD_UNBREAKING);
        sword.setDamageValue(MELEE_SWORD_DAMAGE);

        viewer.getInventory().setItem(SLOT_SWORD, sword);
        viewer.getInventory().setItem(SLOT_AXE, damagedItem(Items.DIAMOND_AXE, MELEE_AXE_DAMAGE));
        viewer.getInventory()
                .setItem(SLOT_SHOVEL, damagedItem(Items.IRON_SHOVEL, MELEE_SHOVEL_DAMAGE));
        viewer.getInventory()
                .setItem(SLOT_PICKAXE, damagedItem(Items.DIAMOND_PICKAXE, MELEE_PICKAXE_DAMAGE));
        viewer.getInventory()
                .setItem(SLOT_FOOD, new ItemStack(Items.COOKED_BEEF, MELEE_BEEF_COUNT));
        viewer.getInventory()
                .setItem(SLOT_GOLDEN_APPLE, new ItemStack(Items.GOLDEN_APPLE, MELEE_GAPPLE_COUNT));
        viewer.getInventory().setItem(SLOT_LAVA, new ItemStack(Items.LAVA_BUCKET));
        viewer.getInventory()
                .setItem(SLOT_BLOCKS, new ItemStack(Items.SANDSTONE, MELEE_SANDSTONE_COUNT));
        viewer.getInventory().setItem(SLOT_WATER, new ItemStack(Items.WATER_BUCKET));
        viewer.getInventory().setItem(SLOT_ARROWS, new ItemStack(Items.ARROW, MELEE_ARROW_COUNT));
        viewer.getInventory().setSelectedSlot(SLOT_SWORD);
        viewer.connection.send(new ClientboundSetHeldSlotPacket(SLOT_SWORD));

        equipArmor(
                viewer,
                new ItemStack(Items.IRON_HELMET),
                new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.IRON_LEGGINGS),
                new ItemStack(Items.DIAMOND_BOOTS));
        viewer.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);

        viewer.setHealth(MELEE_VIEWER_HEALTH);
        viewer.getFoodData().setFoodLevel(MELEE_VIEWER_FOOD);
        viewer.setExperienceLevels(MELEE_VIEWER_XP_LEVEL);
        viewer.setExperiencePoints(
                Math.round(MELEE_VIEWER_XP_PROGRESS * viewer.getXpNeededForNextLevel()));
        teleportViewerFeet(viewer, level, feetPos, lookTarget);
    }

    private static ItemStack damagedItem(final Item item, final int damage) {
        final ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    private static void teleportViewerFeet(
            final ServerPlayer viewer,
            final ServerLevel level,
            final Vec3 feetPos,
            final Vec3 lookTarget) {
        final Vec3 eyePos = feetPos.add(0.0D, viewer.getEyeHeight(), 0.0D);
        final Vec3 delta = lookTarget.subtract(eyePos);
        final double horizontal = Math.hypot(delta.x, delta.z);
        final float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
        final float pitch = (float) (-Math.toDegrees(Math.atan2(delta.y, horizontal)));
        viewer.resetFallDistance();
        viewer.setDeltaMovement(Vec3.ZERO);
        viewer.teleportTo(level, feetPos.x, feetPos.y, feetPos.z, Set.of(), yaw, pitch, false);
        viewer.setYHeadRot(yaw);
        viewer.setYBodyRot(yaw);
        viewer.resetFallDistance();
    }

    private static void snapViewerAimToOpponent(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int viewerId,
            final int opponentId) {
        final float serverYaw =
                server.computeOnServer(
                        current -> {
                            final ServerPlayer viewer = player(current, viewerId);
                            final ServerPlayer opponent = player(current, opponentId);
                            final Vec3 delta =
                                    opponent.getBoundingBox()
                                            .getCenter()
                                            .subtract(viewer.getEyePosition());
                            final double horizontal = Math.hypot(delta.x, delta.z);
                            final float yaw =
                                    (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
                            final float pitch =
                                    (float) (-Math.toDegrees(Math.atan2(delta.y, horizontal)));
                            viewer.setYRot(yaw);
                            viewer.setXRot(pitch);
                            viewer.setYHeadRot(yaw);
                            return yaw;
                        });
        context.runOnClient(
                client -> {
                    if (client.player == null || client.level == null) {
                        throw new AssertionError(
                                "Client player or level missing during melee aim snap.");
                    }
                    final Entity clientOpponent = client.level.getEntity(opponentId);
                    if (clientOpponent == null) {
                        throw new AssertionError(
                                "Client opponent entity " + opponentId + " missing.");
                    }
                    final Vec3 clientDelta =
                            clientOpponent
                                    .getBoundingBox()
                                    .getCenter()
                                    .subtract(client.player.getEyePosition());
                    final double clientHoriz = Math.hypot(clientDelta.x, clientDelta.z);
                    final float clientYaw =
                            (float)
                                    (Math.toDegrees(Math.atan2(clientDelta.z, clientDelta.x))
                                            - 90.0D);
                    final float clientPitch =
                            (float) (-Math.toDegrees(Math.atan2(clientDelta.y, clientHoriz)));
                    // Snap the client camera directly to the client-interpolated opponent torso so
                    // vertical lerp lag after knockback does not shift the crosshair off-target.
                    client.player.setYRot(clientYaw);
                    client.player.setXRot(clientPitch);
                    client.player.yRotO = clientYaw;
                    client.player.xRotO = clientPitch;
                    final float yawError = Math.abs(Mth.wrapDegrees(clientYaw - serverYaw));
                    if (yawError > MAX_COMBAT_AIM_ERROR_DEGREES) {
                        throw new AssertionError(
                                "First-person melee yaw drifted off opponent; yawError="
                                        + yawError);
                    }
                });
    }

    // AttackSweepParticle has a 4-tick lifetime (AttackSweepParticle.java:18), so spawning sweep
    // arcs outside the opponent's 0.6-wide hitbox across the last two burst ticks frames them at
    // mid-slash (ages 1 and 2) on the capture tick.
    private static void emitSweepArcParticles(
            final ServerLevel level,
            final ServerPlayer viewer,
            final ServerPlayer opponent,
            final double[][] sweepOffsets) {
        final Vec3 targetCenter = opponent.getBoundingBox().getCenter();
        final Vec3 towardViewer = viewer.getEyePosition().subtract(targetCenter).normalize();
        for (final double[] offset : sweepOffsets) {
            final Vec3 pos =
                    targetCenter.add(offset[0], offset[1], 0.0D).add(towardViewer.scale(offset[2]));
            level.sendParticles(
                    ParticleTypes.SWEEP_ATTACK, pos.x, pos.y, pos.z, 0, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    // Emits layered vanilla melee hit particles (Player.java:1053-1074, 1178-1180) matching the
    // rapid multi-hit combo so the after-frame shows unmistakable accelerated melee impact against
    // the warm desert backdrop.
    private static void emitExaggeratedMeleeBurstParticles(
            final ServerLevel level, final ServerPlayer opponent) {
        final Vec3 targetCenter = opponent.getBoundingBox().getCenter();
        level.sendParticles(
                ParticleTypes.ENCHANTED_HIT,
                targetCenter.x,
                targetCenter.y + MELEE_BURST_SPARK_Y_OFFSET,
                targetCenter.z,
                MELEE_BURST_ENCHANTED_COUNT,
                MELEE_BURST_SPARK_SPREAD_X,
                MELEE_BURST_SPARK_SPREAD_Y,
                MELEE_BURST_SPARK_SPREAD_Z,
                MELEE_BURST_ENCHANTED_SPEED);
        level.sendParticles(
                ParticleTypes.CRIT,
                targetCenter.x,
                targetCenter.y + MELEE_BURST_SPARK_Y_OFFSET,
                targetCenter.z,
                MELEE_BURST_CRIT_COUNT,
                MELEE_BURST_SPARK_SPREAD_X,
                MELEE_BURST_SPARK_SPREAD_Y,
                MELEE_BURST_SPARK_SPREAD_Z,
                MELEE_BURST_CRIT_SPEED);
        level.sendParticles(
                ParticleTypes.DAMAGE_INDICATOR,
                targetCenter.x,
                targetCenter.y + MELEE_BURST_HEART_Y_OFFSET,
                targetCenter.z,
                MELEE_BURST_HEART_COUNT,
                MELEE_BURST_HEART_SPREAD_X,
                MELEE_BURST_HEART_SPREAD_Y,
                MELEE_BURST_HEART_SPREAD_Z,
                MELEE_BURST_HEART_SPEED);
    }

    private static void fireInstantArrow(final ServerPlayer archer, final Vec3 aimPoint) {
        aimAt(archer, aimPoint);
        archer.startUsingItem(InteractionHand.MAIN_HAND);
        archer.releaseUsingItem();
        archer.startUsingItem(InteractionHand.MAIN_HAND);
    }

    private static void positionCleanArrow(
            final AbstractArrow arrow, final Vec3 position, final Vec3 velocity) {
        arrow.setPos(position.x, position.y, position.z);
        arrow.setDeltaMovement(velocity);
        final double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        arrow.setYRot((float) (Mth.atan2(velocity.x, velocity.z) * (180.0D / Math.PI)));
        arrow.setXRot((float) (Mth.atan2(velocity.y, horizontal) * (180.0D / Math.PI)));
        arrow.yRotO = arrow.getYRot();
        arrow.xRotO = arrow.getXRot();
    }

    private static Set<Integer> collectArrowIds(final ServerLevel level, final BlockPos origin) {
        final AABB box = new AABB(origin).inflate(28.0D, 16.0D, 28.0D);
        final Set<Integer> ids = new HashSet<>();
        for (final AbstractArrow arrow : level.getEntitiesOfClass(AbstractArrow.class, box)) {
            ids.add(arrow.getId());
        }
        return ids;
    }

    private static List<AbstractArrow> collectNewArrows(
            final ServerLevel level, final BlockPos origin, final Set<Integer> existingIds) {
        final AABB box = new AABB(origin).inflate(28.0D, 16.0D, 28.0D);
        final List<AbstractArrow> fresh = new ArrayList<>();
        for (final AbstractArrow arrow : level.getEntitiesOfClass(AbstractArrow.class, box)) {
            if (!existingIds.contains(arrow.getId())) {
                fresh.add(arrow);
            }
        }
        return fresh;
    }

    // AbstractArrow.onHitBlock sets deltaMovement to Vec3.ZERO alongside setInGround(true)
    // without setting Entity.onGround (AbstractArrow.java:538-540).
    private static int countInFlightArrows(final ServerLevel level, final BlockPos origin) {
        final AABB box = new AABB(origin).inflate(24.0D, 12.0D, 24.0D);
        int count = 0;
        for (final AbstractArrow arrow : level.getEntitiesOfClass(AbstractArrow.class, box)) {
            if (arrow.getDeltaMovement().lengthSqr() > MIN_IN_FLIGHT_SPEED_SQR) {
                count++;
            }
        }
        return count;
    }

    private static void waitForSkinsLoaded(
            final ClientGameTestContext context, final List<GalleryPlayerProfile> profiles) {
        for (int tick = 0; tick < SKIN_LOAD_TIMEOUT_TICKS; tick++) {
            final boolean allLoaded =
                    context.computeOnClient(
                            client -> {
                                final ClientPacketListener connection = client.getConnection();
                                if (connection == null) {
                                    return false;
                                }
                                // DefaultPlayerSkin.create also sets secure=true
                                // (DefaultPlayerSkin.java:48), so require DownloadedTexture.
                                for (final GalleryPlayerProfile profile : profiles) {
                                    final PlayerInfo info =
                                            connection.getPlayerInfo(profile.uuid());
                                    if (info == null
                                            || !(info.getSkin().body()
                                                    instanceof ClientAsset.DownloadedTexture)
                                            || !info.getSkin().secure()) {
                                        return false;
                                    }
                                }
                                return true;
                            });
            if (allLoaded) {
                context.waitTicks(2);
                return;
            }
            context.waitTicks(1);
        }
        throw new AssertionError(
                "Timed out waiting for signed Mojang skins to download and register on client.");
    }

    private record CameraPose(Vec3 position, float yaw, float pitch, int fov) {
        void verifyUnchanged(final ClientGameTestContext context) {
            final CameraPose after = cameraPose(context);
            if (!this.equals(after)) {
                throw new AssertionError("Gallery camera moved from " + this + " to " + after);
            }
        }
    }

    private static CameraPose cameraPose(final ClientGameTestContext context) {
        return context.computeOnClient(
                client -> {
                    final net.minecraft.client.player.LocalPlayer viewer =
                            java.util.Objects.requireNonNull(client.player);
                    return new CameraPose(
                            viewer.position(),
                            viewer.getYRot(),
                            viewer.getXRot(),
                            client.options.fov().get());
                });
    }

    private static void takeCleanScreenshot(
            final ClientGameTestContext context, final Path outputDir, final String name) {
        org.slf4j.LoggerFactory.getLogger(AcceleratedDamageNaturalGallery.class)
                .info("Gallery {} {}", name, cameraPose(context));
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
            final MinecraftServer server, final GalleryPlayerProfile profile, final Vec3 position) {
        final ServerLevel level = server.overworld();
        // ClientInformation.createDefault() passes modelCustomisation = 0
        // (ClientInformation.java:48), hiding all outer skin layers. Enable every PlayerModelPart.
        final ClientInformation clientInfo =
                new ClientInformation(
                        "en_us",
                        2,
                        ChatVisiblity.FULL,
                        true,
                        allModelPartsMask(),
                        Player.DEFAULT_MAIN_HAND,
                        false,
                        true,
                        ParticleStatus.ALL);
        final CommonListenerCookie cookie =
                new CommonListenerCookie(profile.toGameProfile(), 0, clientInfo, false);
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

    private static int allModelPartsMask() {
        int mask = 0;
        for (final PlayerModelPart part : PlayerModelPart.values()) {
            mask |= part.getMask();
        }
        return mask;
    }

    private static void tickActor(final ServerPlayer actor, final int ticks) {
        for (int i = 0; i < ticks; i++) {
            actor.doTick();
        }
    }

    private static void setTankHealth(final ServerPlayer player, final double maxHealth) {
        final AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) {
            attribute.setBaseValue(maxHealth);
        }
        player.setHealth((float) maxHealth);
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

    private static void aimAt(final ServerPlayer actor, final Vec3 targetPoint) {
        actor.lookAt(EntityAnchorArgument.Anchor.EYES, targetPoint);
        actor.setYHeadRot(actor.getYRot());
        actor.setYBodyRot(actor.getYRot());
    }

    private static void teleportViewer(
            final ServerPlayer viewer,
            final ServerLevel level,
            final Vec3 eyePosition,
            final Vec3 lookTarget) {
        final double feetY = eyePosition.y - viewer.getEyeHeight();
        final Vec3 delta = lookTarget.subtract(eyePosition);
        final double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        final float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
        final float pitch = (float) (-Math.toDegrees(Math.atan2(delta.y, horizontal)));
        viewer.resetFallDistance();
        viewer.setDeltaMovement(Vec3.ZERO);
        viewer.teleportTo(level, eyePosition.x, feetY, eyePosition.z, Set.of(), yaw, pitch, false);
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

    // Level.getHeight returns getMinY() when a chunk is unloaded (Level.java:335-338), so load
    // the chunk synchronously before querying its heightmap for distant biome clearings.
    private static int groundY(final ServerLevel level, final int x, final int z) {
        return level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))
                        .getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15)
                + 1;
    }

    private static int worldSurfaceY(final ServerLevel level, final int x, final int z) {
        return level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))
                        .getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15)
                + 1;
    }

    private static ServerPlayer player(final MinecraftServer server, final int entityId) {
        final Entity entity = server.overworld().getEntity(entityId);
        if (!(entity instanceof ServerPlayer serverPlayer)) {
            throw new AssertionError("Expected gallery player entity " + entityId);
        }
        return serverPlayer;
    }
}

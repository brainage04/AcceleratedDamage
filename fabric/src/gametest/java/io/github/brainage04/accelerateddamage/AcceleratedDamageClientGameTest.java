package io.github.brainage04.accelerateddamage;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.brainage04.accelerateddamage.gamerule.ModGameRules;
import io.github.brainage04.accelerateddamage.util.VirtualTime;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingHud;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.EnchantmentCoverage;
import io.github.brainage04.minecraftmodconventions.PerformanceOverlayPlacement;
import io.github.brainage04.minecraftmodconventions.SceneGridCheck;
import io.github.brainage04.minecraftmodconventions.StageOptions;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.ints.IntList;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.particle.ParticleDescription;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ThrownTridentRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/// The showcase the owner asked for: every rule, filmed against player-shaped targets with the
/// target's health printed in the caption after every hit, so a hit landing is visible.
///
/// <p>Every scenario runs twice in the same scene with the same inputs: about two seconds with the
/// scenario's rules off, then about two seconds with them on. Weapon volleys hit or fire every 5
/// game ticks with the real attack or use key, and the server writes down the game tick of every
/// attack and shot and the target's health before and after every hit. A volley fails when two
/// inputs reach the server other than five ticks apart (the client sends them five apart), when a
/// hit with the rules on deals no damage, or when, with the rules off, a hit inside vanilla's
/// damage cooldown lands in full.
///
/// <p>Player-shaped targets are {@link ServerPlayer}s, and a {@link ServerPlayer} only runs the
/// {@code Player}/{@code LivingEntity}/{@code Entity} half of its tick from {@code doTick()}, which
/// a real client's connection calls. A fake client's {@code EmbeddedChannel} never ticks that
/// connection, so a target would otherwise never tick its fire, freeze, effects, air supply or
/// hunger. {@link #tickTrackedTargets(MinecraftServer)} calls {@code doTick()} on every target each
/// server tick, which is the call vanilla makes for a real player.
///
/// <p>Every on-camera action goes through {@link ClientGameTestPlayerActions} and the real key
/// bindings. The camera faces each scenario's target from its first frame: the teleport into the
/// scene carries the view, and nothing turns the camera inside a scenario.
@SuppressWarnings("UnstableApiUsage")
public final class AcceleratedDamageClientGameTest implements FabricClientGameTest {
    /// The camera's near plane, in blocks: {@code Camera.setupPerspective} uses 0.05 ({@code
    /// Camera.java:106} in the 26.3 sources).
    private static final double NEAR_PLANE = 0.05;

    /// The most of the frame the entities and particles of one frame may cover together. A
    /// player-shaped target at its own distance covers a few per cent of it; a body across the lens
    /// covers all of it. A take measured at 0.5 had three frames of the dummy at 45.8% and four at
    /// about 30%, so the bound is a quarter.
    private static final double MAX_ENTITY_SCREEN_COVERAGE = 0.25;

    /// Blocks from the camera within which a projectile counts as just fired by the player.
    private static final double OUTGOING_PROJECTILE_RANGE = 2.0;

    /// How far outside a particle quad the inverse bilinear lookup may land and still count the
    /// cell. The raster samples cell centres, so a small margin absorbs rounding at the edges.
    private static final double QUAD_UV_MARGIN = 0.01;

    /// Newton steps for the inverse bilinear lookup. Three iterations already land far inside a
    /// cell for the near-planar quads the renderer draws; the extra steps are cheap and keep the
    /// lookup inside the margin at the lens.
    private static final int BILINEAR_ITERATIONS = 6;

    /// Residual and Jacobian bounds that stop the Newton iteration and reject a singular quad.
    private static final double BILINEAR_EPSILON = 1.0E-12;

    /// UV tolerance when matching a quad's atlas rectangle to one sprite, and when deciding whether
    /// the sprite's UV span is usable.
    private static final double SPRITE_UV_TOLERANCE = 1.0E-4;

    /// Server ticks allowed for every input of a half to reach the target before the check fails.
    private static final int INPUT_WAIT_TICKS = 60;

    /// The frame's coverage is rasterised onto this grid, in cells across and down: a quarter of
    /// the frame is thirteen and a half rows of one or twenty-four columns of the other, far finer
    /// than the bound needs to be.
    private static final int COVERAGE_GRID_WIDTH = 96;

    private static final int COVERAGE_GRID_HEIGHT = 54;

    /// The frame's coverage cells, marked with the frame's epoch rather than cleared: the raster
    /// runs on the render thread once per drawn frame, so one scratch grid and one epoch serve
    /// every frame.
    private static final int[] COVERAGE_GRID = new int[COVERAGE_GRID_WIDTH * COVERAGE_GRID_HEIGHT];

    private static int coverageEpoch;

    /// The last coverage over {@link #MAX_ENTITY_SCREEN_COVERAGE} since the last frame check, or
    /// null when no frame's entities and particles covered more than that.
    private static volatile String LAST_FRAME_VIOLATION;

    private static final int NO_SKELETON = -1;

    /// An entity id no entity has, to track a skeleton the client does not have.
    private static final int UNUSED_ENTITY_ID = Integer.MAX_VALUE;

    private static final int FRAME_OK = 0;
    private static final int FRAME_CORNER_OUT = 1;
    private static final int FRAME_ENTITY_MISSING = 2;
    private static final int FRAME_CAMERA_DISTORTED = 3;
    private static final int FRAME_NOT_CHECKED = 4;

    /// Numbers of the first cut-off corner: its x, y, z from the camera, then x and y of the frame
    /// and w after the projection.
    private static final int SKELETON_FAULT_NUMBER_COUNT = 6;

    /// How much view bob the camera may have before the framing check stops vouching for its
    /// projection. With bob b the view shifts at most b blocks (x by half of it, y by all of it)
    /// and tilts at most 5 b degrees ({@code GameRenderer.java:361-373}), so this leaves 0.001
    /// blocks and 0.005 degrees.
    private static final float CAMERA_BOB_EPSILON = 0.001F;

    /// Ticks the framing negative cases wait for the client to draw a frame.
    private static final int FRAMING_REJECT_TICKS = 3;

    /// How far from the recorder the negative cases put a skeleton: behind it, and to its side
    /// {@link #SKELETON_DISTANCE} ahead, where the picture is a few blocks wide.
    private static final double FRAMING_REJECT_BLOCKS = 12.0;

    /// The client entity id of the skeleton whose frames the check follows, or {@link
    /// #NO_SKELETON}. Set once the client has the skeleton, cleared when its half ends.
    private static volatile int SKELETON_TRACKED_ID = NO_SKELETON;

    /// The first thing wrong with a frame of the tracked skeleton ({@code FRAME_*}), or {@link
    /// #FRAME_OK}. The render thread writes {@link #SKELETON_FAULT_NUMBERS} before it and checks no
    /// further frame once it is set.
    private static volatile int SKELETON_FRAME_FAULT = FRAME_OK;

    /// How many frames the check has looked at since the tracking started.
    private static volatile int SKELETON_FRAMES_CHECKED;

    private static final double[] SKELETON_FAULT_NUMBERS = new double[SKELETON_FAULT_NUMBER_COUNT];

    /// The models {@link #modelFaces} measures. They are baked once per model set rather than per
    /// frame, and re-baked when the client swaps its model set at a resource reload ({@code
    /// ModelManager}).
    private static final Map<ModelLayerLocation, ModelPart> MODELS = new HashMap<>();

    private static Object modelsOwner;

    /// Scratch vertices for the coverage raster, render thread only: a polygon clipped at the near
    /// plane gains at most one vertex per clipped edge, and the quads and model faces the raster
    /// reads have four.
    private static final int MAX_RASTER_VERTICES = 8;

    private static final double[] RWX = new double[MAX_RASTER_VERTICES];
    private static final double[] RWY = new double[MAX_RASTER_VERTICES];
    private static final double[] RWZ = new double[MAX_RASTER_VERTICES];
    private static final double[] RNX = new double[MAX_RASTER_VERTICES];
    private static final double[] RNY = new double[MAX_RASTER_VERTICES];
    private static final double[] RIW = new double[MAX_RASTER_VERTICES];
    private static final double[] RPA = new double[MAX_RASTER_VERTICES];
    private static final double[] RPB = new double[MAX_RASTER_VERTICES];

    /// The four unclipped projected corners of one particle quad, kept for the UV lookup: clipping
    /// changes the raster polygon but must not change which sprite pixel a cell samples.
    private static final double[] QSX = new double[4];

    private static final double[] QSY = new double[4];

    /// Scratch matrix, projection and bilinear result, reused every frame and every cell.
    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();

    /// Scratch for projecting a skeleton's corners, render thread only.
    private static final Vector4f SKELETON_CORNER = new Vector4f();

    private static final Vector4f PROJECTED = new Vector4f();
    private static final double[] UV_RESULT = new double[2];

    /// Render-thread scratch for the model and box faces the check rasterises. The lists are
    /// cleared per item; the immutable Vec3 snapshots still have to be rebuilt because Vec3 has no
    /// setter.
    private static final PoseStack POSE = new PoseStack();

    private static final Vector3f TRANSFORMED = new Vector3f();
    private static final List<Vec3[]> MODEL_FACES = new ArrayList<>();
    private static final List<Vec3[]> BOX_FACES = new ArrayList<>();

    private static final double[] UV_SPAN = new double[4];
    private static final QuadShape QUAD_SHAPE = new QuadShape();

    /// One particle quad's corners and UV parameters as {@code buildLayer} emits them, render
    /// thread only.
    private static final double[] QX = new double[4];

    private static final double[] QY = new double[4];
    private static final double[] QZ = new double[4];
    private static final float[] QU = new float[4];
    private static final float[] QV = new float[4];

    /// The reflected sprite list of each particle atlas, keyed by the atlas object so a reload
    /// binds a fresh list. Null when the lookup failed once: the sprites are then treated opaque.
    private static final Map<
                    net.minecraft.client.renderer.texture.TextureAtlas,
                    List<net.minecraft.client.renderer.texture.TextureAtlasSprite>>
            ATLAS_SPRITES = new HashMap<>();

    private static boolean atlasSpritesBroken;

    /// The reflected image of each sprite the raster samples, keyed by the sprite contents.
    private static final Map<
                    net.minecraft.client.renderer.texture.SpriteContents,
                    com.mojang.blaze3d.platform.NativeImage>
            SPRITE_IMAGES = new HashMap<>();

    private static boolean spriteImagesBroken;

    /// The health the current half's last caption showed, for {@link #requireLastCaptionShown}.
    private static volatile Float LAST_CAPTION_HEALTH;

    private static final int ARENA_Y = 64;
    private static final double RANGE_X = -6.5D;
    private static final Vec3 MELEE_STAND = new Vec3(0.5, ARENA_Y, 1.5);
    private static final Vec3 MELEE_TARGET = new Vec3(0.5, ARENA_Y, 4.5);

    /// Blocks from the middle of the body to the neck, where the melee stages aim.
    private static final double NECK_ABOVE_CHEST = 0.45;

    private static final Vec3 RANGE_STAND = new Vec3(RANGE_X, ARENA_Y, 0.5);
    private static final Vec3 RANGE_TARGET = new Vec3(RANGE_X, ARENA_Y, 4.5);
    private static final Vec3 FIREWORK_TARGET = new Vec3(RANGE_X, ARENA_Y, 8.5);
    private static final Vec3 LOYALTY_STAND = new Vec3(RANGE_X, ARENA_Y, 2.0);

    /// Elevated camera stand overlooking the 3x4 effects grid so every target and name tag in the
    /// back rows sits cleanly above the rows in front.
    private static final int EFFECTS_STAND_BLOCK_X = 0;

    private static final int EFFECTS_STAND_BLOCK_Z = -4;
    private static final int EFFECTS_STAND_HEIGHT = 7;
    private static final Vec3 EFFECTS_STAND =
            new Vec3(
                    EFFECTS_STAND_BLOCK_X + 0.5,
                    ARENA_Y + EFFECTS_STAND_HEIGHT,
                    EFFECTS_STAND_BLOCK_Z + 0.5);
    private static final Vec3 EFFECTS_VIEW = new Vec3(0.5, ARENA_Y + 0.6, -14.5);
    private static final int EFFECT_GRID_ROWS = 3;
    private static final int EFFECT_GRID_COLUMNS = 4;
    private static final int EFFECT_GRID_FIRST_COL_X = -6;
    private static final int EFFECT_GRID_COL_STEP = 4;
    private static final int EFFECT_GRID_FRONT_ROW_Z = -11;
    private static final int EFFECT_GRID_ROW_STEP = 4;
    private static final int EFFECT_CELL_HALF_SIZE = 1;
    private static final double EFFECT_GRID_TOLERANCE = 0.05;

    /// Top of a cactus's collision box ({@code CactusBlock.java:28} in 26.3: {@code
    /// Block.column(14.0, 0.0, 15.0)}): standing at this height keeps the dummy centred on its grid
    /// cell while triggering {@code CactusBlock#entityInside} every tick.
    private static final double CACTUS_COLLISION_HEIGHT = 15.0 / 16.0;

    /// The title of the effects scene and its overview: the scene holds the damage effects and the
    /// hunger, healing and poison cloud ones.
    private static final String EFFECTS_TITLE = "Damage, hunger and healing effects";

    /// Where the effects scene's targets sit in its target list, after the twelve it shows comes
    /// the poison cloud's entity.
    private static final int FREEZING_INDEX = 4;

    private static final int DRYING_INDEX = 6;
    private static final int STARVING_INDEX = 8;
    private static final int REGENERATION_INDEX = 9;
    private static final int SATURATED_INDEX = 10;
    private static final int CLOUD_INDEX = 12;

    /// Shallow recessed water trough for Riptide, east of the splash pillar and clear of the
    /// knockback lane. Feet sit in water at {@code ARENA_Y - 1} while eyes stay above the surface.
    private static final int RIPTIDE_CENTER_X = 20;

    private static final int RIPTIDE_POOL_HALF_WIDTH = 1;
    private static final int RIPTIDE_POOL_START_Z = 0;
    private static final int RIPTIDE_POOL_END_Z = 8;
    private static final int RIPTIDE_APRON_MARGIN = 2;
    private static final Vec3 RIPTIDE_STAND = new Vec3(RIPTIDE_CENTER_X + 0.5, ARENA_Y - 1, 1.5);
    private static final Vec3 RIPTIDE_TARGET = new Vec3(RIPTIDE_CENTER_X + 0.5, ARENA_Y - 1, 5.5);

    /// The knockback lane: a floor of one-block white and black bands along +Z, east of the splash
    /// pillar, with the player at its start and a target {@code distance} blocks in front.
    private static final double KNOCK_X = 30.5;

    private static final Vec3 KNOCK_STAND = new Vec3(KNOCK_X, ARENA_Y, 0.5);
    private static final int KNOCK_LANE_HALF_WIDTH = 2;
    private static final int KNOCK_LANE_START_Z = -4;
    private static final int KNOCK_LANE_END_Z = 36;

    /// How far a case's target stands from the player. A sword reaches 3 blocks and the target
    /// moves away from its first hit, so the sword's target stands close. There is no rocket
    /// knockback stage: a rocket's burst pushes the target away from the burst point, not along the
    /// line of fire, so after the first rocket the target has left the line and the next rockets
    /// miss it.
    private static final double SWORD_KNOCK_DISTANCE = 1.4;

    private static final double RANGE_KNOCK_DISTANCE = 4.0;

    /// Hits or shots of a knockback stage. A second one lands {@link #SAME_KEY_GAP_TICKS} ticks
    /// after the first, inside vanilla's {@link #VANILLA_WINDOW_TICKS}, so with the rules off it
    /// does not push. A third would land after the window and push again.
    private static final int KNOCK_SHOTS = 2;

    /// Ticks a knockback stage waits after its last hit for the target to come to rest.
    private static final int KNOCK_SLIDE_TICKS = 80;

    /// Blocks a tick a target may still move at and count as at rest.
    private static final double KNOCK_REST_SPEED = 0.01;

    /// Ticks a knockback stage holds the target's final distance on screen.
    private static final int KNOCK_HOLD_TICKS = 10;

    /// How many times as far the target must be pushed with the rule on.
    private static final double KNOCK_MIN_GAIN = 1.2;

    /// A potion thrown at 0.5 blocks a tick (ThrowablePotionItem.java:26 in the 26.3 sources) under
    /// a gravity of 0.05 a tick (AbstractThrownPotion.java:45-47) breaks only about five blocks
    /// out, and its splash scales Harming by how close each entity's box comes to it, the thrower's
    /// included (ThrownSplashPotion.java:45-56). From this pillar three blocks up the thrower still
    /// sits just inside the four-block reach, but at a scale under 1/12, so the harm rounds to 0
    /// (HealOrHarmMobEffect.java:40) and Player#hurtServer drops it without a hurt
    /// (Player.java:701). Each splash half asserts the thrower ends it unhurt. The pillar stands
    /// east of the arena, behind or beside the camera of every other scene.
    private static final Vec3 SPLASH_STAND = new Vec3(14.5, ARENA_Y + 3, 0.5);

    private static final Vec3 SPLASH_TARGET = new Vec3(9.5, ARENA_Y, 0.5);

    /// A weapon target survives both halves of its scenario, so no death message lands in the film.
    private static final float WEAPON_TARGET_HEALTH = 200.0F;

    /// An effect target is healthy enough to keep showing numbers for the whole scenario.
    private static final float EFFECT_TARGET_HEALTH = 300.0F;

    /// Effect targets face +Z, towards the camera south of their row.
    private static final float EFFECT_TARGET_YAW = 0.0F;

    private static final int READING_TICKS = 14;

    /// Ticks the title card is on screen before the stage that follows it starts. The first action
    /// follows the card by half a second ({@link #GAP_TICKS}): this wait, the {@link
    /// ClientGameTestStages#STAGE_TAIL_TICKS} the card's marker keeps the scene as it is, and the
    /// ticks the first half needs to reach its first attack.
    private static final int TITLE_CARD_TICKS = 8;

    /// Half a second at 20 ticks a second: the pause the owner asked for from the title to the
    /// first action, between the two cases of a scenario and between scenarios. The film cuts a
    /// stage at its end marker plus 0.12 s of trail (trim_stages.py, TRAIL) and starts the next one
    /// at its caption, so the pause is {@link #END_TAIL_TICKS} after the last change, the trail,
    /// and the ticks the next stage takes to its first action.
    private static final int GAP_TICKS = SharedConstants.TICKS_PER_SECOND / 2;

    /// Ticks the last change of a case stays on screen before its end marker. R2 needs at least
    /// {@link ClientGameTestStages#STAGE_TAIL_TICKS}.
    private static final int END_TAIL_TICKS = 8;

    /// The damage per second the captions show is the damage of the last second.
    private static final int DPS_WINDOW_TICKS = SharedConstants.TICKS_PER_SECOND;

    /// How long an overview of a pair stays up: the pacing rule's reading time for its four lines
    /// (0.5 s and 0.5 s a line, {@code StepPacing.holdTicks}).
    private static final int OVERVIEW_TICKS = 50;

    /// Ticks the client holds a spear before its own stab gate is read. The accelerated delay is
    /// 2.3 ticks, so the gate accepts the stab well inside this. The vanilla 23-tick delay would
    /// still refuse it.
    private static final int SPEAR_GATE_TICKS = 8;

    /// How many ticks the caption's health numbers may lag the server's: a number that changes on a
    /// tick must be on the client's HUD within this many ticks.
    private static final int CAPTION_LAG_TICKS = 2;

    /// How far a client's effect duration may sit from the server's. The check gives the client a
    /// duration 200 ticks above the server's, which is ten times this tolerance and twice the 100
    /// ticks the client burns over the ten-tick wait, so only a resend can bring it back. The read
    /// is taken one tick after a resend, when the client has just applied it.
    private static final int EFFECT_SYNC_TOLERANCE_TICKS = 20;

    private static final String AIR_OBJECTIVE = "accelerateddamage_air";

    /// Regeneration II, the regeneration of a strong potion of regeneration (Potions.java:87-88 in
    /// the 26.3 sources).
    private static final int REGENERATION_AMPLIFIER = 1;

    /// Long enough to outlast a half with the rules on, which burn ten ticks of it every tick. The
    /// speed effect the client-duration check reads uses the same length.
    private static final int REGENERATION_TICKS = 1200;

    /// Ticks between two presses of the same key. The overlay needs 3 ticks to draw a release,
    /// fully dark ({@code ClientGameTestPlayerActions.RELEASED_GAP_TICKS}), and a press lasts a
    /// tick, so five leaves a dark cap between presses with a tick to spare. It stays inside the
    /// {@link #VANILLA_WINDOW_TICKS} ticks in which vanilla ignores a second hit, so the rule off
    /// still shows that a quick follow-up does nothing.
    private static final int SAME_KEY_GAP_TICKS = 5;

    /// A bow is drawn on one tick and released on the next. The server's synced "using an item"
    /// flag for that draw reaches the client a tick after the release and starts the use again on
    /// the client (LocalPlayer.java:596-606 in the 26.3 sources), which swallows a use press in
    /// that tick. The next draw therefore starts a tick later.
    private static final int BOW_PRESS_TICKS = 1;

    /// A hotbar shot is two presses: the hotbar key, then the use key.
    private static final int HOTBAR_PRESS_TICKS = 2;

    /// Vanilla's damage cooldown: a full hit sets it to 20, and while it is above 10 a later hit
    /// only deals what exceeds the last one (LivingEntity.java:1219-1232 in the 26.3 sources).
    private static final int VANILLA_WINDOW_TICKS = 10;

    /// Float slack when comparing a health drop with the damage amount that caused it.
    private static final float HIT_DAMAGE_EPSILON = 0.001F;

    private static final int MELEE_HITS = 8;

    /// Mace swings in a Breach stage: forty ticks, two seconds at the game's 20 ticks a second.
    private static final int MACE_SWINGS = 8;

    private static final int MACE_BREACH_LEVEL = 4;
    private static final int MACE_DENSITY_LEVEL = 5;

    /// Wind Burst I ({@code knockbackMultiplier = 1.2F}, {@code Enchantments.java:1220} in 26.3)
    /// launches the player after a smash. Under a low ceiling the launch ends in a bump and the
    /// next smash comes a few ticks later, far inside the mace's 33.3-tick vanilla cooldown ({@code
    /// MaceItem.java:42}), so vanilla's follow-up smashes are weak and have no critical hit ({@code
    /// Player.java:951, 961}) while {@code faster_effect_ticking} keeps the bar full.
    private static final int MACE_WIND_BURST_LEVEL = 1;

    /// Unenchanted mace deals 1.56 against full diamond armour (20 armour, 8 toughness, {@code
    /// CombatRules.java:16-32}); Breach IV deals 5.16.
    private static final float MACE_BREACH_MIN_FIRST_HIT = 4.0F;

    /// The roofed bay of the Density V and Wind Burst scene, east of the knockback lane: the player
    /// smashes from under a ceiling, so Wind Burst's launch ends against it and the next smash
    /// starts from the lowest fall the enchantment allows.
    private static final int ROOF_BAY_X = 44;

    private static final Vec3 ROOF_TARGET = new Vec3(ROOF_BAY_X + 0.5, ARENA_Y, 4.5);

    /// A block and a bit from the dummy, close enough that every point of the short fall is in
    /// reach.
    private static final Vec3 ROOF_STAND = new Vec3(ROOF_BAY_X + 0.5, ARENA_Y, 3.3);

    /// Blocks from the floor to the underside of the ceiling.
    private static final int ROOF_HEIGHT = 5;

    /// How near the ceiling the player's head must come in a cycle to count as a bump.
    private static final double ROOF_BUMP_MARGIN = 0.3;

    /// The shortest fall that makes a smash attack ({@code MaceItem.java:30}).
    private static final float MIN_SMASH_FALL = MaceItem.SMASH_ATTACK_FALL_THRESHOLD;

    /// Blocks of fall short of a smash attack at which the stage opens.
    private static final float SMASH_LEAD_FALL = 0.5F;

    private static final int MACE_SMASH_COUNT = 4;
    private static final int MACE_SMASH_WAIT_TICKS = 60;
    private static final int MACE_COOLDOWN_FILL_TIMEOUT_TICKS = 45;

    /// The first smash of a half falls 1.5 blocks at least and deals at least 1 + 5 + 4 * 1.5 + 2.5
    /// * 1.5 = 15.75 before any critical hit: {@code MaceItem.java:92-105}, {@code
    ///   Enchantments.java:1180} in 26.3.
    private static final float MACE_SMASH_MIN_FIRST_DAMAGE = 15.0F;

    private static final float MACE_SMASH_MIN_MOD_GAIN = 10.0F;

    private static final int TRIDENT_IMPALING_LEVEL = 5;
    private static final int TRIDENT_LOYALTY_LEVEL = 3;
    private static final int TRIDENT_CHANNELING_LEVEL = 1;
    private static final int TRIDENT_RIPTIDE_LEVEL = 3;
    private static final float TRIDENT_TARGET_YAW = 180.0F;

    /// Impaling V adds 12.5 damage to the trident's 8.0 base against aquatic mobs ({@code
    /// Enchantments.java:970}, {@code ThrownTrident.java:122-126}).
    private static final float IMPALING_MIN_HIT_DAMAGE = 20.0F;

    private static final int LOYALTY_THROWS = 6;
    private static final float CHANNELING_TARGET_HEALTH = 500.0F;

    /// What the Channeling cases count and call it: the trident and the lightning bolt it summons.
    /// The burning the bolt leaves is not a hit and is not counted.
    private static final String CHANNELING_NOUN = "trident and bolt hits";

    private static final int WEATHER_DURATION_TICKS = 6000;
    private static final int WEATHER_SYNC_WAIT_TICKS = 20;
    private static final int FIRE_CLEAR_RADIUS = 3;
    private static final int CHANNELING_BOLT_WAIT_TICKS = 4;

    /// One tick past {@code TridentItem.THROW_THRESHOLD_TIME} (10, {@code TridentItem.java:32, 65})
    /// so both client and server agree the Riptide hold reached the threshold.
    private static final int RIPTIDE_HOLD_TICKS = TridentItem.THROW_THRESHOLD_TIME + 1;

    private static final int RIPTIDE_LAUNCHES = 2;
    private static final int RIPTIDE_HIT_WAIT_TICKS = 25;
    private static final int RIPTIDE_CHARGE_WAIT_TICKS = 40;
    private static final double RIPTIDE_MIN_TRAVEL_BLOCKS = 1.5;

    private static final int BOW_SHOTS = 8;

    private static final int HOTBAR_SHOTS = 8;

    /// Thorns III, the enchantment's top level (thorns.json, max_level 3).
    private static final int THORNS_LEVEL = 3;

    /// Thorns' lowest chance, at level 1 (thorns.json, base 0.15).
    private static final float THORNS_LOWEST_CHANCE = 0.15F;

    /// The seed that makes a landed hit always set Thorns off. Thorns rolls its chance on the
    /// level's random source ({@code Enchantment.java:462-472} builds the context with no seed,
    /// {@code LootContext.java:139-143} then takes {@code Level.getRandom()}, and {@code
    /// LootItemRandomChanceCondition.test} draws one float from it), and its damage on the
    /// attacker's own source ({@code DamageEntity.apply}). Seeding both with the first seed whose
    /// first float is under the lowest chance makes the roll succeed at any level and the damage 1
    /// to 1.6.
    private static final long THORNS_SEED = firstSeedRollingBelow(THORNS_LOWEST_CHANCE);

    private static long firstSeedRollingBelow(final float ceiling) {
        long seed = 0L;
        while (RandomSource.create(seed).nextFloat() >= ceiling) {
            seed++;
        }
        return seed;
    }

    /// Blocks between the dummy and the skeleton that shoots it.
    private static final double SKELETON_DISTANCE = 3.0;

    /// How far behind the dummy, from the camera, the skeleton stands. The backdrop wall is a block
    /// thick from z 5 and the dummy stands at z 4.5, so a 0.6 block wide skeleton can stand no
    /// further back than 0.2 blocks behind it without being in the wall. This puts it as far from
    /// the camera, and so as near the middle of the frame, as the arena allows.
    private static final double SKELETON_BEHIND_DUMMY_BLOCKS = 0.19;

    /// How far inside the frame's edge a skeleton's whole bounding box must stay, as a share of the
    /// half-frame (the frame spans -1 to 1 after the projection's divide).
    private static final float SKELETON_FRAME_MARGIN = 0.05F;

    /// The longest a skeleton half shoots. The vanilla half ends as soon as its second arrow has
    /// hit, so it has no idle time after its last change: the second arrow hit 80 to 95 ticks after
    /// the stage opened in the round 14 takes, and the skeleton's 60 tick interval puts the third a
    /// minute later. The half with the rule on shoots the whole window.
    private static final int SKELETON_HALF_TICKS = 120;

    /// Arrows the skeleton must land on the dummy with vanilla's pace: its attack interval is 40
    /// ticks and a draw takes 20 ({@code AbstractSkeleton.java:155-157}), so one arrow is 60 ticks
    /// and a half has to be long enough for two.
    private static final int SKELETON_MIN_VANILLA_ARROWS = 2;

    private static final StageOptions SKELETON_STAGE = StageOptions.DEFAULT.withLiveCaption();

    /// The skeleton must shoot at least this many times as many arrows with the rules on.
    private static final int SKELETON_MIN_SPEEDUP = 3;

    private static final double STAND_DRIFT_BLOCKS = 0.25;

    /// A filmed half lasts about two seconds.
    private static final int HALF_TICKS = 40;

    /// A filmed half: it runs at least {@link #HALF_TICKS} ticks, and its caption is the hit
    /// counter, so it changes while the half runs.
    private static final StageOptions HALF_STAGE =
            StageOptions.atLeast(HALF_TICKS).withLiveCaption();

    /// A stage whose caption is a running number, such as how far a target has been pushed.
    private static final StageOptions LIVE_STAGE = StageOptions.DEFAULT.withLiveCaption();

    /// Where an off-stage dummy waits: far outside the recording player's view distance, so a dummy
    /// placed in a scene is a new entity on the client, its body built facing the rotation sent
    /// with it (LivingEntity.recreateFromPacket, LivingEntity.java:4009 in the 26.3 sources; see
    /// createDummy). A dummy moved while in view keeps the body turn of that move instead
    /// (LivingEntity.java:2791-2812), so it would face away from the camera or stand sideways.
    private static final Vec3 PARKING = new Vec3(0.5, 200.0, 400.5);

    /// Ticks a scene's targets are in place before its marker, so flames, effect particles and the
    /// poison cloud are already drawn on the stage's first frame.
    private static final int SCENE_SETTLE_TICKS = 10;

    /// How far a player-shaped target's body and head may turn from its server yaw.
    private static final float YAW_TOLERANCE_DEGREES = 10.0F;

    /// How far a target's yaw may point from the camera: the outer targets of a row stand up to 42
    /// degrees off the camera's line of sight.
    private static final float CAMERA_TOLERANCE_DEGREES = 50.0F;

    /// Every dummy is created before the client joins, so no join line can ever reach a filmed
    /// frame. Each one always faces the same way, parked or shown: the weapon dummies face the
    /// player north of them, the splash dummy faces the thrower east of it, and the effect dummies
    /// face the camera south of them.
    private static final Map<String, Float> DUMMY_YAWS = dummyYaws();

    private static Map<String, Float> dummyYaws() {
        final Map<String, Float> yaws = new LinkedHashMap<>();
        for (String name :
                List.of(
                        "MeleeDummy",
                        "BowDummy",
                        "CrossbowDummy",
                        "FireworkDummy",
                        "TridentDummy")) {
            yaws.put(name, 180.0F);
        }
        yaws.put("SplashDummy", -90.0F);
        for (String name :
                List.of(
                        "Fire",
                        "Lava",
                        "Poison",
                        "Wither",
                        "Freezing",
                        "Cactus",
                        "Drowning",
                        "Starving",
                        "Regeneration",
                        "Saturated",
                        "PoisonCloud")) {
            yaws.put(name, EFFECT_TARGET_YAW);
        }
        return yaws;
    }

    private static final Map<String, Integer> DUMMIES = new LinkedHashMap<>();

    private static final Map<UUID, TrackedTarget> TRACKED = new LinkedHashMap<>();

    /// The anchors of the targets in {@link #TRACKED}, published for the client thread, which must
    /// not read the map while the server thread changes it.
    private static volatile Map<UUID, Vec3> TRACKED_ANCHORS = Map.of();

    private static boolean listenersRegistered;

    /// The game tick the server is on, set at the start of every server tick.
    private static volatile int serverTick;

    /// Whether the stage being filmed is a projectile stage seen from the player's own eyes: the
    /// projectile the player fires is then left out of the frame coverage.
    private static volatile boolean firstPersonProjectiles;

    /// Whether the stage being filmed is the first-person Wind Burst scene. A smash starts a gust
    /// of particles around the player's own feet, and from the player's eyes that gust is drawn
    /// across the lens for a few ticks: it is the effect the scene shows, not a body in the way, so
    /// the frame coverage leaves particles out there. Entities still count.
    private static volatile boolean firstPersonGust;

    /// The sprites of the crit particle, which an arrow drawn in full trails behind it ({@code
    /// AbstractArrow.java:226-238} in the 26.3 sources). A particle quad reaches the frame check
    /// without its particle or its type ({@code QuadParticleRenderState.java:20-39} keeps only
    /// position, rotation, size, UV and colour), so the check knows a quad by its sprite. That
    /// names the crit particle only while no other particle type draws these sprites, which the
    /// preflight proves from every particle description ({@link #critSpriteFailure}). In a
    /// projectile stage seen from the player's eyes the quads on these sprites are the trail of the
    /// player's own arrow, and the frame coverage leaves them out. Every other particle still
    /// counts.
    private static volatile Set<Identifier> critSprites = Set.of();

    /// The motion each dummy's connection was sent by a hit, to apply at the start of its next
    /// tick. See {@link #createDummy}.
    private static final Map<Integer, Vec3> PENDING_MOTION = new ConcurrentHashMap<>();

    /// The log of the half being filmed, or {@code null} between halves. Written on the server
    /// thread only.
    private static volatile HitLog hitLog;

    /// Targets whose food bar and saturation are topped up before every tick of theirs, so natural
    /// regeneration from saturation never runs dry inside a half. Server thread only.
    private static final Set<Integer> FED = new HashSet<>();

    /// The heal log of every healing target in the half being filmed, by entity id. Server thread
    /// only.
    private static final Map<Integer, HealLog> HEAL_LOGS = new LinkedHashMap<>();

    /// A fake player the showcase keeps ticking, with the position to hold it at (or {@code null}
    /// to let knockback move it) and the text its name tag shows.
    private record TrackedTarget(UUID id, String name, Vec3 anchor) {}

    /// The server's record of one healing target in one filmed half: every tick on which the
    /// target's own tick raised its health, the health it gained in all, and, for a healer that
    /// heals from an effect, the effect's remaining duration when the half opened and closed.
    private static final class HealLog {
        private final int openTick;
        private final List<Integer> healTicks = new ArrayList<>();
        private float healed;
        private int closeTick;
        private int durationOpen = -1;
        private int durationClose = -1;
        private int amplifier;

        private HealLog(final int openTick) {
            this.openTick = openTick;
        }

        private int ticks() {
            return this.closeTick - this.openTick;
        }

        private float healPerStep() {
            return this.healTicks.isEmpty() ? 0.0F : this.healed / this.healTicks.size();
        }

        /// Heals per tick, from the ticks between the half's first and last heal. Needs two heals.
        private double stepsPerTick() {
            return (this.healTicks.size() - 1)
                    / (double) (this.healTicks.getLast() - this.healTicks.getFirst());
        }

        @Override
        public String toString() {
            return String.format(
                    Locale.ROOT,
                    "healed=%.1f ticks=%d duration=%d>%d healTicks=%s",
                    this.healed,
                    this.ticks(),
                    this.durationOpen,
                    this.durationClose,
                    this.healTicks.stream().map(tick -> tick - this.openTick).toList());
        }
    }

    /// One hit that reached the target: the game tick, the damage amount the game offered before
    /// the cooldown and armour, whether it arrived inside the target's damage cooldown, and the
    /// target's health before the hit and before whatever reached it next.
    private static final class Hit {
        private final int tick;
        private final float amount;
        private final boolean inCooldown;
        private final float before;
        private float after;

        private Hit(
                final int tick, final float amount, final boolean inCooldown, final float before) {
            this.tick = tick;
            this.amount = amount;
            this.inCooldown = inCooldown;
            this.before = before;
            this.after = before;
        }

        private float damage() {
            return this.before - this.after;
        }
    }

    /// The server's record of one filmed half: the game tick of every attack and every projectile
    /// of the recorded player, and every hit on the target.
    private static final class HitLog {
        private final String stage;
        private final int playerId;
        private final int targetId;
        private final int openTick;
        private final List<Integer> inputTicks = new ArrayList<>();
        private final List<Hit> hits = new ArrayList<>();
        private final List<Hit> tridentHits = new ArrayList<>();
        private int closeTick;
        private float finalHealth;
        private final boolean thorns;
        private int thornsHits;
        private float thornsDamage;
        private float attackerLowest = Float.MAX_VALUE;
        private int misdirectedShots;
        private int lightningBolts;

        private HitLog(
                final String stage,
                final int playerId,
                final int targetId,
                final int openTick,
                final boolean thorns) {
            this.stage = stage;
            this.playerId = playerId;
            this.targetId = targetId;
            this.openTick = openTick;
            this.thorns = thorns;
        }

        private void hit(
                final int tick,
                final float amount,
                final boolean inCooldown,
                final float health,
                final boolean trident) {
            this.finishLastHit(health);
            final Hit record = new Hit(tick, amount, inCooldown, health);
            this.hits.add(record);
            if (trident) {
                this.tridentHits.add(record);
            }
        }

        private void close(final int tick, final float health) {
            this.finishLastHit(health);
            this.closeTick = tick;
            this.finalHealth = health;
        }

        /// The target's health when the half closed, which is what its last caption must show.
        private float finalHealth() {
            return this.finalHealth;
        }

        private void finishLastHit(final float health) {
            if (!this.hits.isEmpty()) {
                this.hits.getLast().after = health;
            }
        }

        private int minGap() {
            int min = Integer.MAX_VALUE;
            for (int index = 1; index < this.inputTicks.size(); index++) {
                min = Math.min(min, this.inputTicks.get(index) - this.inputTicks.get(index - 1));
            }
            return min;
        }

        private int maxGap() {
            int max = 0;
            for (int index = 1; index < this.inputTicks.size(); index++) {
                max = Math.max(max, this.inputTicks.get(index) - this.inputTicks.get(index - 1));
            }
            return max;
        }

        private int landed() {
            return (int) this.hits.stream().filter(hit -> hit.damage() > 0.0F).count();
        }

        /// One line the take's log keeps, for the cadence table of the report.
        private String describe() {
            final StringBuilder line = new StringBuilder("AD_TICKLOG ");
            line.append(this.stage)
                    .append(" inputs=")
                    .append(this.inputTicks.size())
                    .append(" minGap=")
                    .append(this.minGap())
                    .append(" maxGap=")
                    .append(this.maxGap())
                    .append(" hits=")
                    .append(this.hits.size())
                    .append(" landed=")
                    .append(this.landed())
                    .append(" inputTicks=")
                    .append(this.inputTicks)
                    .append(" hitTicks=[");
            for (int index = 0; index < this.hits.size(); index++) {
                final Hit hit = this.hits.get(index);
                if (index > 0) {
                    line.append(", ");
                }
                line.append(hit.tick)
                        .append(':')
                        .append(health(hit.before))
                        .append('>')
                        .append(health(hit.after))
                        .append(" of ")
                        .append(health(hit.amount))
                        .append(hit.inCooldown ? " in cooldown" : "");
            }
            return line.append(']').toString();
        }
    }

    /// Puts one effect scenario's targets in place for one half, with fresh health and effects.
    /// {@code previous} holds the ids of the first half's targets, or is empty in the first half.
    @FunctionalInterface
    private interface IEffectSetup {
        List<Integer> place(MinecraftServer server, List<Integer> previous);
    }

    /// What a scene starts at its marker: the timers its curve is measured from.
    @FunctionalInterface
    private interface IEffectStart {
        void begin(MinecraftServer server, List<Integer> targets);
    }

    /// One effect scenario: its targets' names in caption order, how many of those names the
    /// caption's first line holds in place of the subject (0 when one line holds every name), which
    /// of them heal instead of taking damage (with the effect they heal from, or empty for healing
    /// from saturation), which of them vanilla may hurt by at most four health in a half, and which
    /// of them stand under water.
    private record EffectScene(
            String id,
            Vec3 stand,
            Vec3 view,
            int gridRows,
            int gridColumns,
            List<String> names,
            Map<String, Optional<Holder<MobEffect>>> healers,
            Set<String> slowInVanilla,
            Set<String> underWater,
            IEffectSetup setup,
            IEffectStart start) {}

    /// A target the client must show in place: player-shaped ones also face the camera.
    private record ShotTarget(int id, String label, Vec3 position, float yaw, boolean faces) {}

    @Override
    public void runTest(final ClientGameTestContext context) {
        registerListeners();
        final Properties serverProperties = ClientGameTestServers.flatServerProperties();
        // Fabric's test server allows one player (DedicatedServerImplUtil sets max-players to 1),
        // and every dummy joins before the recorded client, which the full server would refuse.
        serverProperties.setProperty("max-players", "40");
        // ClientGameTestServers.withDedicatedServer starts the recording before the world exists
        // and stops it after the world is gone, so this test never starts or stops it itself. The
        // arena is built in its beforeJoin hook, so no frame shows the world being built.
        ClientGameTestServers.withDedicatedServer(
                context,
                serverProperties,
                "Accelerated Damage complete showcase GameTest",
                server -> server.runOnServer(AcceleratedDamageClientGameTest::buildArena),
                server -> {
                    final int playerId;
                    Throwable original = null;
                    try {
                        playerId =
                                server.computeOnServer(
                                        current -> {
                                            preparePlayer(current);
                                            return recordingPlayerId(current);
                                        });
                        ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                        // The performance panel (fps, TPS, heap) is a diagnostic, not part of the
                        // film: the recording keeps its numbers in its metadata.
                        ClientGameTestRecorder.placePerformanceOverlay(
                                context, PerformanceOverlayPlacement.HIDDEN);
                        requireKeysOverlay(context);
                        final String spriteAlpha =
                                context.computeOnClient(
                                        AcceleratedDamageClientGameTest::spriteAlphaMappingFailure);
                        if (spriteAlpha != null) {
                            throw new AssertionError(
                                    "Expected the sprite alpha path to count an opaque particle quad: "
                                            + spriteAlpha);
                        }
                        final String critSprite =
                                context.computeOnClient(
                                        AcceleratedDamageClientGameTest::critSpriteFailure);
                        if (critSprite != null) {
                            throw new AssertionError(
                                    "Expected the crit particle's sprites in the particle atlas: "
                                            + critSprite);
                        }
                        // The film is cut to its stage markers, so the first marker has to be the
                        // first frame worth showing. The tour that loads every viewpoint runs
                        // before any marker, and the title card goes up on the melee scene, which
                        // is the first thing the film shows.
                        ClientGameTestWaits.waitForChunkWindow(context, 4, 200);
                        ClientGameTestWaits.waitForRenderSettled(context, 4, 200);
                        preloadArena(context, server, playerId);

                        recordMelee(context, server, playerId);
                        recordBow(context, server, playerId);
                        final IntFunction<ItemStack> crossbow =
                                slot -> loadedCrossbow(new ItemStack(Items.ARROW));
                        recordLoadedHotbar(
                                context,
                                server,
                                playerId,
                                "crossbow",
                                "Crossbow",
                                "Vanilla behaviour (follow-up arrows do almost nothing)",
                                "Every arrow does its full damage",
                                "CrossbowDummy",
                                RANGE_TARGET,
                                RANGE_STAND,
                                AcceleratedDamageClientGameTest::chest,
                                crossbow,
                                true,
                                hotbarKnock(
                                        "crossbow",
                                        "Crossbow",
                                        "arrow",
                                        "CrossbowDummy",
                                        RANGE_KNOCK_DISTANCE,
                                        crossbow));
                        final IntFunction<ItemStack> rocket =
                                slot -> loadedCrossbow(fireworkRocket());
                        recordLoadedHotbar(
                                context,
                                server,
                                playerId,
                                "firework",
                                "Rocket",
                                "Vanilla behaviour (follow-up rockets do almost nothing)",
                                "Every rocket does its full damage",
                                "FireworkDummy",
                                FIREWORK_TARGET,
                                RANGE_STAND,
                                AcceleratedDamageClientGameTest::chest,
                                rocket,
                                true,
                                null);
                        recordTrident(context, server, playerId);
                        requireSpearGate(context, server, playerId);
                        recordEffectScene(context, server, playerId, effectsScene());
                        // Aimed at the target's eyes, the throw's lift of 20 degrees above the
                        // view (ThrowablePotionItem.java:26) brings the potion down on its body.
                        recordLoadedHotbar(
                                context,
                                server,
                                playerId,
                                "splash",
                                "Potion",
                                "Vanilla behaviour (follow-up splashes do almost nothing)",
                                "Every splash does its full damage",
                                "SplashDummy",
                                SPLASH_TARGET,
                                SPLASH_STAND,
                                Entity::getEyePosition,
                                slot ->
                                        PotionContents.createItemStack(
                                                Items.SPLASH_POTION, Potions.HARMING),
                                false,
                                null);
                        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
                        ClientGameTestCommands.clearChat(context);
                        context.waitTicks(4);
                    } catch (Throwable failure) {
                        original = failure;
                        throw failure;
                    } finally {
                        AssertionError finalViolation = null;
                        try {
                            requireNoEntityFillsTheFrame("showcase.final");
                        } catch (AssertionError violation) {
                            finalViolation = violation;
                        } finally {
                            TRACKED.clear();
                            publishTrackedIds();
                            server.runOnServer(AcceleratedDamageClientGameTest::restoreState);
                        }
                        if (finalViolation != null) {
                            if (original != null) {
                                original.addSuppressed(finalViolation);
                            } else {
                                throw finalViolation;
                            }
                        }
                    }
                });
    }

    /// Visits every viewpoint before the film starts, so a scenario never opens on a chunk the
    /// client has not built yet. The recorder keeps running from the first frame, so a teleport
    /// later costs only a few ticks.
    private static void preloadArena(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final List<Vec3> viewpoints =
                List.of(
                        EFFECTS_STAND,
                        SPLASH_STAND,
                        RANGE_STAND,
                        RIPTIDE_STAND,
                        KNOCK_STAND,
                        ROOF_STAND);
        for (Vec3 viewpoint : viewpoints) {
            server.runOnServer(
                    current ->
                            player(current, playerId)
                                    .teleportTo(
                                            current.overworld(),
                                            viewpoint.x,
                                            viewpoint.y,
                                            viewpoint.z,
                                            Set.of(),
                                            180.0F,
                                            0.0F,
                                            false));
            context.waitTicks(6);
            ClientGameTestWaits.waitForChunkWindow(context, 3, 600);
            ClientGameTestWaits.waitForRenderSettled(context, 4, 600);
        }
    }

    private static void registerListeners() {
        if (listenersRegistered) {
            return;
        }
        ServerTickEvents.START_SERVER_TICK.register(
                AcceleratedDamageClientGameTest::tickTrackedTargets);
        // Both ends of the client tick: a target moved by a packet before the tick is put back
        // before the tick, and the frame is drawn after the tick ends.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK
                .register(AcceleratedDamageClientGameTest::pinTargetsToTheirAnchors);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
                AcceleratedDamageClientGameTest::pinTargetsToTheirAnchors);
        LevelExtractionEvents.END_EXTRACTION.register(
                AcceleratedDamageClientGameTest::recordFrameCoverage);
        AttackEntityCallback.EVENT.register(
                (player, level, hand, entity, hitResult) -> {
                    final HitLog log = hitLog;
                    if (log != null
                            && !level.isClientSide()
                            && player.getId() == log.playerId
                            && entity.getId() == log.targetId) {
                        log.inputTicks.add(serverTick);
                    }
                    return InteractionResult.PASS;
                });
        ServerEntityEvents.ENTITY_LOAD.register(
                (entity, level) -> {
                    final HitLog log = hitLog;
                    if (log == null) {
                        return;
                    }
                    if (entity instanceof LightningBolt) {
                        log.lightningBolts++;
                        return;
                    }
                    if (entity instanceof Projectile projectile
                            && projectile.getOwner() != null
                            && projectile.getOwner().getId() == log.playerId) {
                        log.inputTicks.add(serverTick);
                        if (projectile.getOwner() instanceof Mob shooter
                                && (shooter.getTarget() == null
                                        || shooter.getTarget().getId() != log.targetId)) {
                            log.misdirectedShots++;
                        }
                    }
                });
        ServerTickEvents.END_SERVER_TICK.register(
                server -> {
                    for (TargetStats stats : LIVE_STATS.values()) {
                        if (server.overworld().getEntity(stats.targetId)
                                instanceof LivingEntity target) {
                            stats.tick(target.getHealth());
                        }
                    }
                    final HitLog log = hitLog;
                    if (log != null
                            && log.thorns
                            && server.overworld().getEntity(log.playerId)
                                    instanceof LivingEntity attacker) {
                        log.attackerLowest = Math.min(log.attackerLowest, attacker.getHealth());
                    }
                });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(
                (entity, source, amount) -> {
                    final TargetStats stats = LIVE_STATS.get(entity.getId());
                    if (stats != null) {
                        stats.offer(source, hitLog == null ? 0 : hitLog.lightningBolts);
                    }
                    final HitLog log = hitLog;
                    if (log == null) {
                        return true;
                    }
                    if (entity.getId() == log.targetId) {
                        if (log.thorns
                                && source.getEntity() instanceof ServerPlayer attacker
                                && attacker.getId() == log.playerId) {
                            entity.level().getRandom().setSeed(THORNS_SEED);
                            attacker.getRandom().setSeed(THORNS_SEED);
                        }
                        log.hit(
                                serverTick,
                                amount,
                                entity.damageCooldownTime > VANILLA_WINDOW_TICKS
                                        && !source.is(DamageTypeTags.BYPASSES_COOLDOWN),
                                entity.getHealth(),
                                source.is(DamageTypes.TRIDENT));
                    } else if (log.thorns
                            && entity.getId() == log.playerId
                            && source.is(DamageTypes.THORNS)) {
                        log.thornsHits++;
                        log.thornsDamage += amount;
                    }
                    return true;
                });
        listenersRegistered = true;
    }

    /// Puts every target's client copy back on its anchor.
    ///
    /// <p>A target's model is drawn at the position lerped from its old position ({@code
    /// EntityRenderer.java:163-165} in the 26.3 sources). The client's copy of a target that was
    /// teleported into the scene interpolates from where it was, and the line it is drawn along
    /// passes through the camera, so the body fills the frame. Cancelling the interpolation alone
    /// is not enough: it freezes the copy wherever the interpolation had already moved it, which
    /// can be at the camera. The copy is put back on the anchor the server pins it to, and its old
    /// position with it, so the lerp is a point. The server's target is untouched.
    private static void pinTargetsToTheirAnchors(final Minecraft client) {
        if (client.level == null) {
            return;
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof net.minecraft.world.entity.player.Player player)) {
                continue;
            }
            final Vec3 anchor = TRACKED_ANCHORS.get(player.getUUID());
            if (anchor == null) {
                continue;
            }
            player.getInterpolation().cancel();
            player.setPos(anchor.x, anchor.y, anchor.z);
            player.setOldPosAndRot();
        }
    }

    /// The faces of an arrow's or a trident's model as its renderer draws them, relative to the
    /// camera, or null for any other entity.
    private static List<Vec3[]> modelFaces(
            final Minecraft client, final EntityRenderState state, final Vec3 eye) {
        final PoseStack pose = POSE;
        pose.setIdentity();
        pose.translate(state.x - eye.x, state.y - eye.y, state.z - eye.z);
        final ModelLayerLocation layer;
        if (state instanceof ArrowRenderState arrow) {
            // ArrowRenderer.submit's own pose (ArrowRenderer.java:23-25).
            pose.rotateDegrees(Axis.YP, arrow.yRot - 90.0F);
            pose.rotateDegrees(Axis.ZP, arrow.xRot);
            layer = ModelLayers.ARROW;
        } else if (state instanceof ThrownTridentRenderState trident) {
            // ThrownTridentRenderer.submit's own pose (ThrownTridentRenderer.java:30-31).
            pose.rotateDegrees(Axis.YP, trident.yRot - 90.0F);
            pose.rotateDegrees(Axis.ZP, trident.xRot + 90.0F);
            layer = ModelLayers.TRIDENT;
        } else {
            return null;
        }
        if (modelsOwner != client.getEntityModels()) {
            MODELS.clear();
            modelsOwner = client.getEntityModels();
        }
        final List<Vec3[]> faces = MODEL_FACES;
        faces.clear();
        MODELS.computeIfAbsent(layer, client.getEntityModels()::bakeLayer)
                .visit(
                        pose,
                        (part, _, _, cube) -> {
                            for (ModelPart.Polygon polygon : cube.polygons) {
                                final Vec3[] face = new Vec3[polygon.vertices().length];
                                for (int index = 0; index < face.length; index++) {
                                    final ModelPart.Vertex vertex = polygon.vertices()[index];
                                    final Vector3f point =
                                            part.pose()
                                                    .transformPosition(
                                                            vertex.worldX(),
                                                            vertex.worldY(),
                                                            vertex.worldZ(),
                                                            TRANSFORMED);
                                    face[index] = new Vec3(point.x, point.y, point.z);
                                }
                                faces.add(face);
                            }
                        });
        return faces;
    }

    /// Whether a render state is the projectile the player has just fired. In a stage filmed from
    /// the player's eyes ({@link #firstPersonProjectiles}) the arrow, trident or rocket leaves from
    /// the camera and its model fills the lens until it has flown clear. Nothing else in these
    /// stages shoots, so a projectile within {@link #OUTGOING_PROJECTILE_RANGE} of the camera is
    /// the player's own. Every other entity still counts.
    private static boolean isOutgoingProjectile(final EntityRenderState state, final Vec3 eye) {
        final boolean projectile =
                state instanceof ArrowRenderState
                        || state instanceof ThrownTridentRenderState
                        || state.entityType == EntityTypes.FIREWORK_ROCKET;
        if (!firstPersonProjectiles || !projectile) {
            return false;
        }
        final double dx = state.x - eye.x;
        final double dy = state.y - eye.y;
        final double dz = state.z - eye.z;
        return dx * dx + dy * dy + dz * dz <= OUTGOING_PROJECTILE_RANGE * OUTGOING_PROJECTILE_RANGE;
    }

    /// Fails a stage whose frame an entity fills more than a quarter of.
    ///
    /// <p>{@link #recordFrameCoverage} measures the render states of every frame the client draws.
    /// The check runs at every stage marker and after every shot, so a body across the lens fails
    /// the run instead of reaching the film.
    private static void requireNoEntityFillsTheFrame(final String stage) {
        final String violation = LAST_FRAME_VIOLATION;
        LAST_FRAME_VIOLATION = null;
        if (violation != null) {
            throw new AssertionError(
                    "Expected no entity to fill the frame in " + stage + ": " + violation);
        }
    }

    /// Fails if a frame since the skeleton was spawned drew any corner of its bounding box outside
    /// the picture or within {@link #SKELETON_FRAME_MARGIN} of its edge, if the client lost the
    /// skeleton, if the camera had an effect the check's projection leaves out, or if no frame was
    /// checked. Ends the tracking.
    private static void requireSkeletonInFrame(final String stage) {
        final int fault = endSkeletonTracking();
        if (fault != FRAME_OK) {
            throw new AssertionError(
                    "Expected the skeleton of "
                            + stage
                            + " to stay fully in frame: "
                            + describeFrameFault(fault));
        }
    }

    /// Stops following the skeleton and returns the first thing that was wrong with its frames
    /// ({@code FRAME_*}), {@link #FRAME_NOT_CHECKED} when the render thread checked none.
    private static int endSkeletonTracking() {
        SKELETON_TRACKED_ID = NO_SKELETON;
        final int fault = SKELETON_FRAME_FAULT;
        final int checked = SKELETON_FRAMES_CHECKED;
        SKELETON_FRAME_FAULT = FRAME_OK;
        SKELETON_FRAMES_CHECKED = 0;
        return fault == FRAME_OK && checked == 0 ? FRAME_NOT_CHECKED : fault;
    }

    private static String describeFrameFault(final int fault) {
        return switch (fault) {
            case FRAME_OK -> "nothing was wrong";
            case FRAME_CORNER_OUT ->
                    String.format(
                            Locale.ROOT,
                            "a corner at %.2f,%.2f,%.2f from the camera is at %.2f,%.2f of the"
                                    + " frame (w %.2f)",
                            SKELETON_FAULT_NUMBERS[0],
                            SKELETON_FAULT_NUMBERS[1],
                            SKELETON_FAULT_NUMBERS[2],
                            SKELETON_FAULT_NUMBERS[3],
                            SKELETON_FAULT_NUMBERS[4],
                            SKELETON_FAULT_NUMBERS[5]);
            case FRAME_ENTITY_MISSING -> "the client had no entity for it";
            case FRAME_CAMERA_DISTORTED ->
                    "the camera had hurt tilt, view bob or a portal or nausea effect, which the"
                            + " check's projection leaves out (GameRenderer.java:638-661)";
            default -> "no frame was checked";
        };
    }

    /// Checks the tracked skeleton in the frame being extracted and latches the first fault. It
    /// reads the client entity, not the render states: vanilla leaves an entity outside the frustum
    /// out of {@code entityRenderStates} ({@code LevelExtractor.java:263-303}), so a skeleton
    /// wholly off screen would never reach a check over them.
    ///
    /// <p>The projection is {@code Camera.getViewRotationProjectionMatrix}, which leaves out what
    /// {@code GameRenderer.renderLevel} multiplies in after it: hurt tilt, view bob and the portal
    /// or nausea warp ({@code GameRenderer.java:638-661}). The final matrix is built there from
    /// private state after the extraction, so this check asserts the effects are absent instead:
    /// the recorder is healed and stands still, and a frame with any of them is a fault. The frame
    /// spans -1 to 1 in each axis after the projection's divide by w, and positions are taken
    /// relative to the camera.
    ///
    /// <p>A frame that passes allocates nothing; the first fault stores its numbers in {@link
    /// #SKELETON_FAULT_NUMBERS} and later frames are not checked.
    private static void checkSkeletonInFrame(
            final LevelExtractionContext context,
            final Minecraft client,
            final Matrix4f viewProjection,
            final Vec3 eye) {
        final int id = SKELETON_TRACKED_ID;
        if (id == NO_SKELETON || SKELETON_FRAME_FAULT != FRAME_OK) {
            return;
        }
        SKELETON_FRAMES_CHECKED = SKELETON_FRAMES_CHECKED + 1;
        final Entity skeleton = context.level().getEntity(id);
        if (skeleton == null) {
            SKELETON_FRAME_FAULT = FRAME_ENTITY_MISSING;
            return;
        }
        if (cameraIsDistorted(client, context.deltaTracker().getGameTimeDeltaPartialTick(true))) {
            SKELETON_FRAME_FAULT = FRAME_CAMERA_DISTORTED;
            return;
        }
        final float partialTick =
                context.deltaTracker()
                        .getGameTimeDeltaPartialTick(
                                !context.level().tickRateManager().isEntityFrozen(skeleton));
        final double centreX = Mth.lerp(partialTick, skeleton.xOld, skeleton.getX()) - eye.x;
        final double baseY = Mth.lerp(partialTick, skeleton.yOld, skeleton.getY()) - eye.y;
        final double centreZ = Mth.lerp(partialTick, skeleton.zOld, skeleton.getZ()) - eye.z;
        final double halfWidth = skeleton.getBbWidth() / 2.0;
        final double height = skeleton.getBbHeight();
        for (int corner = 0; corner < 8; corner++) {
            final double x = centreX + ((corner & 1) == 0 ? -halfWidth : halfWidth);
            final double y = baseY + ((corner & 2) == 0 ? 0.0 : height);
            final double z = centreZ + ((corner & 4) == 0 ? -halfWidth : halfWidth);
            viewProjection.transform((float) x, (float) y, (float) z, 1.0F, SKELETON_CORNER);
            final float limit = (1.0F - SKELETON_FRAME_MARGIN) * SKELETON_CORNER.w;
            if (SKELETON_CORNER.w <= 0.0F
                    || Math.abs(SKELETON_CORNER.x) > limit
                    || Math.abs(SKELETON_CORNER.y) > limit) {
                SKELETON_FAULT_NUMBERS[0] = x;
                SKELETON_FAULT_NUMBERS[1] = y;
                SKELETON_FAULT_NUMBERS[2] = z;
                SKELETON_FAULT_NUMBERS[3] = SKELETON_CORNER.x / SKELETON_CORNER.w;
                SKELETON_FAULT_NUMBERS[4] = SKELETON_CORNER.y / SKELETON_CORNER.w;
                SKELETON_FAULT_NUMBERS[5] = SKELETON_CORNER.w;
                SKELETON_FRAME_FAULT = FRAME_CORNER_OUT;
                return;
            }
        }
    }

    /// Whether the player's camera has hurt tilt, view bob or a portal or nausea warp this frame:
    /// the three things {@code GameRenderer.renderLevel} applies on top of the camera's own
    /// projection ({@code GameRenderer.java:638-661}, read from {@code Camera.java:134-156} and
    /// {@code LevelExtractor.java:423-424}).
    private static boolean cameraIsDistorted(final Minecraft client, final float partialTick) {
        final LocalPlayer player = client.player;
        return player.hurtTime != 0
                || player.isDeadOrDying()
                || player.oPortalEffectIntensity != 0.0F
                || player.portalEffectIntensity != 0.0F
                || player.getEffectBlendFactor(MobEffects.NAUSEA, partialTick) != 0.0F
                || client.options.bobView().get()
                        && player.avatarState().getInterpolatedBob(partialTick)
                                > CAMERA_BOB_EPSILON;
    }

    /// Fails unless the recording's keys display is on: the film is watched to see what the player
    /// did, and a take whose client loaded a conventions jar without the overlay has no caps in any
    /// frame. The overlay draws only while a recording session is enabled, so this also proves the
    /// take is a recording.
    private static void requireKeysOverlay(final ClientGameTestContext context) {
        // Reflected, not imported: the gate builds against the published conventions jar, which
        // has no InputOverlay, and a direct reference would not compile there. The session class is
        // in every conventions jar this test can build against, so its absence is a broken build,
        // not a plain run: a plain run has the class and reports the session off, and the check
        // then passes, because the overlay draws only in a recording.
        final boolean recording =
                context.computeOnClient(
                        _ -> {
                            try {
                                final Class<?> session =
                                        Class.forName(
                                                "io.github.brainage04.minecraftmodconventions"
                                                        + ".ClientGameTestRecordingSession");
                                return (Boolean) session.getMethod("isEnabled").invoke(null);
                            } catch (ClassNotFoundException absent) {
                                throw new AssertionError(
                                        "Expected the client's conventions jar to have"
                                                + " ClientGameTestRecordingSession",
                                        absent);
                            } catch (ReflectiveOperationException broken) {
                                throw new AssertionError(
                                        "Expected ClientGameTestRecordingSession.isEnabled to be"
                                                + " readable",
                                        broken);
                            }
                        });
        if (!recording) {
            return;
        }
        final boolean on =
                context.computeOnClient(
                        _ -> {
                            try {
                                final Class<?> overlay =
                                        Class.forName(
                                                "io.github.brainage04.minecraftmodconventions"
                                                        + ".InputOverlay");
                                return (Boolean) overlay.getMethod("isEnabled").invoke(null);
                            } catch (ReflectiveOperationException absent) {
                                return false;
                            }
                        });
        if (!on) {
            throw new AssertionError(
                    "Expected the recording's keys display to be on: the client's conventions jar has"
                            + " no InputOverlay, or the recording session is not enabled");
        }
    }

    /// Reads every particle description the way the particle engine does ({@code
    /// ParticleResources.java:269-281} in the 26.3 sources) and proves that only the crit particle
    /// draws the sprites it names, then keeps those sprites in {@link #critSprites}. Returns a
    /// violation, or null when the guard holds and the particle atlas has every sprite. The guard
    /// is run once against a made-up second particle on a crit sprite, which it must reject.
    private static String critSpriteFailure(final Minecraft client) {
        final Identifier crit = BuiltInRegistries.PARTICLE_TYPE.getKey(ParticleTypes.CRIT);
        final FileToIdConverter files = FileToIdConverter.json("particles");
        final Map<Identifier, List<Identifier>> descriptions = new HashMap<>();
        for (Map.Entry<Identifier, Resource> file :
                files.listMatchingResources(client.getResourceManager()).entrySet()) {
            try (Reader reader = file.getValue().openAsReader()) {
                descriptions.put(
                        files.fileToId(file.getKey()),
                        ParticleDescription.fromJson(GsonHelper.parse(reader)).getTextures());
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }
        final String shared = critSpriteSharedBy(descriptions, crit);
        if (shared != null) {
            return shared;
        }
        final Set<Identifier> names = Set.copyOf(descriptions.get(crit));
        final Map<Identifier, List<Identifier>> probe = new HashMap<>(descriptions);
        probe.put(
                BuiltInRegistries.PARTICLE_TYPE.getKey(ParticleTypes.DAMAGE_INDICATOR),
                List.copyOf(names));
        if (critSpriteSharedBy(probe, crit) == null) {
            return "the guard accepted a second particle type on a crit sprite";
        }
        if (!(client.getTextureManager()
                        .getTexture(SingleQuadParticle.Layer.TRANSLUCENT.textureAtlasLocation())
                instanceof net.minecraft.client.renderer.texture.TextureAtlas atlas)) {
            return "no particle texture atlas";
        }
        for (Identifier name : names) {
            if (!atlas.getSprite(name).contents().name().equals(name)) {
                return "the particle atlas has no sprite " + name;
            }
        }
        critSprites = names;
        return null;
    }

    /// A violation when the crit particle names no sprite or another particle type names one of its
    /// sprites, null otherwise. {@code descriptions} maps a particle type to the sprites its
    /// description lists.
    private static String critSpriteSharedBy(
            final Map<Identifier, List<Identifier>> descriptions, final Identifier crit) {
        final List<Identifier> names = descriptions.get(crit);
        if (names == null || names.isEmpty()) {
            return crit + " names no sprite";
        }
        for (Map.Entry<Identifier, List<Identifier>> other : descriptions.entrySet()) {
            if (!other.getKey().equals(crit) && !Collections.disjoint(other.getValue(), names)) {
                return other.getKey() + " draws a sprite of " + crit;
            }
        }
        return null;
    }

    /// Proves the alpha path counts an opaque textured particle quad. It rasterises one
    /// screen-filling quad whose atlas UV is pinned to an opaque sprite pixel. The atlas coordinate
    /// itself points at a different, transparent pixel, so the old atlas-UV readout counts no cell
    /// while the sprite-local mapping counts the whole quad. Returns a violation, or null when the
    /// path works.
    @SuppressWarnings("unchecked")
    private static String spriteAlphaMappingFailure(final Minecraft client) {
        try {
            final net.minecraft.client.renderer.texture.AbstractTexture texture =
                    client.getTextureManager()
                            .getTexture(
                                    SingleQuadParticle.Layer.TRANSLUCENT.textureAtlasLocation());
            if (!(texture instanceof net.minecraft.client.renderer.texture.TextureAtlas atlas)) {
                return "no particle texture atlas";
            }
            final java.lang.reflect.Field field =
                    net.minecraft.client.renderer.texture.TextureAtlas.class.getDeclaredField(
                            "sprites");
            field.setAccessible(true);
            final List<net.minecraft.client.renderer.texture.TextureAtlasSprite> sprites =
                    (List<net.minecraft.client.renderer.texture.TextureAtlasSprite>)
                            field.get(atlas);
            for (net.minecraft.client.renderer.texture.TextureAtlasSprite sprite : sprites) {
                final net.minecraft.client.renderer.texture.SpriteContents contents =
                        sprite.contents();
                final com.mojang.blaze3d.platform.NativeImage image = spriteImage(contents);
                if (image == null || contents.width() < 2 || contents.height() < 2) {
                    continue;
                }
                final int px = contents.width() / 2;
                final int py = contents.height() / 2;
                if (net.minecraft.util.ARGB.alpha(image.getPixel(px, py)) != 255) {
                    continue;
                }
                final double u =
                        sprite.getU0()
                                + (px + 0.5) / contents.width() * (sprite.getU1() - sprite.getU0());
                final double v =
                        sprite.getV0()
                                + (py + 0.5)
                                        / contents.height()
                                        * (sprite.getV1() - sprite.getV0());
                final int oldPx =
                        Math.min(
                                contents.width() - 1,
                                Math.max(0, (int) Math.round(u * contents.width() - 0.5)));
                final int oldPy =
                        Math.min(
                                contents.height() - 1,
                                Math.max(0, (int) Math.round(v * contents.height() - 0.5)));
                if (net.minecraft.util.ARGB.alpha(image.getPixel(oldPx, oldPy)) == 255) {
                    continue;
                }
                QSX[0] = -0.8;
                QSY[0] = -0.8;
                QSX[1] = 0.8;
                QSY[1] = -0.8;
                QSX[2] = 0.8;
                QSY[2] = 0.8;
                QSX[3] = -0.8;
                QSY[3] = 0.8;
                for (int corner = 0; corner < 4; corner++) {
                    RNX[corner] = QSX[corner];
                    RNY[corner] = QSY[corner];
                }
                UV_SPAN[0] = u;
                UV_SPAN[1] = u;
                UV_SPAN[2] = v;
                UV_SPAN[3] = v;
                coverageEpoch++;
                final int cells = rasterize(4, QUAD_SHAPE, sprite, UV_SPAN);
                coverageEpoch++;
                if (cells == 0) {
                    return "the opaque pixel at "
                            + px
                            + ","
                            + py
                            + " counted no cell; the atlas pixel "
                            + oldPx
                            + ","
                            + oldPy
                            + " is transparent";
                }
                return null;
            }
            return "no particle sprite has an opaque centre and a transparent atlas-mapped pixel";
        } catch (ReflectiveOperationException failure) {
            return "the particle atlas sprites could not be read: " + failure;
        }
    }

    /// Records when the entities and particles of a drawn frame cover more than the threshold of
    /// the frame between them, for {@link #requireNoEntityFillsTheFrame}.
    ///
    /// <p>Measures the render states the frame draws, after the frame's entities and particles are
    /// extracted with the camera already aligned for that frame ({@code GameRenderer.update} before
    /// {@code GameRenderer.extract}, {@code Minecraft.java:1277-1282} in the 26.3 sources;
    /// particles at {@code LevelExtractor.java:214}). Frames are drawn between ticks too: the
    /// client handles its packets every frame and ticks only when a tick is due ({@code
    /// Minecraft.java:1156-1180}), so a projectile added or moved by a packet is drawn before any
    /// tick hook can see it.
    ///
    /// <p>Every item is rasterised onto a coarse grid and what fails is their union, not any one of
    /// them: the defect this check exists for was many overlapping crit squares, no one of which
    /// would have failed alone. A particle is only counted where its sprite is drawn: the quad of a
    /// sword's sweep, two blocks wide a block ahead of the player ({@code Player.java:1178-1180},
    /// {@code AttackSweepParticle.java:18}), covers half the frame while its thin arc draws almost
    /// none of it. A particle whose sprite cannot be read counts as opaque. {@code
    /// ElderGuardianParticleGroup} and {@code ItemPickupParticleGroup}, the other {@code
    /// ParticleGroupRenderState} types, are not measured; neither is in the film. An invisible
    /// entity draws nothing but a worn item ({@code ArmorStandRenderer}), so it is not measured.
    private static void recordFrameCoverage(final LevelExtractionContext context) {
        final Minecraft client = Minecraft.getInstance();
        final Camera camera = context.camera();
        final Matrix4f viewProjection = camera.getViewRotationProjectionMatrix(VIEW_PROJECTION);
        final Vec3 eye = camera.position();
        final Vector3fc forwardVector = camera.forwardVector();
        final Vec3 ahead = new Vec3(forwardVector.x(), forwardVector.y(), forwardVector.z());
        coverageEpoch++;
        checkSkeletonInFrame(context, client, viewProjection, eye);
        int largest = 0;
        String largestItem = null;
        for (EntityRenderState state : context.levelState().entityRenderStates) {
            if (state.isInvisible || isOutgoingProjectile(state, eye)) {
                continue;
            }
            int cells = 0;
            for (Vec3[] face : drawnFaces(client, state, eye)) {
                final int clipped = clipFace(face, null, null, ahead, viewProjection);
                cells += rasterize(clipped, null, null, null);
            }
            if (cells > largest) {
                largest = cells;
                largestItem =
                        String.format(
                                Locale.ROOT,
                                "%s (age %.2f ticks) at %s",
                                state.entityType,
                                state.ageInTicks,
                                new Vec3(state.x, state.y, state.z).subtract(eye));
            }
        }
        for (ParticleGroupRenderState group : context.levelState().particlesRenderState.particles) {
            if (firstPersonGust || !(group instanceof QuadParticleRenderState quads)) {
                continue;
            }
            for (SingleQuadParticle.Layer layer : quads.layers()) {
                final QuadCoverage coverage =
                        new QuadCoverage(client, layer, ahead, viewProjection);
                quads.buildLayer(layer, coverage);
                if (coverage.largest > largest) {
                    largest = coverage.largest;
                    largestItem = coverage.largestItem;
                }
            }
        }
        final double covered =
                largestCoverage() / (double) (COVERAGE_GRID_WIDTH * COVERAGE_GRID_HEIGHT);
        if (covered > MAX_ENTITY_SCREEN_COVERAGE) {
            LAST_FRAME_VIOLATION =
                    String.format(
                            Locale.ROOT,
                            "entities and particles cover %.0f%% of the frame from the camera at"
                                    + " %s looking %s, largest item %s; the player is at %s in pose"
                                    + " %s with pitch %.1f",
                            covered * 100.0,
                            eye,
                            ahead,
                            largestItem,
                            client.player == null ? null : client.player.position(),
                            client.player == null ? null : client.player.getPose(),
                            client.player == null ? 0.0F : client.player.getXRot());
        }
    }

    /// The number of grid cells the frame has covered so far.
    private static int largestCoverage() {
        int cells = 0;
        for (int cell : COVERAGE_GRID) {
            if (cell == coverageEpoch) {
                cells++;
            }
        }
        return cells;
    }

    /// Clips a polygon at the camera's near plane and projects the vertices it keeps into the
    /// raster scratch arrays. The input positions are relative to the camera; {@code paramA} and
    /// {@code paramB} are the quad parameters of a particle's corners, or null for an opaque item.
    /// Returns the clipped vertex count, zero when the polygon never reaches past the near plane.
    ///
    /// <p>The renderer draws each face clipped at the near plane, so a face that straddles the
    /// plane is drawn from the plane outwards: a body a third of a block in front of the camera
    /// fills the frame. Clipping first is what makes that measurable; projecting only the corners
    /// in front would miss it, and treating every straddling face as full would fail a body beside
    /// the lens.
    private static int clipFace(
            final Vec3[] points,
            final double[] paramA,
            final double[] paramB,
            final Vec3 ahead,
            final Matrix4f viewProjection) {
        int count = 0;
        for (int index = 0; index < points.length && count < MAX_RASTER_VERTICES; index++) {
            final Vec3 a = points[index];
            final Vec3 b = points[(index + 1) % points.length];
            final double depthA = a.dot(ahead) - NEAR_PLANE;
            final double depthB = b.dot(ahead) - NEAR_PLANE;
            if (depthA >= 0.0) {
                projectVertex(
                        a.x,
                        a.y,
                        a.z,
                        paramA == null ? 0.0 : paramA[index],
                        paramA == null ? 0.0 : paramB[index],
                        count);
                count++;
            }
            if ((depthA >= 0.0) != (depthB >= 0.0) && count < MAX_RASTER_VERTICES) {
                final double t = depthA / (depthA - depthB);
                double pa = 0.0;
                double pb = 0.0;
                if (paramA != null) {
                    pa = paramA[index] + t * (paramA[(index + 1) % points.length] - paramA[index]);
                    pb = paramB[index] + t * (paramB[(index + 1) % points.length] - paramB[index]);
                }
                projectVertex(
                        a.x + (b.x - a.x) * t,
                        a.y + (b.y - a.y) * t,
                        a.z + (b.z - a.z) * t,
                        pa,
                        pb,
                        count);
                count++;
            }
        }
        if (count < 3) {
            return 0;
        }
        for (int vertex = 0; vertex < count; vertex++) {
            PROJECTED.set((float) RWX[vertex], (float) RWY[vertex], (float) RWZ[vertex], 1.0F);
            viewProjection.transform(PROJECTED);
            if (PROJECTED.w <= 0.0F) {
                return 0;
            }
            RIW[vertex] = 1.0F / PROJECTED.w;
            RNX[vertex] = PROJECTED.x * RIW[vertex];
            RNY[vertex] = PROJECTED.y * RIW[vertex];
        }
        return count;
    }

    private static void projectVertex(
            final double x,
            final double y,
            final double z,
            final double paramA,
            final double paramB,
            final int vertex) {
        RWX[vertex] = x;
        RWY[vertex] = y;
        RWZ[vertex] = z;
        RPA[vertex] = paramA;
        RPB[vertex] = paramB;
    }

    /// Projects the four unclipped corners into the UV scratch arrays. A corner behind the camera
    /// has no screen position, so the caller then leaves the quad fully opaque rather than guess
    /// its sprite pixels.
    private static boolean projectQuadCorners(final Vec3[] corners, final Matrix4f viewProjection) {
        for (int vertex = 0; vertex < 4; vertex++) {
            final Vec3 corner = corners[vertex];
            PROJECTED.set((float) corner.x, (float) corner.y, (float) corner.z, 1.0F);
            viewProjection.transform(PROJECTED);
            if (PROJECTED.w <= 0.0F) {
                return false;
            }
            final float inverse = 1.0F / PROJECTED.w;
            QSX[vertex] = PROJECTED.x * inverse;
            QSY[vertex] = PROJECTED.y * inverse;
        }
        return true;
    }

    /// Whether the sprite's pixel at (x, y) is opaque. A particle is measured for what it hides: a
    /// translucent pixel tints what is behind it and the scene shows through, so only a fully
    /// opaque pixel hides the frame. {@code SpriteContents.isTransparent} answers only for a fully
    /// transparent pixel and keeps the image private, so the alpha is read through the same
    /// reflection as the atlas's sprite list, at frame zero ({@code SpriteContents.java:212-221} in
    /// the 26.3 sources; the film's animated sprites do not change their coverage between frames).
    /// A pixel whose image cannot be read counts as opaque.
    private static boolean spriteOpaque(
            final net.minecraft.client.renderer.texture.SpriteContents sprite,
            final int x,
            final int y) {
        final com.mojang.blaze3d.platform.NativeImage image = spriteImage(sprite);
        if (image == null) {
            return true;
        }
        final int colour = image.getPixel(x, y);
        return net.minecraft.util.ARGB.alpha(colour) == 255;
    }

    /// The sprite's image, reflected once per sprite. Vanilla reads it the same way in {@code
    /// SpriteContents.isTransparent}.
    private static com.mojang.blaze3d.platform.NativeImage spriteImage(
            final net.minecraft.client.renderer.texture.SpriteContents sprite) {
        if (SPRITE_IMAGES.containsKey(sprite)) {
            return SPRITE_IMAGES.get(sprite);
        }
        com.mojang.blaze3d.platform.NativeImage image = null;
        if (!spriteImagesBroken) {
            try {
                final java.lang.reflect.Field field =
                        net.minecraft.client.renderer.texture.SpriteContents.class.getDeclaredField(
                                "originalImage");
                field.setAccessible(true);
                image = (com.mojang.blaze3d.platform.NativeImage) field.get(sprite);
            } catch (ReflectiveOperationException | ClassCastException failure) {
                spriteImagesBroken = true;
            }
        }
        SPRITE_IMAGES.put(sprite, image);
        return image;
    }

    /// Marks the grid cells a clipped, projected convex polygon covers. A convex polygon meets a
    /// scanline in one span, so each row is filled between the edge crossings of its centre. Cells
    /// outside the screen fall away by clamping. For a particle, {@code sprite} is its sprite (or
    /// null to count it opaque) and a cell is only marked where the sprite's pixel at the cell is
    /// drawn, read at the quad's UV interpolated into the cell. Returns the cells this item newly
    /// covered.
    private static int rasterize(
            final int count,
            final QuadShape quad,
            final net.minecraft.client.renderer.texture.TextureAtlasSprite atlasSprite,
            final double[] uvSpan) {
        if (count < 3) {
            return 0;
        }
        int marked = 0;
        for (int row = 0; row < COVERAGE_GRID_HEIGHT; row++) {
            final double y = (row + 0.5) * 2.0 / COVERAGE_GRID_HEIGHT - 1.0;
            double xMin = Double.MAX_VALUE;
            double xMax = -Double.MAX_VALUE;
            for (int vertex = 0; vertex < count; vertex++) {
                final int next = (vertex + 1) % count;
                final double y0 = RNY[vertex];
                final double y1 = RNY[next];
                if ((y0 <= y && y1 > y) || (y1 <= y && y0 > y)) {
                    final double t = (y - y0) / (y1 - y0);
                    final double x = RNX[vertex] + t * (RNX[next] - RNX[vertex]);
                    xMin = Math.min(xMin, x);
                    xMax = Math.max(xMax, x);
                }
            }
            if (xMin >= xMax) {
                continue;
            }
            final int first =
                    Math.max(
                            0,
                            (int) Math.floor((xMin + 1.0) * 0.5 * COVERAGE_GRID_WIDTH - 0.5 + 1.0));
            final int last =
                    Math.min(
                            COVERAGE_GRID_WIDTH - 1,
                            (int) Math.ceil((xMax + 1.0) * 0.5 * COVERAGE_GRID_WIDTH - 0.5 - 1.0));
            for (int col = first; col <= last; col++) {
                final double x = (col + 0.5) * 2.0 / COVERAGE_GRID_WIDTH - 1.0;
                if (x < xMin || x > xMax) {
                    continue;
                }
                if (quad != null && atlasSprite != null) {
                    if (!quad.inverseBilinear(x, y)) {
                        continue;
                    }
                    final double u = uvSpan[0] + UV_RESULT[0] * (uvSpan[1] - uvSpan[0]);
                    final double v = uvSpan[3] + UV_RESULT[1] * (uvSpan[2] - uvSpan[3]);
                    final double uSpan = atlasSprite.getU1() - atlasSprite.getU0();
                    final double vSpan = atlasSprite.getV1() - atlasSprite.getV0();
                    if (uSpan > SPRITE_UV_TOLERANCE && vSpan > SPRITE_UV_TOLERANCE) {
                        // The renderer's UVs are atlas coordinates; the image is indexed from the
                        // sprite's own corner (TextureAtlasSprite.java:30-33, 26.3).
                        final double localU = (u - atlasSprite.getU0()) / uSpan;
                        final double localV = (v - atlasSprite.getV0()) / vSpan;
                        final net.minecraft.client.renderer.texture.SpriteContents sprite =
                                atlasSprite.contents();
                        final int px =
                                Math.min(
                                        sprite.width() - 1,
                                        Math.max(0, (int) Math.floor(localU * sprite.width())));
                        final int py =
                                Math.min(
                                        sprite.height() - 1,
                                        Math.max(0, (int) Math.floor(localV * sprite.height())));
                        if (!spriteOpaque(sprite, px, py)) {
                            continue;
                        }
                    }
                }
                final int cell = row * COVERAGE_GRID_WIDTH + col;
                if (COVERAGE_GRID[cell] != coverageEpoch) {
                    COVERAGE_GRID[cell] = coverageEpoch;
                    marked++;
                }
            }
        }
        return marked;
    }

    /// One particle quad's projected corners, for the inverse bilinear lookup that reads a cell's
    /// UV: corner 0 sits at parameters (1, 0), corner 1 at (1, 1), corner 2 at (0, 1) and corner 3
    /// at (0, 0), the vertex order {@code QuadParticleRenderState.renderRotatedQuad} emits ({@code
    /// QuadParticleRenderState.java:76-81} in the 26.3 sources). The bilinear inversion is Newton's
    /// from the centre; a quad's projection is close to planar, so three iterations are far inside
    /// a cell.
    private static final class QuadShape {
        /// The (a, b) parameters of the screen point (x, y) in normalised device coordinates are
        /// written to {@link #UV_RESULT}, or false when the point is outside the quad or the
        /// inversion does not converge. The corners are the unclipped projected corners in {@link
        /// #QSX}/{@link #QSY}, so clipping cannot change which sprite pixel a cell samples.
        private boolean inverseBilinear(final double x, final double y) {
            final double a0 = QSX[3];
            final double bx = QSX[2] - QSX[3];
            final double cx = QSX[0] - QSX[3];
            final double dx = QSX[1] - QSX[2] - QSX[0] + QSX[3];
            final double e0 = QSY[3];
            final double fy = QSY[2] - QSY[3];
            final double gx = QSY[0] - QSY[3];
            final double hx = QSY[1] - QSY[2] - QSY[0] + QSY[3];
            double a = 0.5;
            double b = 0.5;
            for (int iteration = 0; iteration < BILINEAR_ITERATIONS; iteration++) {
                final double px = a0 + bx * b + cx * a + dx * a * b - x;
                final double py = e0 + fy * b + gx * a + hx * a * b - y;
                if (px * px + py * py < BILINEAR_EPSILON) {
                    break;
                }
                final double dpa = cx + dx * b;
                final double dpb = bx + dx * a;
                final double dqa = gx + hx * b;
                final double dqb = fy + hx * a;
                final double determinant = dpa * dqb - dpb * dqa;
                if (Math.abs(determinant) < BILINEAR_EPSILON) {
                    return false;
                }
                final double da = (px * dqb - py * dpb) / determinant;
                final double db = (py * dpa - px * dqa) / determinant;
                a -= da;
                b -= db;
            }
            if (!(a >= -QUAD_UV_MARGIN
                    && a <= 1.0 + QUAD_UV_MARGIN
                    && b >= -QUAD_UV_MARGIN
                    && b <= 1.0 + QUAD_UV_MARGIN)) {
                return false;
            }
            UV_RESULT[0] = Math.min(1.0, Math.max(0.0, a));
            UV_RESULT[1] = Math.min(1.0, Math.max(0.0, b));
            return true;
        }
    }

    /// Collects the particle quads {@code QuadParticleRenderState.buildLayer} emits ({@code
    /// QuadParticleRenderState.java:85-108} in the 26.3 sources), four corners to a quad, and
    /// rasterises each as it completes: positions relative to the camera ({@code
    /// SingleQuadParticle.java:66-69}), with the UV the renderer interpolates over the quad.
    private static final class QuadCoverage implements VertexConsumer {
        private final Minecraft client;
        private final SingleQuadParticle.Layer layer;
        private final Vec3 ahead;
        private final Matrix4f viewProjection;
        private final Map<String, net.minecraft.client.renderer.texture.TextureAtlasSprite>
                sprites = new HashMap<>();
        private int vertex;
        private int largest;
        private String largestItem;

        private QuadCoverage(
                final Minecraft client,
                final SingleQuadParticle.Layer layer,
                final Vec3 ahead,
                final Matrix4f viewProjection) {
            this.client = client;
            this.layer = layer;
            this.ahead = ahead;
            this.viewProjection = viewProjection;
        }

        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            QX[this.vertex] = x;
            QY[this.vertex] = y;
            QZ[this.vertex] = z;
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            QU[this.vertex] = u;
            QV[this.vertex] = v;
            this.vertex++;
            if (this.vertex == 4) {
                this.vertex = 0;
                this.rasterizeQuad();
            }
            return this;
        }

        private void rasterizeQuad() {
            final Vec3[] corners = new Vec3[4];
            final double[] paramA = new double[4];
            final double[] paramB = new double[4];
            for (int index = 0; index < 4; index++) {
                corners[index] = new Vec3(QX[index], QY[index], QZ[index]);
            }
            paramA[0] = 1.0;
            paramA[1] = 1.0;
            paramA[2] = 0.0;
            paramA[3] = 0.0;
            paramB[0] = 0.0;
            paramB[1] = 1.0;
            paramB[2] = 1.0;
            paramB[3] = 0.0;
            // The UV lookup needs the four original projected corners: clipping changes the raster
            // polygon, not which sprite pixel a screen point samples.
            final boolean projected = projectQuadCorners(corners, this.viewProjection);
            final int clipped = clipFace(corners, paramA, paramB, this.ahead, this.viewProjection);
            if (clipped < 3) {
                return;
            }
            final double u0 = Math.min(Math.min(QU[0], QU[1]), Math.min(QU[2], QU[3]));
            final double u1 = Math.max(Math.max(QU[0], QU[1]), Math.max(QU[2], QU[3]));
            final double v0 = Math.min(Math.min(QV[0], QV[1]), Math.min(QV[2], QV[3]));
            final double v1 = Math.max(Math.max(QV[0], QV[1]), Math.max(QV[2], QV[3]));
            UV_SPAN[0] = u0;
            UV_SPAN[1] = u1;
            UV_SPAN[2] = v0;
            UV_SPAN[3] = v1;
            final QuadShape shape = projected ? QUAD_SHAPE : null;
            final net.minecraft.client.renderer.texture.TextureAtlasSprite atlasSprite =
                    this.spriteFor(u0, u1, v0, v1);
            if (firstPersonProjectiles
                    && atlasSprite != null
                    && critSprites.contains(atlasSprite.contents().name())) {
                return;
            }
            final int cells =
                    rasterize(clipped, shape, atlasSprite, shape == null ? null : UV_SPAN);
            if (cells > this.largest) {
                this.largest = cells;
                this.largestItem =
                        String.format(
                                Locale.ROOT,
                                "a particle at (%.2f, %.2f, %.2f)",
                                (QX[0] + QX[1] + QX[2] + QX[3]) / 4.0,
                                (QY[0] + QY[1] + QY[2] + QY[3]) / 4.0,
                                (QZ[0] + QZ[1] + QZ[2] + QZ[3]) / 4.0);
            }
        }

        /// The sprite of the quad's layer that holds the quad's UV rectangle, or null when the
        /// sprite cannot be read: the quad then counts as opaque. The atlas keeps its sprites
        /// private, so the list is read once per atlas through reflection.
        private net.minecraft.client.renderer.texture.TextureAtlasSprite spriteFor(
                final double u0, final double u1, final double v0, final double v1) {
            final String key =
                    String.format(Locale.ROOT, "%.5f,%.5f,%.5f,%.5f", u0, v0, u1 - u0, v1 - v0);
            if (this.sprites.containsKey(key)) {
                return this.sprites.get(key);
            }
            net.minecraft.client.renderer.texture.TextureAtlasSprite found = null;
            for (net.minecraft.client.renderer.texture.TextureAtlasSprite sprite :
                    this.atlasSprites()) {
                if (u0 >= sprite.getU0() - SPRITE_UV_TOLERANCE
                        && u1 <= sprite.getU1() + SPRITE_UV_TOLERANCE
                        && v0 >= sprite.getV0() - SPRITE_UV_TOLERANCE
                        && v1 <= sprite.getV1() + SPRITE_UV_TOLERANCE) {
                    found = sprite;
                    break;
                }
            }
            this.sprites.put(key, found);
            return found;
        }

        @SuppressWarnings("unchecked")
        private List<net.minecraft.client.renderer.texture.TextureAtlasSprite> atlasSprites() {
            final net.minecraft.client.renderer.texture.AbstractTexture texture =
                    this.client.getTextureManager().getTexture(this.layer.textureAtlasLocation());
            if (!(texture instanceof net.minecraft.client.renderer.texture.TextureAtlas atlas)) {
                return List.of();
            }
            final List<net.minecraft.client.renderer.texture.TextureAtlasSprite> cached =
                    ATLAS_SPRITES.get(atlas);
            if (cached != null) {
                return cached;
            }
            List<net.minecraft.client.renderer.texture.TextureAtlasSprite> list = List.of();
            if (!atlasSpritesBroken) {
                try {
                    final java.lang.reflect.Field field =
                            net.minecraft.client.renderer.texture.TextureAtlas.class
                                    .getDeclaredField("sprites");
                    field.setAccessible(true);
                    list =
                            List.copyOf(
                                    (List<net.minecraft.client.renderer.texture.TextureAtlasSprite>)
                                            field.get(atlas));
                } catch (ReflectiveOperationException | ClassCastException failure) {
                    atlasSpritesBroken = true;
                    list = List.of();
                }
            }
            ATLAS_SPRITES.put(atlas, list);
            return list;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            return this;
        }

        @Override
        public VertexConsumer setColor(final int color) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(final float u, final float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(final float width) {
            return this;
        }
    }

    /// The faces the renderer draws for a render state, relative to the camera. An arrow or a
    /// trident is measured by its own model, which reaches far behind its position (an arrow 0.68
    /// of a block, {@code ArrowModel.java:23-31}; a trident 1.69, its 27-pixel pole, {@code
    /// TridentModel.java:24}), so its box misses the tail drawn at the lens. Any other entity is
    /// measured by its box.
    private static List<Vec3[]> drawnFaces(
            final Minecraft client, final EntityRenderState state, final Vec3 eye) {
        final List<Vec3[]> model = modelFaces(client, state, eye);
        if (model != null) {
            return model;
        }
        final Vec3 offset = new Vec3(state.x, state.y, state.z).subtract(eye);
        final List<Vec3[]> faces = BOX_FACES;
        faces.clear();
        // The entity's box, from the size EntityRenderer copies into the state
        // (EntityRenderer.java:168-169), standing on its position and centred on x and z.
        final double halfWidth = state.boundingBoxWidth / 2.0;
        final double[] xs = {offset.x - halfWidth, offset.x + halfWidth};
        final double[] ys = {offset.y, offset.y + state.boundingBoxHeight};
        final double[] zs = {offset.z - halfWidth, offset.z + halfWidth};
        for (int side = 0; side < 2; side++) {
            faces.add(
                    new Vec3[] {
                        new Vec3(xs[side], ys[0], zs[0]), new Vec3(xs[side], ys[1], zs[0]),
                        new Vec3(xs[side], ys[1], zs[1]), new Vec3(xs[side], ys[0], zs[1])
                    });
            faces.add(
                    new Vec3[] {
                        new Vec3(xs[0], ys[side], zs[0]), new Vec3(xs[1], ys[side], zs[0]),
                        new Vec3(xs[1], ys[side], zs[1]), new Vec3(xs[0], ys[side], zs[1])
                    });
            faces.add(
                    new Vec3[] {
                        new Vec3(xs[0], ys[0], zs[side]), new Vec3(xs[1], ys[0], zs[side]),
                        new Vec3(xs[1], ys[1], zs[side]), new Vec3(xs[0], ys[1], zs[side])
                    });
        }
        return faces;
    }

    /// Runs the half of a player's tick that a real client's connection runs for it.
    private static void tickTrackedTargets(final MinecraftServer server) {
        serverTick = server.getTickCount();
        if (TRACKED.isEmpty()) {
            return;
        }
        for (TrackedTarget tracked : List.copyOf(TRACKED.values())) {
            final ServerPlayer target = server.getPlayerList().getPlayer(tracked.id());
            if (target == null || target.isRemoved()) {
                TRACKED.remove(tracked.id());
                publishTrackedIds();
                continue;
            }
            if (FED.contains(target.getId())) {
                target.getFoodData().setFoodLevel(20);
                target.getFoodData().setSaturation(20.0F);
            }
            final Vec3 motion = PENDING_MOTION.remove(target.getId());
            if (motion != null && tracked.anchor() == null) {
                target.setDeltaMovement(motion);
            }
            final float before = target.getHealth();
            target.doTick();
            final boolean underWater = target.isEyeInFluid(FluidTags.WATER);
            // Targets are invulnerable until their marker; holding the air full until then keeps
            // the shown air from jumping back to full at the marker.
            if (underWater && target.isInvulnerable()) {
                target.setAirSupply(target.getMaxAirSupply());
            }
            showAir(server, target, underWater);
            final HealLog heals = HEAL_LOGS.get(target.getId());
            if (heals != null && target.getHealth() > before) {
                heals.healTicks.add(serverTick);
                heals.healed += target.getHealth() - before;
            }
            if (tracked.anchor() != null) {
                // A pinned target takes no knockback at all: a hit that moved it and was snapped
                // back in the same tick still reaches the client as two positions, and the client
                // interpolates the target through the camera between them.
                target.setDeltaMovement(Vec3.ZERO);
                target.setPos(tracked.anchor().x, tracked.anchor().y, tracked.anchor().z);
            }
            target.setCustomName(
                    Component.literal(
                            tracked.name() + " " + health(Math.max(0.0F, target.getHealth()))));
        }
    }

    /// Puts a target's air on its below-name line while its eyes are under water, and takes the
    /// line away otherwise. The client draws a player-shaped target's profile name as its name tag,
    /// never its custom name (client Player.java:1633-1635, 1682-1684 and
    /// EntityRenderer.java:140-141 in the 26.3 sources), so a reading can only show on the
    /// below-name scoreboard line (client Entity.java:3422-3430).
    private static void showAir(
            final MinecraftServer server, final ServerPlayer target, final boolean underWater) {
        final Scoreboard scoreboard = server.getScoreboard();
        final Objective air = scoreboard.getObjective(AIR_OBJECTIVE);
        if (air == null) {
            return;
        }
        if (underWater) {
            scoreboard.getOrCreatePlayerScore(target, air).set(Math.max(0, target.getAirSupply()));
        } else {
            scoreboard.resetSinglePlayerScore(target, air);
        }
    }

    /// Builds the whole showcase arena, every scenario's cells included. It runs before the client
    /// joins, so the film starts on a finished set and no scenario builds anything on camera.
    private static void buildArena(final MinecraftServer server) {
        SceneGridCheck.requireRegularGrid(
                "showcase.effects",
                effectGridCenters(),
                EFFECT_GRID_ROWS,
                EFFECT_GRID_COLUMNS,
                EFFECT_GRID_TOLERANCE);
        if (!sameWeapon(
                        loadedCrossbow(new ItemStack(Items.ARROW)),
                        loadedCrossbow(new ItemStack(Items.ARROW)))
                || sameWeapon(
                        loadedCrossbow(new ItemStack(Items.ARROW)),
                        loadedCrossbow(fireworkRocket()))) {
            throw new AssertionError(
                    "Expected the hotbar wait to match a crossbow by its load: arrow to arrow, not"
                            + " arrow to rocket");
        }
        final ServerLevel level = server.overworld();
        restoreRules(server);
        // Every target is a player, and a server whose PvP game rule is off rejects all
        // player-versus-player damage in ServerPlayer#hurtServer, so the showcase world runs with
        // the rule on.
        level.getGameRules().set(GameRules.PVP, true, server);
        final Scoreboard scoreboard = server.getScoreboard();
        scoreboard.setDisplayObjective(
                DisplaySlot.BELOW_NAME,
                scoreboard.addObjective(
                        AIR_OBJECTIVE,
                        ObjectiveCriteria.DUMMY,
                        Component.literal("air"),
                        ObjectiveCriteria.RenderType.INTEGER,
                        false,
                        null));
        for (int x = -10; x <= 16; x++) {
            for (int z = -46; z <= 10; z++) {
                level.setBlockAndUpdate(
                        new BlockPos(x, ARENA_Y - 1, z),
                        (z & 1) == 0
                                ? Blocks.STONE.defaultBlockState()
                                : Blocks.DEEPSLATE.defaultBlockState());
            }
        }
        for (int x = -10; x <= 16; x++) {
            level.setBlockAndUpdate(
                    new BlockPos(x, ARENA_Y - 1, 0), Blocks.GLOWSTONE.defaultBlockState());
        }
        // The knockback lane: one-block bands of white and black concrete along the line a pushed
        // target travels, so a push reads as the bands it crosses.
        final int laneCentre = Mth.floor(KNOCK_X);
        for (int x = laneCentre - KNOCK_LANE_HALF_WIDTH;
                x <= laneCentre + KNOCK_LANE_HALF_WIDTH;
                x++) {
            for (int z = KNOCK_LANE_START_Z; z <= KNOCK_LANE_END_Z; z++) {
                setBlock(
                        level,
                        x,
                        ARENA_Y - 1,
                        z,
                        (z & 1) == 0 ? Blocks.CONCRETE.white() : Blocks.CONCRETE.black());
            }
        }
        // A wall behind the melee target, so the scene has a backdrop.
        for (int x = -4; x <= 4; x++) {
            for (int y = ARENA_Y; y <= ARENA_Y + 2; y++) {
                level.setBlockAndUpdate(
                        new BlockPos(x, y, 5), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        // The splash thrower's pillar.
        for (int y = ARENA_Y; y < SPLASH_STAND.y; y++) {
            setBlock(
                    level,
                    Mth.floor(SPLASH_STAND.x),
                    y,
                    Mth.floor(SPLASH_STAND.z),
                    Blocks.STONE_BRICKS);
        }
        // The elevated camera pillar overlooking the 3x4 effects grid.
        for (int y = ARENA_Y; y < ARENA_Y + EFFECTS_STAND_HEIGHT; y++) {
            setBlock(level, EFFECTS_STAND_BLOCK_X, y, EFFECTS_STAND_BLOCK_Z, Blocks.STONE_BRICKS);
        }
        // The Riptide shallow water trough: stone apron flush with the arena floor and a 1-block
        // deep recessed water channel so the player's feet sit in water while eyes stay in air.
        for (int x = RIPTIDE_CENTER_X - RIPTIDE_POOL_HALF_WIDTH - RIPTIDE_APRON_MARGIN;
                x <= RIPTIDE_CENTER_X + RIPTIDE_POOL_HALF_WIDTH + RIPTIDE_APRON_MARGIN;
                x++) {
            for (int z = RIPTIDE_POOL_START_Z - RIPTIDE_APRON_MARGIN;
                    z <= RIPTIDE_POOL_END_Z + RIPTIDE_APRON_MARGIN;
                    z++) {
                setBlock(level, x, ARENA_Y - 1, z, (z & 1) == 0 ? Blocks.STONE : Blocks.DEEPSLATE);
            }
        }
        for (int x = RIPTIDE_CENTER_X - RIPTIDE_POOL_HALF_WIDTH;
                x <= RIPTIDE_CENTER_X + RIPTIDE_POOL_HALF_WIDTH;
                x++) {
            for (int z = RIPTIDE_POOL_START_Z; z <= RIPTIDE_POOL_END_Z; z++) {
                setBlock(level, x, ARENA_Y - 2, z, Blocks.STONE);
                setBlock(level, x, ARENA_Y - 1, z, Blocks.WATER);
            }
        }

        // The roofed bay of the Density V and Wind Burst scene: a floor, a backdrop behind the
        // dummy and a ceiling over the player and the dummy.
        for (int x = ROOF_BAY_X - 4; x <= ROOF_BAY_X + 4; x++) {
            for (int z = -2; z <= 8; z++) {
                setBlock(level, x, ARENA_Y - 1, z, (z & 1) == 0 ? Blocks.STONE : Blocks.DEEPSLATE);
            }
            for (int y = ARENA_Y; y < ARENA_Y + ROOF_HEIGHT; y++) {
                setBlock(level, x, y, 6, Blocks.STONE_BRICKS);
            }
        }
        for (int x = ROOF_BAY_X - 4; x <= ROOF_BAY_X + 4; x++) {
            for (int z = 0; z <= 6; z++) {
                // Skylight does not reach under the ceiling, so glowstone lights the bay.
                final boolean lamp = (x - ROOF_BAY_X) % 2 == 0 && (z == 1 || z == 3 || z == 5);
                setBlock(
                        level,
                        x,
                        ARENA_Y + ROOF_HEIGHT,
                        z,
                        lamp ? Blocks.GLOWSTONE : Blocks.STONE_BRICKS);
            }
        }

        // The 3x4 effects grid: uniform 3x3 cell footprints on 4x4 block centres.
        plainCell(level, effectGridBlockX(0), effectGridBlockZ(0));
        lavaCell(level, effectGridBlockX(1), effectGridBlockZ(0));
        plainCell(level, effectGridBlockX(2), effectGridBlockZ(0));
        plainCell(level, effectGridBlockX(3), effectGridBlockZ(0));
        snowCell(level, effectGridBlockX(0), effectGridBlockZ(1));
        cactusCell(level, effectGridBlockX(1), effectGridBlockZ(1));
        plainCell(level, effectGridBlockX(2), effectGridBlockZ(1));
        drowningCell(level, effectGridBlockX(3), effectGridBlockZ(1));
        for (int col = 0; col < EFFECT_GRID_COLUMNS; col++) {
            plainCell(level, effectGridBlockX(col), effectGridBlockZ(2));
        }

        // Every dummy joins here, before the client connects: a join line that is broadcast while
        // nobody is connected can never appear in a recorded frame.
        for (String name : DUMMY_YAWS.keySet()) {
            createDummy(server, name);
        }
    }

    /// The recorded client: every dummy carries a custom name, the real player does not.
    private static int recordingPlayerId(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
                .filter(candidate -> candidate.getCustomName() == null)
                .findFirst()
                .orElseThrow(
                        () -> new AssertionError("Expected the recorded player in the player list"))
                .getId();
    }

    /// Puts the joined player at the arena centre, healed and empty-handed.
    private static void preparePlayer(final MinecraftServer server) {
        final ServerPlayer player = player(server, recordingPlayerId(server));
        final int playerId = player.getId();
        healPlayer(server, playerId);
        player.teleportTo(server.overworld(), 0.5, ARENA_Y, 0.5, Set.of(), 0.0F, 0.0F, false);
        player.getInventory().clearContent();
        player.setGameMode(GameType.SURVIVAL);
    }

    /// Puts the recording player back to full health, full air and unlit, so a scenario never
    /// starts wounded, drowned or on fire. A death screen would cover every later scenario.
    private static void healPlayer(final MinecraftServer server, final int playerId) {
        final ServerPlayer player = player(server, playerId);
        player.setHealth(player.getMaxHealth());
        player.setAirSupply(player.getMaxAirSupply());
        player.setRemainingFireTicks(0);
        player.setTicksFrozen(0);
        player.removeAllEffects();
    }

    /// Clears the chat panel and shows the stage's caption. The scene is already in place, so the
    /// first frame with this caption shows the scene it names.
    private static void openStage(
            final ClientGameTestContext context,
            final String id,
            final String title,
            final String subtitle) {
        openStage(context, id, StageOptions.DEFAULT, title, subtitle);
    }

    /// {@link #openStage} for a stage that declares what the runtime rules expect of it.
    private static void openStage(
            final ClientGameTestContext context,
            final String id,
            final StageOptions options,
            final String title,
            final String subtitle) {
        openStage(context, id, options, title, subtitle, "");
    }

    /// {@link #openStage} with the third line of numbers.
    private static void openStage(
            final ClientGameTestContext context,
            final String id,
            final StageOptions options,
            final String title,
            final String subtitle,
            final String detail) {
        ClientGameTestCommands.clearChat(context);
        ClientGameTestStages.markStage(id, options);
        ClientGameTestRecorder.showStep(context, id, title, subtitle, detail);
        requireNoEntityFillsTheFrame(id);
    }

    /// Opens a filmed stage in third-person back view, opting out of the film profile's {@code
    /// cameraType} before pushing the stage's caption so the cut's first frame is already in third
    /// person.
    private static void openThirdPersonStage(
            final ClientGameTestContext context,
            final String id,
            final StageOptions options,
            final String cameraReason,
            final String title,
            final String subtitle,
            final String detail) {
        ClientGameTestCommands.clearChat(context);
        ClientGameTestStages.markStage(id, options);
        ClientGameTestStages.allowSetting(context, "cameraType", cameraReason);
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        ClientGameTestRecorder.showStep(context, id, title, subtitle, detail);
        requireNoEntityFillsTheFrame(id);
    }

    private static void closeThirdPersonStage(
            final ClientGameTestContext context, final String id) {
        try {
            closeStage(context, id);
        } finally {
            context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        }
    }

    /// Points the client player directly at {@code point} on the current tick without waiting for
    /// {@link ClientGameTestPlayerActions#AIM_SETTLE_TICKS}, for tracking a target while falling or
    /// between Riptide launches.
    private static void aimClientAt(final ClientGameTestContext context, final Vec3 point) {
        context.runOnClient(
                client -> {
                    final LocalPlayer player = client.player;
                    if (player == null) {
                        return;
                    }
                    final Vec3 eye = player.getEyePosition();
                    final double dx = point.x - eye.x;
                    final double dy = point.y - eye.y;
                    final double dz = point.z - eye.z;
                    final float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
                    final float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
                    player.setYRot(yaw);
                    player.setXRot(pitch);
                    player.yRotO = yaw;
                    player.xRotO = pitch;
                    player.setYHeadRot(yaw);
                    player.yHeadRotO = yaw;
                    player.setYBodyRot(yaw);
                    player.yBodyRotO = yaw;
                });
    }

    private static ItemStack enchantedStack(
            final MinecraftServer server,
            final Item item,
            final Map<ResourceKey<Enchantment>, Integer> enchantments) {
        final ItemStack stack = new ItemStack(item);
        final var lookup = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (Map.Entry<ResourceKey<Enchantment>, Integer> entry : enchantments.entrySet()) {
            stack.enchant(lookup.getOrThrow(entry.getKey()), entry.getValue());
        }
        return stack;
    }

    private static void recordEquippedEnchantments(
            final ServerPlayer player, final Set<ResourceKey<Enchantment>> shown) {
        for (int slot = 0; slot < HOTBAR_SHOTS; slot++) {
            shown.addAll(enchantmentLevels(player.getInventory().getItem(slot)).keySet());
        }
    }

    private static void equipDiamondArmor(final ServerPlayer target) {
        target.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        target.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        target.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
    }

    private static void clearArmor(final ServerPlayer target) {
        target.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        target.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        target.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        target.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
    }

    private static void setWeather(
            final MinecraftServer server, final boolean raining, final boolean thundering) {
        final ServerLevel level = server.overworld();
        final float rainLevel = raining ? 1.0F : 0.0F;
        final float thunderLevel = raining && thundering ? 1.0F : 0.0F;
        if (raining) {
            server.setWeatherParameters(0, WEATHER_DURATION_TICKS, true, thundering);
        } else {
            server.setWeatherParameters(WEATHER_DURATION_TICKS, 0, false, false);
        }
        // ServerLevel ramps rainLevel and thunderLevel by 0.01 per tick (ServerLevel.java:759-774
        // in 26.3), while Level#isThundering requires thunderLevel * rainLevel > 0.9
        // (Level.java:939-940), so set both levels directly for immediate Channeling weather.
        level.setRainLevel(rainLevel);
        level.setThunderLevel(thunderLevel);
        // ServerLevel sends the levels only when a tick changes them (ServerLevel.java:777-797),
        // and setting them directly leaves nothing for the next tick to change, so the client
        // kept a clear sky under the round 12 take's lightning. Send them as that tick would.
        server.getPlayerList()
                .broadcastAll(
                        new ClientboundGameEventPacket(
                                ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rainLevel),
                        level.dimension());
        server.getPlayerList()
                .broadcastAll(
                        new ClientboundGameEventPacket(
                                ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, thunderLevel),
                        level.dimension());
    }

    /// Waits until the client shows the weather the server set: a thunderstorm for Channeling, a
    /// clear sky after it.
    private static void waitForClientWeather(
            final ClientGameTestContext context, final boolean thundering) {
        context.waitFor(
                client ->
                        client.level.isThundering() == thundering
                                && client.level.isRaining() == thundering,
                WEATHER_SYNC_WAIT_TICKS);
    }

    private static void clearFireAround(final ServerLevel level, final Vec3 center) {
        final BlockPos origin = BlockPos.containing(center);
        for (int dx = -FIRE_CLEAR_RADIUS; dx <= FIRE_CLEAR_RADIUS; dx++) {
            for (int dy = -1; dy <= FIRE_CLEAR_RADIUS; dy++) {
                for (int dz = -FIRE_CLEAR_RADIUS; dz <= FIRE_CLEAR_RADIUS; dz++) {
                    final BlockPos pos = origin.offset(dx, dy, dz);
                    if (level.getBlockState(pos).is(Blocks.FIRE)
                            || level.getBlockState(pos).is(Blocks.SOUL_FIRE)) {
                        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /// Ends a filmed stage with no reading hold: the owner wants half a second between cases, so
    /// the pause is the film's own timing ({@link #GAP_TICKS}) and the recorder's reading-time rule
    /// is not applied. The scene stays as it is for the ticks the cut keeps after the marker.
    private static void closeStage(final ClientGameTestContext context, final String id) {
        ClientGameTestStages.endStage(id);
        context.waitTicks(ClientGameTestStages.STAGE_TAIL_TICKS);
        // Frames after the last caption push still belong to this stage; read the sticky violation
        // here so a cooldown frame is not named after the next stage, and so the tail is judged.
        requireNoEntityFillsTheFrame(id);
    }

    /// Teleports the player into a scenario's scene, already facing the point it looks at, and
    /// waits until the scene is built on the client. The caption of the previous scenario is still
    /// on screen, so the cut drops these frames.
    private static void enterScene(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final Vec3 stand,
            final Vec3 view) {
        server.runOnServer(
                current -> {
                    healPlayer(current, playerId);
                    final ServerPlayer player = player(current, playerId);
                    player.teleportTo(
                            current.overworld(),
                            stand.x,
                            stand.y,
                            stand.z,
                            Set.of(),
                            player.getYRot(),
                            player.getXRot(),
                            false);
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, view);
                });
        context.waitTicks(6);
        ClientGameTestWaits.waitForChunkWindow(context, 4, 200);
        ClientGameTestWaits.waitForRenderSettled(context, 4, 200);
        // The view is already on the point, so this aim settles the client's own rotation without
        // a visible turn.
        ClientGameTestPlayerActions.lookAt(context, view);
    }

    private static void setDamageRules(
            final MinecraftServer server,
            final boolean disableIFrames,
            final boolean disableAttackCooldown) {
        final GameRules rules = server.overworld().getGameRules();
        rules.set(ModGameRules.disableIframes, disableIFrames, server);
        rules.set(ModGameRules.disableAttackCooldown, disableAttackCooldown, server);
    }

    private static void recordMelee(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final int targetId =
                server.computeOnServer(
                        current -> {
                            giveSword(player(current, playerId));
                            return placeTarget(
                                    current, "MeleeDummy", MELEE_TARGET, WEAPON_TARGET_HEALTH);
                        });
        enterScene(context, server, playerId, MELEE_STAND, neck(server, targetId));
        openStage(
                context,
                "showcase.ready",
                "Accelerated Damage",
                "Four rules, every hit and every effect");
        // The marker pair brackets the hold, so the title card is on screen for it.
        context.waitTicks(TITLE_CARD_TICKS);
        closeStage(context, "showcase.ready");
        meleeHalf(context, server, playerId, targetId, false);
        meleeHalf(context, server, playerId, targetId, true);
        showOverview(context, "showcase.melee", "Sword", INVINCIBILITY_AND_COOLDOWN);
        parkTargetAndWait(context, server, targetId);
        recordKnockback(
                context,
                server,
                playerId,
                new KnockCase(
                        "sword",
                        "Sword",
                        "hit",
                        "MeleeDummy",
                        SWORD_KNOCK_DISTANCE,
                        KNOCK_SHOTS,
                        true,
                        AcceleratedDamageClientGameTest::giveSword,
                        ready ->
                                ready.waitFor(
                                        client ->
                                                client.player
                                                        .getMainHandItem()
                                                        .is(Items.WOODEN_SWORD)),
                        (input, id, _) -> {
                            ClientGameTestPlayerActions.attackEntity(input, id);
                            input.waitTicks(SAME_KEY_GAP_TICKS - 1);
                        },
                        options -> options.keyAttack));
        recordMace(context, server, playerId);
        recordThorns(context, server, playerId);
        recordSkeleton(context, server, playerId);
    }

    /// The point the sword and mace stages aim at. The neck, not the middle of the body: the name
    /// tag above the head then sits near the middle of the frame instead of under the caption
    /// panel. Both weapons share it, so they share a camera pitch.
    private static Vec3 neck(final TestDedicatedServerContext server, final int targetId) {
        return chest(server, targetId).add(0.0, NECK_ABOVE_CHEST, 0.0);
    }

    /// The mace stages covering every enchantment exclusive to {@code ItemTags.MACE_ENCHANTABLE}:
    /// first Breach IV against a diamond-armoured dummy (eight swings every five ticks, showing
    /// both armour bypass and the accelerated attack bar), then Density V plus Wind Burst I in a
    /// two-smash drop-and-bounce chain where Wind Burst I's bounce is shorter than the mace's
    /// 33.3-tick vanilla cooldown.
    private static void recordMace(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final Set<ResourceKey<Enchantment>> shown = new HashSet<>();
        final int targetId =
                server.computeOnServer(
                        current -> {
                            final ServerPlayer player = player(current, playerId);
                            player.getInventory().clearContent();
                            player.getInventory()
                                    .setItem(
                                            0,
                                            enchantedStack(
                                                    current,
                                                    Items.MACE,
                                                    Map.of(
                                                            Enchantments.BREACH,
                                                            MACE_BREACH_LEVEL)));
                            player.getInventory().setSelectedSlot(0);
                            player.connection.send(new ClientboundSetHeldSlotPacket(0));
                            recordEquippedEnchantments(player, shown);
                            final int id =
                                    placeTarget(
                                            current,
                                            "MeleeDummy",
                                            MELEE_TARGET,
                                            WEAPON_TARGET_HEALTH);
                            equipDiamondArmor(player(current, id));
                            return id;
                        });
        enterScene(context, server, playerId, MELEE_STAND, neck(server, targetId));
        // The stage before leaves faster_effect_ticking on, and its tenfold attack speed
        // (AttackSpeedSync) fills the bar at once. The vanilla half turns it off, and the charge
        // then falls back to the ticks since the mace arrived over its 33.3-tick delay, so the
        // first Breach hit landed at about a third of its charge. The rules go off first, and the
        // wait lasts until both sides use the vanilla delay and have a full bar: the client's
        // attribute arrives a tick after the rule changes, so its old full bar would end the wait
        // at once.
        server.runOnServer(
                current -> {
                    setDamageRules(current, false, false);
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.fasterEffectTicking, false, current);
                });
        context.waitFor(
                client ->
                        client.player.getMainHandItem().is(Items.MACE)
                                && client.player.getCurrentItemAttackStrengthDelay()
                                        > SAME_KEY_GAP_TICKS
                                && client.player.getAttackStrengthScale(0.0F) >= 1.0F,
                MACE_COOLDOWN_FILL_TIMEOUT_TICKS);
        for (int tick = 0;
                server.computeOnServer(
                                current -> player(current, playerId).getAttackStrengthScale(0.5F))
                        < 1.0F;
                tick++) {
            if (tick >= MACE_COOLDOWN_FILL_TIMEOUT_TICKS) {
                throw new AssertionError(
                        "Expected the server's mace charge to fill within "
                                + MACE_COOLDOWN_FILL_TIMEOUT_TICKS
                                + " ticks before the Breach IV stage");
            }
            context.waitTick();
        }
        context.waitFor(
                client ->
                        client.level.getEntity(targetId) instanceof LivingEntity worn
                                && worn.getItemBySlot(EquipmentSlot.CHEST)
                                        .is(Items.DIAMOND_CHESTPLATE),
                INPUT_WAIT_TICKS);
        final float breachOffDamage = maceBreachHalf(context, server, playerId, targetId, false);
        final float breachOnDamage = maceBreachHalf(context, server, playerId, targetId, true);
        if (breachOnDamage <= breachOffDamage) {
            throw new AssertionError(
                    "Expected Breach IV mace swings to deal more damage with the rules on: "
                            + breachOffDamage
                            + " off, "
                            + breachOnDamage
                            + " on");
        }
        showOverview(context, "showcase.mace-breach", "Mace Breach IV", EFFECT_SPEED);
        parkTargetAndWait(context, server, targetId);
        final ItemStack smashTemplate =
                server.computeOnServer(
                        current -> {
                            clearArmor(player(current, targetId));
                            final ServerPlayer player = player(current, playerId);
                            player.getInventory().clearContent();
                            player.getInventory()
                                    .setItem(
                                            0,
                                            enchantedStack(
                                                    current,
                                                    Items.MACE,
                                                    Map.of(
                                                            Enchantments.DENSITY,
                                                            MACE_DENSITY_LEVEL,
                                                            Enchantments.WIND_BURST,
                                                            MACE_WIND_BURST_LEVEL)));
                            player.getInventory().setSelectedSlot(0);
                            player.connection.send(new ClientboundSetHeldSlotPacket(0));
                            recordEquippedEnchantments(player, shown);
                            setDamageRules(current, false, false);
                            current.overworld()
                                    .getGameRules()
                                    .set(ModGameRules.fasterEffectTicking, false, current);
                            placeTarget(current, "MeleeDummy", ROOF_TARGET, WEAPON_TARGET_HEALTH);
                            return player.getMainHandItem().copy();
                        });
        enterScene(context, server, playerId, ROOF_STAND, neck(server, targetId));
        context.waitFor(
                client ->
                        client.level.getEntity(targetId) instanceof LivingEntity bare
                                && bare.getItemBySlot(EquipmentSlot.CHEST).isEmpty(),
                INPUT_WAIT_TICKS);
        final float[] smashOff =
                maceSmashHalf(context, server, playerId, targetId, smashTemplate, false);
        final ItemStack usedSmashTemplate =
                server.computeOnServer(
                        current -> player(current, playerId).getMainHandItem().copy());
        final float[] smashOn =
                maceSmashHalf(context, server, playerId, targetId, usedSmashTemplate, true);
        if (smashOn[1] < smashOff[1] + MACE_SMASH_MIN_MOD_GAIN) {
            throw new AssertionError(
                    "Expected the second smash to deal at least "
                            + MACE_SMASH_MIN_MOD_GAIN
                            + " more damage with faster_effect_ticking on (the bar is full):"
                            + " off="
                            + smashOff[1]
                            + ", on="
                            + smashOn[1]);
        }
        // The dummy stands 1.2 blocks from the lens, so it leaves before the overview.
        server.runOnServer(current -> parkTarget(current, targetId));
        showOverview(context, "showcase.mace-smash", "Mace Density V + Wind Burst I", EFFECT_SPEED);
        firstPersonGust = false;
        server.runOnServer(
                current -> {
                    setDamageRules(current, false, false);
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.fasterEffectTicking, false, current);
                    parkTarget(current, targetId);
                    EnchantmentCoverage.requireCovered(
                            "showcase.mace",
                            current.registryAccess(),
                            ItemTags.MACE_ENCHANTABLE,
                            shown);
                });
    }

    /// Thorns III on the dummy's chestplate, in the sword's scene. A hit that lands sets Thorns off
    /// against the attacker, and with the invincibility window gone every hit lands, so the
    /// recording player is hurt on every swing; in vanilla the window rejects some. Thorns is a
    /// chance, so the log seeds its random sources before each hit (see {@link #THORNS_SEED}) and
    /// the mod half's assertion is that the attacker answered every landed hit and lost health.
    private static void recordThorns(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final int targetId =
                server.computeOnServer(
                        current -> {
                            giveSword(player(current, playerId));
                            final int id =
                                    placeTarget(
                                            current,
                                            "MeleeDummy",
                                            MELEE_TARGET,
                                            WEAPON_TARGET_HEALTH);
                            player(current, id)
                                    .setItemSlot(EquipmentSlot.CHEST, thornsChestplate(current));
                            // Thorns' hit pushes the attacker away from the dummy and up, which
                            // moves the crosshair off it before the next swing: without this the
                            // first hit left the player 0.62 blocks back and 0.64 up, and the
                            // second swing found a block.
                            player(current, playerId)
                                    .getAttribute(Attributes.KNOCKBACK_RESISTANCE)
                                    .setBaseValue(1.0);
                            return id;
                        });
        enterScene(context, server, playerId, MELEE_STAND, neck(server, targetId));
        context.waitFor(client -> client.player.getMainHandItem().is(Items.WOODEN_SWORD));
        context.waitFor(
                client ->
                        client.level.getEntity(targetId) instanceof LivingEntity worn
                                && worn.getItemBySlot(EquipmentSlot.CHEST)
                                        .is(Items.IRON_CHESTPLATE),
                INPUT_WAIT_TICKS);
        thornsHalf(context, server, playerId, targetId, false);
        thornsHalf(context, server, playerId, targetId, true);
        showOverview(
                context,
                "showcase.thorns",
                "Thorns III",
                INVINCIBILITY,
                List.of(
                        List.of(
                                "Attacker lowest health",
                                health(ATTACKER_LOWEST.get("showcase.thorns-off")),
                                health(ATTACKER_LOWEST.get("showcase.thorns-on")))));
        server.runOnServer(
                current -> {
                    player(current, targetId).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                    final AttributeInstance resistance =
                            player(current, playerId).getAttribute(Attributes.KNOCKBACK_RESISTANCE);
                    resistance.setBaseValue(resistance.getAttribute().value().getDefaultValue());
                    parkTarget(current, targetId);
                });
    }

    private static void thornsHalf(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final int targetId,
            final boolean rulesOn) {
        final String stage = "showcase.thorns-" + (rulesOn ? "on" : "off");
        final Caption caption =
                halfCaption(
                                "Thorns III",
                                INVINCIBILITY,
                                rulesOn,
                                "Vanilla behaviour (quick hits are weak or ignored)",
                                "Every hit lands, so Thorns hurts the attacker every time")
                        .withHealthWord("dummy");
        final float full =
                server.computeOnServer(current -> living(current, playerId).getMaxHealth());
        openStage(
                context,
                stage,
                HALF_STAGE,
                caption.counter("you " + health(full) + ", dummy " + health(WEAPON_TARGET_HEALTH)),
                caption.words(),
                idleMetrics(WEAPON_TARGET_HEALTH));
        ClientGameTestStages.pressCadence(
                context, options -> options.keyAttack, SAME_KEY_GAP_TICKS);
        openHitLog(
                server,
                stage,
                playerId,
                targetId,
                true,
                current -> {
                    setDamageRules(current, rulesOn, false);
                    resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    healPlayer(current, playerId);
                });
        for (int hit = 1; hit <= MELEE_HITS; hit++) {
            ClientGameTestPlayerActions.attackEntity(context, targetId);
            context.waitTicks(SAME_KEY_GAP_TICKS - 1);
            showHealth(
                    context,
                    server,
                    targetId,
                    stage,
                    caption,
                    "hit " + hit + ", you " + health(healthOf(server, playerId)));
        }
        final HitLog log =
                finishHalf(
                        context,
                        server,
                        stage,
                        caption,
                        "hit " + MELEE_HITS + ", you " + health(healthOf(server, playerId)),
                        MELEE_HITS,
                        rulesOn);
        final float lost = full - healthOf(server, playerId);
        System.out.println(
                "AD_THORNS "
                        + stage
                        + " landed="
                        + log.landed()
                        + " answered="
                        + log.thornsHits
                        + " damage="
                        + health(log.thornsDamage)
                        + " attackerLost="
                        + health(lost));
        if (rulesOn && (log.thornsHits != log.landed() || lost <= 0.0F)) {
            throw new AssertionError(
                    "Expected Thorns to answer each of the "
                            + log.landed()
                            + " landed hits of "
                            + stage
                            + " and to cost the attacker health, it answered "
                            + log.thornsHits
                            + " times and the attacker lost "
                            + lost);
        }
    }

    private static ItemStack thornsChestplate(final MinecraftServer server) {
        final ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        chestplate.enchant(
                server.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.THORNS),
                THORNS_LEVEL);
        return chestplate;
    }

    /// A skeleton three blocks from the dummy shoots it, in the sword's scene: with the rules off
    /// at vanilla's pace, then with them on, each half with a fresh skeleton at the same spot. Its
    /// bow draw and the pause between shots count on the compressed timeline
    /// (RangedBowAttackGoalMixin), so the caption's arrow count is what differs.
    private static void recordSkeleton(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final int targetId =
                server.computeOnServer(
                        current -> {
                            player(current, playerId).getInventory().clearContent();
                            return placeTarget(
                                    current, "MeleeDummy", MELEE_TARGET, WEAPON_TARGET_HEALTH);
                        });
        enterScene(context, server, playerId, MELEE_STAND, neck(server, targetId));
        requireFramingRejects(
                context,
                server,
                targetId,
                MELEE_STAND.add(0.0, 0.0, -FRAMING_REJECT_BLOCKS),
                "behind the camera");
        requireFramingRejects(
                context,
                server,
                targetId,
                MELEE_STAND.add(FRAMING_REJECT_BLOCKS, 0.0, SKELETON_DISTANCE),
                "beside the picture");
        requireFramingRejectsMissingEntity(context);
        final int off = skeletonHalf(context, server, playerId, targetId, false);
        final int on = skeletonHalf(context, server, playerId, targetId, true);
        showOverview(context, "showcase.skeleton", "Skeleton", EFFECT_SPEED);
        server.runOnServer(
                current -> {
                    setEffectRules(current, false);
                    parkTarget(current, targetId);
                });
        if (off < SKELETON_MIN_VANILLA_ARROWS || on < SKELETON_MIN_SPEEDUP * off) {
            throw new AssertionError(
                    "Expected the skeleton to shoot at least "
                            + SKELETON_MIN_VANILLA_ARROWS
                            + " arrows with the rules off and "
                            + SKELETON_MIN_SPEEDUP
                            + " times as many with the rules on, it shot "
                            + off
                            + " with them off and "
                            + on
                            + " with them on");
        }
    }

    /// A skeleton that can only shoot the dummy: its goals are cut down to the bow goal and it has
    /// no target goal, so nothing retargets it from the dummy to the recording player (vanilla's
    /// {@code NearestAttackableTargetGoal<Player>} would, {@code AbstractSkeleton.java:84}). It
    /// wears an iron helmet because a skeleton with an empty head slot burns in daylight.
    private static final class FilmSkeleton extends Skeleton {
        /// A shot with no spread. Vanilla spreads an arrow by {@code 14 - 4 * difficulty} ({@code
        /// RangedAttackMob.java:9-11}, from {@code AbstractSkeleton.java:170}) and the round 13
        /// take of the vanilla half lost its one arrow to it: it flew past the dummy three blocks
        /// away.
        @Override
        public float rangedAttackUncertainty(final net.minecraft.world.level.Level level) {
            return 0.0F;
        }

        private FilmSkeleton(final ServerLevel level) {
            super(EntityTypes.SKELETON, level);
            this.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            this.reassessWeaponGoal();
            this.goalSelector.removeAllGoals(goal -> !(goal instanceof RangedBowAttackGoal<?>));
            this.targetSelector.removeAllGoals(goal -> true);
            // Its bow goal strafes and backs off while it shoots (RangedBowAttackGoal.java:112),
            // which carried it out of the frame. The strafe moves it at its movement speed
            // (MoveControl.java:59-80), so with none it stays on its spot and keeps shooting.
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            this.setPermanentlyInvulnerable(true);
            this.setPersistenceRequired();
            this.setNoAi(true);
        }
    }

    /// Spawns a fresh skeleton at the skeleton spot, facing the dummy, with its AI off, and fails
    /// unless it is in its starting state: nothing in use, no target and where it was placed.
    private static int spawnSkeleton(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int targetId) {
        final Vec3 spot =
                MELEE_TARGET.add(
                        Math.sqrt(
                                SKELETON_DISTANCE * SKELETON_DISTANCE
                                        - SKELETON_BEHIND_DUMMY_BLOCKS
                                                * SKELETON_BEHIND_DUMMY_BLOCKS),
                        0.0,
                        SKELETON_BEHIND_DUMMY_BLOCKS);
        return spawnSkeletonAt(context, server, targetId, spot);
    }

    /// Spawns a fresh skeleton at {@code spot}, facing the dummy, with its AI off, fails unless it
    /// is in its starting state, and starts following its frames ({@link #checkSkeletonInFrame}).
    private static int spawnSkeletonAt(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int targetId,
            final Vec3 spot) {
        SKELETON_FRAME_FAULT = FRAME_OK;
        SKELETON_FRAMES_CHECKED = 0;
        final int skeletonId =
                server.computeOnServer(
                        current -> {
                            final FilmSkeleton skeleton = new FilmSkeleton(current.overworld());
                            skeleton.setPos(spot);
                            skeleton.lookAt(
                                    EntityAnchorArgument.Anchor.EYES,
                                    living(current, targetId).getEyePosition());
                            current.overworld().addFreshEntity(skeleton);
                            return skeleton.getId();
                        });
        context.waitFor(client -> client.level.getEntity(skeletonId) != null, INPUT_WAIT_TICKS);
        final boolean fresh =
                server.computeOnServer(
                        current -> {
                            final Skeleton skeleton = (Skeleton) entity(current, skeletonId);
                            return !skeleton.isUsingItem()
                                    && skeleton.getTarget() == null
                                    && skeleton.position().equals(spot);
                        });
        if (!fresh) {
            throw new AssertionError("Expected a fresh skeleton at " + spot + " before its half");
        }
        SKELETON_TRACKED_ID = skeletonId;
        return skeletonId;
    }

    /// Fails unless the framing check rejects a skeleton at {@code spot}. The check has to fail for
    /// a skeleton vanilla culls (outside the frustum), the case a check over the render states
    /// cannot see.
    private static void requireFramingRejects(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int targetId,
            final Vec3 spot,
            final String where) {
        final int skeletonId = spawnSkeletonAt(context, server, targetId, spot);
        context.waitTicks(FRAMING_REJECT_TICKS);
        final int fault = endSkeletonTracking();
        server.runOnServer(current -> entity(current, skeletonId).discard());
        if (fault != FRAME_CORNER_OUT) {
            throw new AssertionError(
                    "Expected the framing check to reject a skeleton "
                            + where
                            + ", it reported: "
                            + describeFrameFault(fault));
        }
    }

    /// Fails unless the framing check reports a tracked skeleton the client does not have.
    private static void requireFramingRejectsMissingEntity(final ClientGameTestContext context) {
        SKELETON_FRAME_FAULT = FRAME_OK;
        SKELETON_FRAMES_CHECKED = 0;
        SKELETON_TRACKED_ID = UNUSED_ENTITY_ID;
        context.waitTicks(FRAMING_REJECT_TICKS);
        final int fault = endSkeletonTracking();
        if (fault != FRAME_ENTITY_MISSING) {
            throw new AssertionError(
                    "Expected the framing check to reject a skeleton the client does not have, it"
                            + " reported: "
                            + describeFrameFault(fault));
        }
    }

    /// Pushes the skeleton half's caption: the arrows shot, and the dummy's health and numbers.
    private static void showSkeletonCaption(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String stage,
            final Caption caption,
            final int targetId) {
        final SkeletonReading reading =
                server.computeOnServer(
                        current ->
                                new SkeletonReading(
                                        hitLog.inputTicks.size(),
                                        living(current, targetId).getHealth(),
                                        metricsLine(weaponStats.result())));
        ClientGameTestRecorder.showStep(
                context,
                stage,
                caption.counter(
                        "arrows " + reading.arrows() + ", health " + health(reading.health())),
                caption.words(),
                reading.metrics());
        LAST_CAPTION_HEALTH = reading.health();
    }

    private record SkeletonReading(int arrows, float health, String metrics) {}

    /// One half of the skeleton volley, with the arrows the skeleton has shot and the dummy's
    /// health in the caption on every tick. The skeleton's AI starts with the half. The half fails
    /// if a counted arrow was shot at anything but the dummy, if the recording player was hurt, or
    /// if it ended off its stand.
    private static int skeletonHalf(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final int targetId,
            final boolean rulesOn) {
        final String stage = "showcase.skeleton-" + (rulesOn ? "on" : "off");
        final Caption caption =
                halfCaption(
                        "Skeleton",
                        EFFECT_SPEED,
                        rulesOn,
                        "Vanilla behaviour (the skeleton shoots at its usual pace)",
                        "The skeleton draws and shoots about ten times as often");
        final int skeletonId = spawnSkeleton(context, server, targetId);
        openStage(
                context,
                stage,
                SKELETON_STAGE,
                caption.counter("arrows 0, health " + health(WEAPON_TARGET_HEALTH)),
                caption.words(),
                idleMetrics(WEAPON_TARGET_HEALTH));
        openHitLog(
                server,
                stage,
                skeletonId,
                targetId,
                current -> {
                    setEffectRules(current, rulesOn);
                    resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    healPlayer(current, playerId);
                    final Skeleton skeleton = (Skeleton) entity(current, skeletonId);
                    skeleton.setNoAi(false);
                    skeleton.setTarget(living(current, targetId));
                });
        // The caption is pushed on every tick until the arrows have landed. The round 12 take
        // stopped after SKELETON_HALF_TICKS while the skeleton went on shooting through the hold
        // and the cut's trail, so the arrow count and the dummy's health froze on screen.
        for (int tick = 0; tick < SKELETON_HALF_TICKS; tick++) {
            context.waitTick();
            showSkeletonCaption(context, server, stage, caption, targetId);
            if (!rulesOn
                    && server.computeOnServer(_ -> hitLog.hits.size())
                            >= SKELETON_MIN_VANILLA_ARROWS) {
                break;
            }
        }
        // Ceasefire: the skeleton stops drawing, and the caption follows the arrows still in the
        // air until the last one has hit or stuck in the ground, so the number on screen is the
        // final one.
        server.runOnServer(current -> ((Skeleton) entity(current, skeletonId)).setNoAi(true));
        for (int waited = 0; ; waited++) {
            context.waitTick();
            showSkeletonCaption(context, server, stage, caption, targetId);
            final boolean inFlight =
                    server.computeOnServer(
                            current ->
                                    !current.overworld()
                                            .getEntities(
                                                    EntityTypes.ARROW,
                                                    arrow ->
                                                            !arrow.getDeltaMovement()
                                                                            .equals(Vec3.ZERO)
                                                                    && arrow.getOwner() != null
                                                                    && arrow.getOwner().getId()
                                                                            == skeletonId)
                                            .isEmpty());
            if (!inFlight) {
                break;
            }
            if (waited >= INPUT_WAIT_TICKS) {
                throw new AssertionError(
                        "Expected the arrows of "
                                + stage
                                + " to land within "
                                + INPUT_WAIT_TICKS
                                + " ticks");
            }
        }
        final HitLog log = closeHitLog(server);
        // The tail comes before the checks, which each cost a tick: the pause to the next case is
        // measured from the last number on screen.
        context.waitTicks(END_TAIL_TICKS);
        requireLastCaptionShown(stage, log);
        closeStage(context, stage);
        final boolean burning =
                server.computeOnServer(current -> entity(current, skeletonId).isOnFire());
        if (burning) {
            throw new AssertionError("Expected the skeleton of " + stage + " not to burn");
        }
        if (log.misdirectedShots > 0) {
            throw new AssertionError(
                    "Expected every arrow of "
                            + stage
                            + " to be shot at the dummy, "
                            + log.misdirectedShots
                            + " of "
                            + log.inputTicks.size()
                            + " were not");
        }
        if (!rulesOn && log.hits.size() != log.inputTicks.size()) {
            throw new AssertionError(
                    "Expected every arrow of "
                            + stage
                            + " to reach the dummy, "
                            + log.hits.size()
                            + " of "
                            + log.inputTicks.size()
                            + " did");
        }
        final float playerHealth = healthOf(server, playerId);
        final float playerFull =
                server.computeOnServer(current -> living(current, playerId).getMaxHealth());
        if (playerHealth < playerFull) {
            throw new AssertionError(
                    "Expected the skeleton of "
                            + stage
                            + " not to hurt the recording player, its health is "
                            + playerHealth);
        }
        final Vec3 standing =
                server.computeOnServer(current -> player(current, playerId).position());
        if (standing.subtract(MELEE_STAND).horizontalDistance() > STAND_DRIFT_BLOCKS) {
            throw new AssertionError(
                    "Expected the recording player to stay on its stand in "
                            + stage
                            + ", it is at "
                            + standing);
        }
        requireSkeletonInFrame(stage);
        server.runOnServer(current -> entity(current, skeletonId).discard());
        System.out.println(
                "AD_SKELETON "
                        + stage
                        + " arrows="
                        + log.inputTicks.size()
                        + " landed="
                        + log.landed());
        return log.inputTicks.size();
    }

    /// What the diamond armour did to the last hit that took health: the amount the hit offered,
    /// what got through, and the share armour blocked, next to the share it blocks against a weapon
    /// with no Breach. Breach IV takes 0.15 per level off the armour's effectiveness ({@code
    /// Enchantments.java:1197}), which {@code CombatRules.java:19-30} applies to the share of
    /// damage armour absorbs, so the readout is where the cut shows.
    private static String armourReadout(
            final TestDedicatedServerContext server, final int targetId) {
        return server.computeOnServer(
                current -> {
                    final LivingEntity target = living(current, targetId);
                    Hit landed = null;
                    for (int index = hitLog.hits.size() - 1; index >= 0; index--) {
                        final Hit hit = hitLog.hits.get(index);
                        final float taken =
                                index == hitLog.hits.size() - 1
                                        ? hit.before - target.getHealth()
                                        : hit.damage();
                        if (taken > 0.0F) {
                            landed = hit;
                            break;
                        }
                    }
                    if (landed == null) {
                        return "no hit through yet";
                    }
                    final float taken =
                            landed == hitLog.hits.getLast()
                                    ? landed.before - target.getHealth()
                                    : landed.damage();
                    final float plain =
                            CombatRules.getDamageAfterAbsorb(
                                    target,
                                    landed.amount,
                                    current.overworld().damageSources().generic(),
                                    target.getArmorValue(),
                                    (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
                    return String.format(
                            Locale.ROOT,
                            "last hit %s of %s, armour blocked %d%% (%d%% with no Breach)",
                            health(taken),
                            health(landed.amount),
                            Math.round(100.0F * (1.0F - taken / landed.amount)),
                            Math.round(100.0F * (1.0F - plain / landed.amount)));
                });
    }

    /// Eight Breach IV mace swings against a diamond-armoured dummy, one every {@link
    /// #SAME_KEY_GAP_TICKS} ticks. Breach IV subtracts 0.60 from armour effectiveness ({@code
    /// Enchantments.java:1197}, {@code CombatRules.java:16-32}), turning a 6.0-damage hit from 1.56
    /// to 5.16 through full diamond armour, while {@code faster_effect_ticking} shortens the mace's
    /// 33.3-tick attack delay to 3.3 ticks and {@code disable_i_frames} lets every swing land. The
    /// cooldown rule stays off so the crosshair attack bar refills visibly.
    private static float maceBreachHalf(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final int targetId,
            final boolean rulesOn) {
        final String stage = "showcase.mace-breach-" + (rulesOn ? "on" : "off");
        final Caption caption =
                halfCaption(
                        "Mace Breach IV",
                        EFFECT_SPEED,
                        rulesOn,
                        "Vanilla behaviour (slow bar, Breach IV cuts diamond armour)",
                        "Fast bar and no i-frames, every Breach IV hit cuts armour");
        openStage(
                context,
                stage,
                HALF_STAGE,
                caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                caption.words(),
                idleMetrics(WEAPON_TARGET_HEALTH));
        ClientGameTestStages.pressCadence(
                context, options -> options.keyAttack, SAME_KEY_GAP_TICKS);
        openHitLog(
                server,
                stage,
                playerId,
                targetId,
                current -> {
                    setDamageRules(current, rulesOn, false);
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.fasterEffectTicking, rulesOn, current);
                    resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    equipDiamondArmor(player(current, targetId));
                });
        float charge = -1.0F;
        float delay = -1.0F;
        for (int swing = 1; swing <= MACE_SWINGS; swing++) {
            ClientGameTestPlayerActions.attackEntity(context, targetId);
            for (int tick = 1; tick < SAME_KEY_GAP_TICKS; tick++) {
                context.waitTick();
                final float[] reading =
                        context.computeOnClient(
                                client ->
                                        client.player == null
                                                ? new float[] {-1.0F, -1.0F}
                                                : new float[] {
                                                    client.player.getAttackStrengthScale(0.0F),
                                                    client.player
                                                            .getCurrentItemAttackStrengthDelay()
                                                });
                charge = reading[0];
                delay = reading[1];
                System.out.println(
                        "AD_COOLDOWN "
                                + stage
                                + " swing="
                                + swing
                                + " tick="
                                + tick
                                + " charge="
                                + charge
                                + " delay="
                                + delay);
            }
            showHealth(
                    context,
                    server,
                    targetId,
                    stage,
                    caption,
                    "swing " + swing + ", " + armourReadout(server, targetId));
        }
        final HitLog log = closeHitLog(server);
        if (!rulesOn && delay <= SAME_KEY_GAP_TICKS) {
            throw new AssertionError(
                    "Expected the mace's attack delay with the effect rule off to outlast the "
                            + SAME_KEY_GAP_TICKS
                            + " ticks between swings, it is "
                            + delay);
        }
        if (rulesOn && delay >= SAME_KEY_GAP_TICKS) {
            throw new AssertionError(
                    "Expected the mace's attack delay with the effect rule on to be shorter than"
                            + " the "
                            + SAME_KEY_GAP_TICKS
                            + " ticks between swings, it is "
                            + delay);
        }
        if (rulesOn && charge < 1.0F) {
            throw new AssertionError(
                    "Expected the client's attack indicator to be full before the next swing with"
                            + " the effect rule on, its charge is "
                            + charge
                            + " and its delay "
                            + delay);
        }
        if (!rulesOn && charge >= 0.5F) {
            throw new AssertionError(
                    "Expected the client's attack indicator to be under half full before the next"
                            + " swing with the effect rule off, its charge is "
                            + charge
                            + " and its delay "
                            + delay);
        }
        final float firstHitDamage = log.hits.isEmpty() ? 0.0F : log.hits.getFirst().damage();
        if (firstHitDamage < MACE_BREACH_MIN_FIRST_HIT) {
            throw new AssertionError(
                    "Expected Breach IV to punch through diamond armour for at least "
                            + MACE_BREACH_MIN_FIRST_HIT
                            + " on the first hit of "
                            + stage
                            + ", dealt "
                            + firstHitDamage);
        }
        context.waitTicks(END_TAIL_TICKS);
        closeStage(context, stage);
        assertCadence(log, MACE_SWINGS);
        if (rulesOn) {
            assertEveryHitLands(log);
        } else {
            assertVanillaWindows(log);
        }
        return WEAPON_TARGET_HEALTH - log.finalHealth();
    }

    /// Four smashes with Density V and Wind Burst I from the first-person view, in a bay with a
    /// ceiling {@link #ROOF_HEIGHT} blocks up. The player starts against the ceiling and falls; the
    /// attack key goes down on the first tick the fall is long enough for a smash attack ({@code
    /// MaceItem.java:30, 66-71}), so every smash starts from the shortest fall the enchantment
    /// allows. Wind Burst launches the player ({@code Enchantments.java:1220}), the ceiling stops
    /// the launch, and the next fall starts at once. The inputs are the same in both halves. The
    /// mace's vanilla cooldown is 33.3 ticks ({@code MaceItem.java:42}), so with the rules off
    /// every smash after the first lands on a part-filled bar and deals little, and with {@code
    /// faster_effect_ticking} on the bar is full for every smash. The hotbar shows the bar. Returns
    /// the damage of each smash.
    private static float[] maceSmashHalf(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final int targetId,
            final ItemStack expected,
            final boolean rulesOn) {
        final String stage = "showcase.mace-smash-" + (rulesOn ? "on" : "off");
        final Caption caption =
                halfCaption(
                        "Mace Density V + Wind Burst I",
                        EFFECT_SPEED,
                        rulesOn,
                        "Vanilla behaviour (every smash after the first lands on a part-filled bar)",
                        "The bar is full again before the next smash, so every smash lands in full");
        firstPersonGust = true;
        final Vec3 neckPos = neck(server, targetId);
        final double ceilingFeet = ARENA_Y + ROOF_HEIGHT - EntityTypes.PLAYER.getHeight();
        // Wait off-camera until smash 1 has a full attack bar in both halves, then put the player
        // against the ceiling so both halves start from the same place.
        server.runOnServer(
                current -> {
                    setDamageRules(current, true, false);
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.fasterEffectTicking, rulesOn, current);
                    resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    healPlayer(current, playerId);
                    final ServerPlayer player = player(current, playerId);
                    player.setDeltaMovement(Vec3.ZERO);
                    player.teleportTo(
                            current.overworld(),
                            ROOF_STAND.x,
                            ARENA_Y,
                            ROOF_STAND.z,
                            Set.of(),
                            0.0F,
                            0.0F,
                            false);
                });
        context.waitFor(
                client ->
                        client.player != null
                                && sameWeapon(client.player.getMainHandItem(), expected)
                                && (rulesOn
                                        || client.player.getCurrentItemAttackStrengthDelay()
                                                > SAME_KEY_GAP_TICKS)
                                && client.player.getAttackStrengthScale(0.0F) >= 1.0F,
                MACE_COOLDOWN_FILL_TIMEOUT_TICKS);
        for (int tick = 0;
                server.computeOnServer(
                                current -> player(current, playerId).getAttackStrengthScale(0.5F))
                        < 1.0F;
                tick++) {
            if (tick >= MACE_COOLDOWN_FILL_TIMEOUT_TICKS) {
                throw new AssertionError(
                        "Expected the server's mace charge to fill within "
                                + MACE_COOLDOWN_FILL_TIMEOUT_TICKS
                                + " ticks before "
                                + stage);
            }
            context.waitTick();
        }
        server.runOnServer(
                current -> {
                    final ServerPlayer player = player(current, playerId);
                    player.setDeltaMovement(Vec3.ZERO);
                    player.resetFallDistance();
                    player.teleportTo(
                            current.overworld(),
                            ROOF_STAND.x,
                            ceilingFeet,
                            ROOF_STAND.z,
                            Set.of(),
                            0.0F,
                            0.0F,
                            false);
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, neckPos);
                });
        // The stage opens when the fall is nearly long enough for the first smash, so the first
        // attack follows the caption within a tick or two, as in the other scenes.
        for (int tick = 0;
                server.computeOnServer(current -> player(current, playerId).fallDistance)
                        < MIN_SMASH_FALL - SMASH_LEAD_FALL;
                tick++) {
            if (tick >= MACE_SMASH_WAIT_TICKS) {
                throw new AssertionError("Expected the player to fall in " + stage);
            }
            aimClientAt(context, neckPos);
            context.waitTick();
        }
        aimClientAt(context, neckPos);
        openStage(
                context,
                stage,
                LIVE_STAGE,
                caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                caption.words(),
                idleMetrics(WEAPON_TARGET_HEALTH));
        openHitLog(server, stage, playerId, targetId, _ -> {});
        final float[] damages = new float[MACE_SMASH_COUNT];
        final int[] smashTicks = new int[MACE_SMASH_COUNT];
        final double[] cycleApex = new double[MACE_SMASH_COUNT];
        final float[] bars = new float[MACE_SMASH_COUNT];
        for (int smash = 1; smash <= MACE_SMASH_COUNT; smash++) {
            final int index = smash - 1;
            cycleApex[index] = ARENA_Y;
            boolean landed = false;
            final int priorHits = server.computeOnServer(_ -> hitLog.hits.size());
            for (int tick = 0; tick < MACE_SMASH_WAIT_TICKS; tick++) {
                aimClientAt(context, neckPos);
                context.waitTick();
                final double[] state =
                        context.computeOnClient(
                                client -> {
                                    final LocalPlayer local = client.player;
                                    final boolean onTarget =
                                            client.hitResult instanceof EntityHitResult hit
                                                    && hit.getEntity().getId() == targetId;
                                    return new double[] {
                                        local.getY(),
                                        local.getDeltaMovement().y,
                                        onTarget ? 1.0 : 0.0,
                                        local.getAttackStrengthScale(0.0F)
                                    };
                                });
                cycleApex[index] = Math.max(cycleApex[index], state[0]);
                final double fallDistance =
                        server.computeOnServer(current -> player(current, playerId).fallDistance);
                if (state[1] < 0.0 && fallDistance > MIN_SMASH_FALL && state[2] > 0.0) {
                    bars[index] = (float) state[3];
                    System.out.println(
                            "AD_MACE_SMASH_INPUT "
                                    + stage
                                    + " smash="
                                    + smash
                                    + " y="
                                    + blocks(state[0])
                                    + " fallDistance="
                                    + blocks(fallDistance)
                                    + " bar="
                                    + blocks(state[3]));
                    ClientGameTestPlayerActions.attackEntity(context, targetId);
                    for (int wait = 0; wait < INPUT_WAIT_TICKS; wait++) {
                        context.waitTick();
                        if (server.computeOnServer(_ -> hitLog.hits.size() > priorHits)) {
                            break;
                        }
                    }
                    if (server.computeOnServer(_ -> hitLog.hits.size() <= priorHits)) {
                        throw new AssertionError(
                                "Expected smash "
                                        + smash
                                        + " to record a hit in "
                                        + stage
                                        + ": "
                                        + server.computeOnServer(_ -> hitLog.describe()));
                    }
                    smashTicks[index] =
                            server.computeOnServer(_ -> hitLog.hits.get(priorHits).tick);
                    damages[index] =
                            server.computeOnServer(
                                    current ->
                                            hitLog.hits.get(priorHits).before
                                                    - living(current, targetId).getHealth());
                    final String interval =
                            smash == 1
                                    ? ""
                                    : ", "
                                            + (smashTicks[index] - smashTicks[index - 1])
                                            + " ticks after smash "
                                            + (smash - 1);
                    showHealth(
                            context,
                            server,
                            targetId,
                            stage,
                            caption,
                            "smash "
                                    + smash
                                    + " (-"
                                    + health(damages[index])
                                    + ", bar "
                                    + Math.round(100.0F * bars[index])
                                    + "%"
                                    + interval
                                    + ")");
                    landed = true;
                    break;
                }
            }
            if (!landed) {
                throw new AssertionError(
                        "Expected smash "
                                + smash
                                + " to land in "
                                + stage
                                + " (apex "
                                + cycleApex[index]
                                + ")");
            }
        }
        // The last smash's launch ends against the ceiling too, so the film shows it.
        for (int tick = 0; tick < END_TAIL_TICKS; tick++) {
            aimClientAt(context, neckPos);
            context.waitTick();
        }
        final HitLog log = closeHitLog(server);
        System.out.println(
                "AD_MACE_SMASH "
                        + stage
                        + " damages="
                        + java.util.Arrays.toString(damages)
                        + " ticks="
                        + java.util.Arrays.toString(smashTicks)
                        + " bars="
                        + java.util.Arrays.toString(bars)
                        + " apexes="
                        + java.util.Arrays.toString(cycleApex));
        requireLastCaptionShown(stage, log);
        closeStage(context, stage);
        if (log.hits.size() < MACE_SMASH_COUNT) {
            throw new AssertionError(
                    "Expected "
                            + MACE_SMASH_COUNT
                            + " smashes in "
                            + stage
                            + ", recorded "
                            + log.hits.size());
        }
        if (damages[0] < MACE_SMASH_MIN_FIRST_DAMAGE) {
            throw new AssertionError(
                    "Expected Density V smash 1 in "
                            + stage
                            + " to deal at least "
                            + MACE_SMASH_MIN_FIRST_DAMAGE
                            + ", dealt "
                            + damages[0]);
        }
        final double vanillaDelay =
                context.computeOnClient(
                        client -> (double) client.player.getCurrentItemAttackStrengthDelay());
        for (int index = 1; index < MACE_SMASH_COUNT; index++) {
            final int interval = smashTicks[index] - smashTicks[index - 1];
            if (cycleApex[index] < ceilingFeet - ROOF_BUMP_MARGIN) {
                throw new AssertionError(
                        "Expected the player to bump the ceiling before smash "
                                + (index + 1)
                                + " of "
                                + stage
                                + ", the head came to feet y "
                                + cycleApex[index]
                                + " of "
                                + ceilingFeet);
            }
            if (!rulesOn && interval >= 33) {
                throw new AssertionError(
                        "Expected smash "
                                + (index + 1)
                                + " of "
                                + stage
                                + " to follow within the vanilla 33.3-tick cooldown, it took "
                                + interval
                                + " ticks");
            }
        }
        System.out.println("AD_MACE_DELAY " + stage + " delay=" + vanillaDelay);
        return damages;
    }

    /// Eight sword hits, one every five ticks, with the real attack key on a target pinned in
    /// place, so the player never walks or turns between hits.
    private static void meleeHalf(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final int targetId,
            final boolean rulesOn) {
        final String stage = "showcase.melee-" + (rulesOn ? "on" : "off");
        final Caption caption =
                halfCaption(
                        "Sword",
                        INVINCIBILITY_AND_COOLDOWN,
                        rulesOn,
                        "Vanilla behaviour (quick hits are weak or ignored)",
                        "Every quick hit lands in full and the attack bar stays full");
        // The rules are set and the client has the spoofed attack speed before the stage opens,
        // so the first swing follows the caption at once.
        server.runOnServer(
                current -> {
                    setDamageRules(current, rulesOn, rulesOn);
                    resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                });
        if (rulesOn) {
            // The server sends the spoofed attack speed a tick after the rule turns on.
            final double spoofed = Attributes.ATTACK_SPEED.value().sanitizeValue(Double.MAX_VALUE);
            context.waitFor(
                    client -> client.player.getAttributeValue(Attributes.ATTACK_SPEED) >= spoofed,
                    INPUT_WAIT_TICKS);
        }
        openStage(
                context,
                stage,
                HALF_STAGE,
                caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                caption.words(),
                idleMetrics(WEAPON_TARGET_HEALTH));
        ClientGameTestStages.pressCadence(
                context, options -> options.keyAttack, SAME_KEY_GAP_TICKS);
        openHitLog(
                server,
                stage,
                playerId,
                targetId,
                current -> {
                    setDamageRules(current, rulesOn, rulesOn);
                    resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                });
        float lowestCharge = 1.0F;
        for (int hit = 1; hit <= MELEE_HITS; hit++) {
            ClientGameTestPlayerActions.attackEntity(context, targetId);
            for (int tick = 1; tick < SAME_KEY_GAP_TICKS; tick++) {
                context.waitTick();
                lowestCharge =
                        Math.min(
                                lowestCharge,
                                context.computeOnClient(
                                        client -> client.player.getAttackStrengthScale(0.0F)));
            }
            showHealth(context, server, targetId, stage, caption, "hit " + hit);
        }
        System.out.println("AD_BAR " + stage + " lowestCharge=" + lowestCharge);
        finishHalf(context, server, stage, caption, "hit " + MELEE_HITS, MELEE_HITS, rulesOn);
        if (rulesOn && lowestCharge < 1.0F) {
            throw new AssertionError(
                    "Expected the attack bar to stay full in "
                            + stage
                            + ", the client's charge fell to "
                            + lowestCharge);
        }
        if (!rulesOn && lowestCharge >= 1.0F) {
            throw new AssertionError(
                    "Expected the attack bar to empty after a swing in "
                            + stage
                            + ", the client's charge stayed at "
                            + lowestCharge);
        }
    }

    private static void equipBow(final ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(Items.BOW));
        player.getInventory().setItem(8, new ItemStack(Items.ARROW, 64));
        player.getInventory().setSelectedSlot(0);
        player.connection.send(new ClientboundSetHeldSlotPacket(0));
    }

    /// One draw and release of the bow: a full-power arrow under instant_shoot.
    private static void shootBow(final ClientGameTestContext context) {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(SAME_KEY_GAP_TICKS - BOW_PRESS_TICKS);
    }

    /// The hotbar key of {@code slot}, then the use key: a loaded crossbow fires and a splash
    /// potion is thrown on the press, and a trident on the release a tick later.
    private static void useHotbarSlot(final ClientGameTestContext context, final int slot) {
        context.getInput().pressKey(options -> options.keyHotbarSlots[slot]);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(SAME_KEY_GAP_TICKS - HOTBAR_PRESS_TICKS);
    }

    private static void recordBow(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final int targetId =
                server.computeOnServer(
                        current -> {
                            equipBow(player(current, playerId));
                            current.overworld()
                                    .getGameRules()
                                    .set(ModGameRules.instantShoot, true, current);
                            return placeTarget(
                                    current, "BowDummy", RANGE_TARGET, WEAPON_TARGET_HEALTH);
                        });
        enterScene(context, server, playerId, RANGE_STAND, chest(server, targetId));
        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
        // The client's own hand must hold the bow: MultiPlayerGameMode#useItem sends no packet
        // while the client's carried item is empty, whatever the server's main hand holds.
        context.waitFor(client -> client.player.getMainHandItem().is(Items.BOW));
        firstPersonProjectiles = true;
        for (boolean rulesOn : new boolean[] {false, true}) {
            final String stage = "showcase.bow-" + (rulesOn ? "on" : "off");
            final Caption caption =
                    halfCaption(
                            "Bow",
                            INVINCIBILITY,
                            rulesOn,
                            "Vanilla behaviour (follow-up arrows do almost nothing)",
                            "Every arrow does its full damage");
            openStage(
                    context,
                    stage,
                    HALF_STAGE,
                    caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                    caption.words(),
                    idleMetrics(WEAPON_TARGET_HEALTH));
            ClientGameTestStages.pressCadence(
                    context, options -> options.keyUse, SAME_KEY_GAP_TICKS);
            openHitLog(
                    server,
                    stage,
                    playerId,
                    targetId,
                    current -> {
                        setDamageRules(current, rulesOn, false);
                        resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    });
            for (int shot = 1; shot <= BOW_SHOTS; shot++) {
                shootBow(context);
                showHealth(context, server, targetId, stage, caption, "shot " + shot);
            }
            finishHalf(context, server, stage, caption, "shot " + BOW_SHOTS, BOW_SHOTS, rulesOn);
        }
        showOverview(context, "showcase.bow", "Bow", INVINCIBILITY);
        parkTargetAndWait(context, server, targetId);
        recordKnockback(
                context,
                server,
                playerId,
                new KnockCase(
                        "bow",
                        "Bow",
                        "arrow",
                        "BowDummy",
                        RANGE_KNOCK_DISTANCE,
                        KNOCK_SHOTS,
                        false,
                        AcceleratedDamageClientGameTest::equipBow,
                        ready ->
                                ready.waitFor(
                                        client -> client.player.getMainHandItem().is(Items.BOW)),
                        (input, _, _) -> shootBow(input),
                        options -> options.keyUse));
        firstPersonProjectiles = false;
    }

    /// Eight weapons in the hotbar, one per slot, fired one after another from {@code stand} at the
    /// point {@code aim} picks on the target: the hotbar key and then the use key. Nothing of the
    /// half may hurt the recording player. A projectile weapon ({@code firstPerson}) is filmed from
    /// the player's own eyes, and {@code knock}, when given, adds its knockback stages.
    private static void recordLoadedHotbar(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final String name,
            final String subject,
            final String offWords,
            final String onWords,
            final String dummy,
            final Vec3 targetPosition,
            final Vec3 stand,
            final Function<Entity, Vec3> aim,
            final IntFunction<ItemStack> weapon,
            final boolean firstPerson,
            final KnockCase knock) {
        final int targetId =
                server.computeOnServer(
                        current -> {
                            current.overworld()
                                    .getGameRules()
                                    .set(ModGameRules.instantShoot, true, current);
                            fillHotbar(player(current, playerId), weapon);
                            return placeTarget(
                                    current, dummy, targetPosition, WEAPON_TARGET_HEALTH);
                        });
        final Vec3 view = server.computeOnServer(current -> aim.apply(entity(current, targetId)));
        enterScene(context, server, playerId, stand, view);
        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
        firstPersonProjectiles = firstPerson;
        for (boolean rulesOn : new boolean[] {false, true}) {
            final String stage = "showcase." + name + "-" + (rulesOn ? "on" : "off");
            final Caption caption = halfCaption(subject, INVINCIBILITY, rulesOn, offWords, onWords);
            server.runOnServer(current -> fillHotbar(player(current, playerId), weapon));
            waitForClientHotbar(context, weapon);
            openStage(
                    context,
                    stage,
                    HALF_STAGE,
                    caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                    caption.words(),
                    idleMetrics(WEAPON_TARGET_HEALTH));
            ClientGameTestStages.pressCadence(
                    context, options -> options.keyUse, SAME_KEY_GAP_TICKS);
            openHitLog(
                    server,
                    stage,
                    playerId,
                    targetId,
                    current -> {
                        setDamageRules(current, rulesOn, false);
                        resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    });
            for (int shot = 1; shot <= HOTBAR_SHOTS; shot++) {
                useHotbarSlot(context, shot - 1);
                showHealth(context, server, targetId, stage, caption, "shot " + shot);
            }
            finishHalf(
                    context, server, stage, caption, "shot " + HOTBAR_SHOTS, HOTBAR_SHOTS, rulesOn);
            final float[] playerHealth =
                    server.computeOnServer(
                            current -> {
                                final ServerPlayer player = player(current, playerId);
                                return new float[] {player.getHealth(), player.getMaxHealth()};
                            });
            if (playerHealth[0] < playerHealth[1]) {
                throw new AssertionError(
                        "Expected "
                                + stage
                                + " to leave the recording player unhurt, its health is "
                                + playerHealth[0]);
            }
        }
        showOverview(context, "showcase." + name, subject, INVINCIBILITY);
        parkTargetAndWait(context, server, targetId);
        if (knock != null) {
            recordKnockback(context, server, playerId, knock);
        }
        firstPersonProjectiles = false;
    }

    /// Unenchanted trident (plus knockback), then every enchantment exclusive to {@code
    /// ItemTags.TRIDENT_ENCHANTABLE}: Impaling V against an aquatic mob, Loyalty III returning a
    /// single trident inside the vanilla i-frame window, Channeling I summoning lightning during a
    /// thunderstorm, and Riptide III launching through a recessed water pool.
    private static void recordTrident(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final Set<ResourceKey<Enchantment>> shown = new HashSet<>();
        final IntFunction<ItemStack> plain = slot -> new ItemStack(Items.TRIDENT);
        recordLoadedHotbar(
                context,
                server,
                playerId,
                "trident",
                "Trident",
                "Vanilla behaviour (follow-up throws do almost nothing)",
                "Every throw does its full damage",
                "TridentDummy",
                RANGE_TARGET,
                RANGE_STAND,
                AcceleratedDamageClientGameTest::chest,
                plain,
                true,
                hotbarKnock(
                        "trident",
                        "Trident",
                        "trident",
                        "TridentDummy",
                        RANGE_KNOCK_DISTANCE,
                        plain));
        recordTridentImpaling(context, server, playerId, shown);
        recordTridentLoyalty(context, server, playerId, shown);
        recordTridentChanneling(context, server, playerId, shown);
        recordTridentRiptide(context, server, playerId, shown);
        server.runOnServer(
                current ->
                        EnchantmentCoverage.requireCovered(
                                "showcase.trident",
                                current.registryAccess(),
                                ItemTags.TRIDENT_ENCHANTABLE,
                                shown));
    }

    /// Impaling V against an aquatic mob ({@code EntityTypes.TURTLE}, in {@code
    /// EntityTypeTags.SENSITIVE_TO_IMPALING} via {@code EntityTypeTags.AQUATIC}, {@code
    /// EntityTypeTagsProvider.java:136, 175}). Turtles breathe air, so the target sits on land
    /// without a tank or drying damage. Each landed throw deals 8.0 + 12.5 = 20.5 damage ({@code
    /// Enchantments.java:970}, {@code ThrownTrident.java:122-126}).
    private static void recordTridentImpaling(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final Set<ResourceKey<Enchantment>> shown) {
        final ItemStack impalingTemplate =
                server.computeOnServer(
                        current ->
                                enchantedStack(
                                        current,
                                        Items.TRIDENT,
                                        Map.of(Enchantments.IMPALING, TRIDENT_IMPALING_LEVEL)));
        final IntFunction<ItemStack> weapon = slot -> impalingTemplate.copy();
        final int turtleId =
                server.computeOnServer(
                        current -> {
                            current.overworld()
                                    .getGameRules()
                                    .set(ModGameRules.instantShoot, true, current);
                            fillHotbar(player(current, playerId), weapon);
                            recordEquippedEnchantments(player(current, playerId), shown);
                            final int id =
                                    spawnMob(
                                            current,
                                            EntityTypes.TURTLE,
                                            "ImpalingTarget",
                                            RANGE_TARGET);
                            final LivingEntity turtle = living(current, id);
                            turtle.getAttribute(Attributes.MAX_HEALTH)
                                    .setBaseValue(WEAPON_TARGET_HEALTH);
                            turtle.setHealth(WEAPON_TARGET_HEALTH);
                            turtle.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
                            turtle.setYRot(TRIDENT_TARGET_YAW);
                            turtle.setYHeadRot(TRIDENT_TARGET_YAW);
                            turtle.setYBodyRot(TRIDENT_TARGET_YAW);
                            return id;
                        });
        enterScene(context, server, playerId, RANGE_STAND, chest(server, turtleId));
        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
        firstPersonProjectiles = true;
        for (boolean rulesOn : new boolean[] {false, true}) {
            final String stage = "showcase.trident-impaling-" + (rulesOn ? "on" : "off");
            final Caption caption =
                    halfCaption(
                            "Trident Impaling V",
                            INVINCIBILITY,
                            rulesOn,
                            "Vanilla behaviour (Impaling hits aquatic mobs hard, follow-ups drop)",
                            "Every Impaling V throw lands 20.5 damage on the aquatic target");
            server.runOnServer(
                    current -> {
                        fillHotbar(player(current, playerId), weapon);
                        recordEquippedEnchantments(player(current, playerId), shown);
                    });
            waitForClientHotbar(context, weapon);
            openStage(
                    context,
                    stage,
                    HALF_STAGE,
                    caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                    caption.words(),
                    idleMetrics(WEAPON_TARGET_HEALTH));
            ClientGameTestStages.pressCadence(
                    context, options -> options.keyUse, SAME_KEY_GAP_TICKS);
            openHitLog(
                    server,
                    stage,
                    playerId,
                    turtleId,
                    current -> {
                        setDamageRules(current, rulesOn, false);
                        final LivingEntity turtle = living(current, turtleId);
                        turtle.setHealth(WEAPON_TARGET_HEALTH);
                        turtle.damageCooldownTime = 0;
                        turtle.setDeltaMovement(Vec3.ZERO);
                        turtle.setPos(RANGE_TARGET.x, RANGE_TARGET.y, RANGE_TARGET.z);
                    });
            for (int shot = 1; shot <= HOTBAR_SHOTS; shot++) {
                useHotbarSlot(context, shot - 1);
                showHealth(context, server, turtleId, stage, caption, "shot " + shot);
            }
            final HitLog log =
                    finishHalf(
                            context,
                            server,
                            stage,
                            caption,
                            "shot " + HOTBAR_SHOTS,
                            HOTBAR_SHOTS,
                            rulesOn);
            for (Hit hit : log.hits) {
                if (hit.damage() > 0.0F && hit.damage() < IMPALING_MIN_HIT_DAMAGE) {
                    throw new AssertionError(
                            "Expected Impaling V on an aquatic target in "
                                    + stage
                                    + " to deal at least "
                                    + IMPALING_MIN_HIT_DAMAGE
                                    + ", dealt "
                                    + hit.damage());
                }
            }
        }
        showOverview(context, "showcase.trident-impaling", "Trident Impaling V", INVINCIBILITY);
        server.runOnServer(
                current -> {
                    setDamageRules(current, false, false);
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.instantShoot, false, current);
                    current.overworld()
                            .getEntities(EntityTypes.TRIDENT, _ -> true)
                            .forEach(Entity::discard);
                    parkTarget(current, turtleId);
                });
        firstPersonProjectiles = false;
    }

    /// One Loyalty III trident in slot 0, thrown repeatedly from {@link #LOYALTY_STAND} (2.5 blocks
    /// from the dummy). At 2.5 blocks, Loyalty III returns the trident to the player's hand in 6-7
    /// ticks ({@code ThrownTrident.java:69-94, 171-173}), inside vanilla's 10-tick damage cooldown
    /// window, so vanilla drops half the returning throws while {@code disable_i_frames} lands all
    /// six.
    private static void recordTridentLoyalty(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final Set<ResourceKey<Enchantment>> shown) {
        final ItemStack loyaltyTemplate =
                server.computeOnServer(
                        current ->
                                enchantedStack(
                                        current,
                                        Items.TRIDENT,
                                        Map.of(Enchantments.LOYALTY, TRIDENT_LOYALTY_LEVEL)));
        final int targetId =
                server.computeOnServer(
                        current -> {
                            current.overworld()
                                    .getGameRules()
                                    .set(ModGameRules.instantShoot, true, current);
                            final ServerPlayer player = player(current, playerId);
                            player.getInventory().clearContent();
                            player.getInventory().setItem(0, loyaltyTemplate.copy());
                            player.getInventory().setSelectedSlot(0);
                            player.connection.send(new ClientboundSetHeldSlotPacket(0));
                            recordEquippedEnchantments(player, shown);
                            return placeTarget(
                                    current, "TridentDummy", RANGE_TARGET, WEAPON_TARGET_HEALTH);
                        });
        enterScene(context, server, playerId, LOYALTY_STAND, chest(server, targetId));
        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
        firstPersonProjectiles = true;
        for (boolean rulesOn : new boolean[] {false, true}) {
            final String stage = "showcase.trident-loyalty-" + (rulesOn ? "on" : "off");
            final Caption caption =
                    halfCaption(
                            "Trident Loyalty III",
                            INVINCIBILITY,
                            rulesOn,
                            "Vanilla behaviour (quick Loyalty returns hit inside i-frames)",
                            "Every Loyalty III return lands full damage");
            server.runOnServer(
                    current -> {
                        current.overworld()
                                .getEntities(EntityTypes.TRIDENT, _ -> true)
                                .forEach(Entity::discard);
                        final ServerPlayer player = player(current, playerId);
                        player.getInventory().clearContent();
                        player.getInventory().setItem(0, loyaltyTemplate.copy());
                        player.getInventory().setSelectedSlot(0);
                        player.connection.send(new ClientboundSetHeldSlotPacket(0));
                        recordEquippedEnchantments(player, shown);
                    });
            context.waitFor(
                    client -> sameWeapon(client.player.getMainHandItem(), loyaltyTemplate),
                    INPUT_WAIT_TICKS);
            openStage(
                    context,
                    stage,
                    HALF_STAGE,
                    caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                    caption.words(),
                    idleMetrics(WEAPON_TARGET_HEALTH));
            openHitLog(
                    server,
                    stage,
                    playerId,
                    targetId,
                    current -> {
                        setDamageRules(current, rulesOn, false);
                        resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    });
            for (int shot = 1; shot <= LOYALTY_THROWS; shot++) {
                context.waitFor(
                        client -> client.player.getMainHandItem().is(Items.TRIDENT),
                        INPUT_WAIT_TICKS);
                context.getInput().pressKey(options -> options.keyUse);
                context.waitTicks(SAME_KEY_GAP_TICKS - BOW_PRESS_TICKS);
                showHealth(context, server, targetId, stage, caption, "throw " + shot);
            }
            for (int waited = 0; ; waited++) {
                final boolean done =
                        server.computeOnServer(
                                        current ->
                                                hitLog.inputTicks.size() >= LOYALTY_THROWS
                                                        && hitLog.hits.size()
                                                                >= hitLog.inputTicks.size())
                                && context.computeOnClient(
                                        client ->
                                                client.player.getMainHandItem().is(Items.TRIDENT));
                if (done) {
                    break;
                }
                if (waited >= INPUT_WAIT_TICKS) {
                    throw new AssertionError(
                            "Expected the Loyalty III trident of "
                                    + stage
                                    + " to hit and return: "
                                    + server.computeOnServer(_ -> hitLog.describe()));
                }
                context.waitTick();
                showHealth(context, server, targetId, stage, caption, "throw " + LOYALTY_THROWS);
            }
            showHealth(context, server, targetId, stage, caption, "throw " + LOYALTY_THROWS);
            final HitLog log = closeHitLog(server);
            context.waitTicks(END_TAIL_TICKS);
            requireLastCaptionShown(stage, log);
            closeStage(context, stage);
            if (log.inputTicks.size() != LOYALTY_THROWS) {
                throw new AssertionError(
                        "Expected "
                                + LOYALTY_THROWS
                                + " Loyalty throws in "
                                + stage
                                + ", saw "
                                + log.inputTicks.size()
                                + ": "
                                + log.describe());
            }
            if (log.minGap() < SAME_KEY_GAP_TICKS) {
                throw new AssertionError(
                        "Expected Loyalty throws in "
                                + stage
                                + " to stay at least "
                                + SAME_KEY_GAP_TICKS
                                + " ticks apart, min gap was "
                                + log.minGap());
            }
            if (rulesOn) {
                assertEveryHitLands(log);
            } else {
                assertVanillaWindows(log);
            }
        }
        server.runOnServer(
                current -> {
                    setDamageRules(current, false, false);
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.instantShoot, false, current);
                    current.overworld()
                            .getEntities(EntityTypes.TRIDENT, _ -> true)
                            .forEach(Entity::discard);
                });
        showOverview(context, "showcase.trident-loyalty", "Trident Loyalty III", INVINCIBILITY);
        parkTargetAndWait(context, server, targetId);
        firstPersonProjectiles = false;
    }

    /// Eight Channeling I tridents during a thunderstorm under open sky ({@code
    /// Enchantments.java:1049-1079}). Channeling runs in {@code ThrownTrident#onHitEntity} only
    /// when {@code entity.hurtOrSimulate} returns true ({@code ThrownTrident.java:130-136}), so
    /// vanilla summons lightning on half the throws while {@code disable_i_frames} lands every
    /// throw, summons eight bolts and lets lightning ticks deal full damage too.
    private static void recordTridentChanneling(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final Set<ResourceKey<Enchantment>> shown) {
        final ItemStack channelingTemplate =
                server.computeOnServer(
                        current ->
                                enchantedStack(
                                        current,
                                        Items.TRIDENT,
                                        Map.of(Enchantments.CHANNELING, TRIDENT_CHANNELING_LEVEL)));
        final IntFunction<ItemStack> weapon = slot -> channelingTemplate.copy();
        final int targetId =
                server.computeOnServer(
                        current -> {
                            setWeather(current, true, true);
                            current.overworld()
                                    .getGameRules()
                                    .set(ModGameRules.instantShoot, true, current);
                            fillHotbar(player(current, playerId), weapon);
                            recordEquippedEnchantments(player(current, playerId), shown);
                            return placeTarget(
                                    current,
                                    "TridentDummy",
                                    RANGE_TARGET,
                                    CHANNELING_TARGET_HEALTH);
                        });
        enterScene(context, server, playerId, RANGE_STAND, chest(server, targetId));
        waitForClientWeather(context, true);
        ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
        firstPersonProjectiles = true;
        final int[] bolts = new int[2];
        final float[] damage = new float[2];
        try {
            for (int half = 0; half < 2; half++) {
                final boolean rulesOn = half == 1;
                final String stage = "showcase.trident-channeling-" + (rulesOn ? "on" : "off");
                final Caption caption =
                        halfCaption(
                                "Trident Channeling",
                                INVINCIBILITY,
                                rulesOn,
                                "Vanilla behaviour (only landed throws summon lightning)",
                                "Every throw lands and summons a lightning bolt");
                server.runOnServer(
                        current -> {
                            setWeather(current, true, true);
                            current.overworld()
                                    .getEntities(EntityTypes.TRIDENT, _ -> true)
                                    .forEach(Entity::discard);
                            current.overworld()
                                    .getEntities(EntityTypes.LIGHTNING_BOLT, _ -> true)
                                    .forEach(Entity::discard);
                            clearFireAround(current.overworld(), RANGE_TARGET);
                            fillHotbar(player(current, playerId), weapon);
                            recordEquippedEnchantments(player(current, playerId), shown);
                        });
                waitForClientHotbar(context, weapon);
                waitForClientWeather(context, true);
                openStage(
                        context,
                        stage,
                        HALF_STAGE,
                        caption.counter("bolts 0, health " + health(CHANNELING_TARGET_HEALTH)),
                        caption.words(),
                        idleMetrics(CHANNELING_TARGET_HEALTH, CHANNELING_NOUN));
                ClientGameTestStages.pressCadence(
                        context, options -> options.keyUse, SAME_KEY_GAP_TICKS);
                openHitLog(
                        server,
                        stage,
                        playerId,
                        targetId,
                        false,
                        source ->
                                source.is(DamageTypes.TRIDENT)
                                        || source.is(DamageTypes.LIGHTNING_BOLT),
                        CHANNELING_NOUN,
                        true,
                        current -> {
                            setDamageRules(current, rulesOn, false);
                            resetTarget(current, targetId, CHANNELING_TARGET_HEALTH);
                            healPlayer(current, playerId);
                        });
                for (int shot = 1; shot <= HOTBAR_SHOTS; shot++) {
                    useHotbarSlot(context, shot - 1);
                    final int boltCount = server.computeOnServer(_ -> hitLog.lightningBolts);
                    showHealth(context, server, targetId, stage, caption, "bolts " + boltCount);
                }
                for (int waited = 0; ; waited++) {
                    final boolean landed =
                            server.computeOnServer(
                                    _ ->
                                            hitLog.inputTicks.size() >= HOTBAR_SHOTS
                                                    && hitLog.tridentHits.size() >= HOTBAR_SHOTS);
                    if (landed) {
                        break;
                    }
                    if (waited >= INPUT_WAIT_TICKS) {
                        throw new AssertionError(
                                "Expected all Channeling tridents of "
                                        + stage
                                        + " to hit: "
                                        + server.computeOnServer(_ -> hitLog.describe()));
                    }
                    context.waitTick();
                    final int boltCount = server.computeOnServer(_ -> hitLog.lightningBolts);
                    showHealth(context, server, targetId, stage, caption, "bolts " + boltCount);
                }
                for (int tick = 0; tick < CHANNELING_BOLT_WAIT_TICKS; tick++) {
                    context.waitTick();
                    final int boltCount = server.computeOnServer(_ -> hitLog.lightningBolts);
                    showHealth(context, server, targetId, stage, caption, "bolts " + boltCount);
                }
                final int finalBolts = server.computeOnServer(_ -> hitLog.lightningBolts);
                showHealth(context, server, targetId, stage, caption, "bolts " + finalBolts);
                final HitLog log = closeHitLog(server);
                bolts[half] = log.lightningBolts;
                damage[half] = CHANNELING_TARGET_HEALTH - log.finalHealth();
                System.out.println(
                        "AD_CHANNELING "
                                + stage
                                + " bolts="
                                + bolts[half]
                                + " damage="
                                + health(damage[half]));
                context.waitTicks(END_TAIL_TICKS);
                requireLastCaptionShown(stage, log);
                closeStage(context, stage);
                assertCadence(log, HOTBAR_SHOTS);
                final float[] playerHealth =
                        server.computeOnServer(
                                current -> {
                                    final ServerPlayer player = player(current, playerId);
                                    return new float[] {player.getHealth(), player.getMaxHealth()};
                                });
                if (playerHealth[0] < playerHealth[1]) {
                    throw new AssertionError(
                            "Expected "
                                    + stage
                                    + " to leave the recording player unhurt, its health is "
                                    + playerHealth[0]);
                }
            }
            showOverview(
                    context, "showcase.trident-channeling", "Trident Channeling", INVINCIBILITY);
            if (bolts[0] < 1 || bolts[1] < HOTBAR_SHOTS || bolts[1] <= bolts[0]) {
                throw new AssertionError(
                        "Expected Channeling to summon lightning in both halves and all "
                                + HOTBAR_SHOTS
                                + " bolts with disable_i_frames on: off="
                                + bolts[0]
                                + ", on="
                                + bolts[1]);
            }
            if (damage[1] <= damage[0]) {
                throw new AssertionError(
                        "Expected Channeling to deal more total damage with disable_i_frames on:"
                                + " off="
                                + damage[0]
                                + ", on="
                                + damage[1]);
            }
        } finally {
            server.runOnServer(
                    current -> {
                        setWeather(current, false, false);
                        setDamageRules(current, false, false);
                        current.overworld()
                                .getGameRules()
                                .set(ModGameRules.instantShoot, false, current);
                        current.overworld()
                                .getEntities(EntityTypes.TRIDENT, _ -> true)
                                .forEach(Entity::discard);
                        current.overworld()
                                .getEntities(EntityTypes.LIGHTNING_BOLT, _ -> true)
                                .forEach(Entity::discard);
                        clearFireAround(current.overworld(), RANGE_TARGET);
                    });
            waitForClientWeather(context, false);
            parkTargetAndWait(context, server, targetId);
            firstPersonProjectiles = false;
        }
    }

    /// Two back-to-back Riptide III launches across a shallow water trough in third-person back
    /// view. INSTANT_SHOOT stays off in this scene. Riptide's 10-tick charge stays vanilla with
    /// FASTER_EFFECT_TICKING ({@code LivingEntityItemUseMixin.java:94-114}) because the client
    /// applies the launch velocity itself ({@code MultiPlayerGameMode.java:524-527}), and a spin
    /// attack ends on first contact ({@code LivingEntity.java:3250-3251}). The second hit cannot
    /// land inside the trident's 18.18-tick attack cooldown ({@code TridentItem.java:43}): a launch
    /// from the floor lifts the player out of the water ({@code TridentItem.java:104-106}), and the
    /// next charge can start only back in it ({@code TridentItem.java:129}). The hits land 19 ticks
    /// apart at the earliest (rehearsal r21), so both halves deal the same damage and the scene
    /// shows Riptide unchanged.
    private static void recordTridentRiptide(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final Set<ResourceKey<Enchantment>> shown) {
        final ItemStack riptideTemplate =
                server.computeOnServer(
                        current ->
                                enchantedStack(
                                        current,
                                        Items.TRIDENT,
                                        Map.of(Enchantments.RIPTIDE, TRIDENT_RIPTIDE_LEVEL)));
        final int targetId =
                server.computeOnServer(
                        current -> {
                            current.overworld()
                                    .getGameRules()
                                    .set(ModGameRules.instantShoot, false, current);
                            final ServerPlayer player = player(current, playerId);
                            player.getInventory().clearContent();
                            player.getInventory().setItem(0, riptideTemplate.copy());
                            player.getInventory().setSelectedSlot(0);
                            player.connection.send(new ClientboundSetHeldSlotPacket(0));
                            recordEquippedEnchantments(player, shown);
                            return placeTarget(
                                    current, "TridentDummy", RIPTIDE_TARGET, WEAPON_TARGET_HEALTH);
                        });
        final Vec3 targetChest = chest(server, targetId);
        enterScene(context, server, playerId, RIPTIDE_STAND, targetChest);
        final float[] damage = new float[2];
        for (int half = 0; half < 2; half++) {
            final boolean rulesOn = half == 1;
            final String stage = "showcase.trident-riptide-" + (rulesOn ? "on" : "off");
            final Caption caption =
                    halfCaption(
                            "Trident Riptide III",
                            INVINCIBILITY_AND_COOLDOWN,
                            rulesOn,
                            "Vanilla behaviour (10-tick charge, each spin hit lands in full)",
                            "The charge is still 10 ticks, because only the player's own client can launch a Riptide");
            server.runOnServer(
                    current -> {
                        setDamageRules(current, rulesOn, rulesOn);
                        current.overworld()
                                .getGameRules()
                                .set(ModGameRules.fasterEffectTicking, rulesOn, current);
                        current.overworld()
                                .getGameRules()
                                .set(ModGameRules.instantShoot, false, current);
                        resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                        healPlayer(current, playerId);
                        final ServerPlayer player = player(current, playerId);
                        player.getInventory().clearContent();
                        player.getInventory().setItem(0, riptideTemplate.copy());
                        player.getInventory().setSelectedSlot(0);
                        player.connection.send(new ClientboundSetHeldSlotPacket(0));
                        recordEquippedEnchantments(player, shown);
                        player.setDeltaMovement(Vec3.ZERO);
                        player.teleportTo(
                                current.overworld(),
                                RIPTIDE_STAND.x,
                                RIPTIDE_STAND.y,
                                RIPTIDE_STAND.z,
                                Set.of(),
                                0.0F,
                                0.0F,
                                false);
                        player.lookAt(EntityAnchorArgument.Anchor.EYES, targetChest);
                    });
            context.waitFor(
                    client ->
                            client.player != null
                                    && sameWeapon(client.player.getMainHandItem(), riptideTemplate)
                                    && client.player.isInWater()
                                    && client.player.getAttackStrengthScale(0.0F) >= 1.0F,
                    MACE_COOLDOWN_FILL_TIMEOUT_TICKS);
            aimClientAt(context, targetChest);
            context.waitTick();
            openThirdPersonStage(
                    context,
                    stage,
                    LIVE_STAGE,
                    "Third-person view shows the Riptide launch across the water pool",
                    caption.counter("health " + health(WEAPON_TARGET_HEALTH)),
                    caption.words(),
                    idleMetrics(WEAPON_TARGET_HEALTH));
            openHitLog(server, stage, playerId, targetId, _ -> {});
            double maxZ = RIPTIDE_STAND.z;
            // The next launch starts charging the moment the player is back in the water, the
            // earliest vanilla allows, so the scene shows the hits as close as Riptide can land
            // them. A held key retries the use only every 4 ticks after the out-of-water attempt
            // fails (rightClickDelay, Minecraft.java:1965), so the key is pressed fresh once the
            // player is in the water.
            try {
                context.getInput().holdKey(options -> options.keyUse);
                for (int launch = 1; launch <= RIPTIDE_LAUNCHES; launch++) {
                    // Aiming level keeps the camera out of the trough floor
                    // (Camera.getMaxZoom, Camera.java:298-317).
                    final Vec3 eye =
                            context.computeOnClient(client -> client.player.getEyePosition());
                    aimClientAt(
                            context,
                            eye.add(RIPTIDE_TARGET.subtract(RIPTIDE_STAND).multiply(1, 0, 1)));
                    context.waitFor(
                            client ->
                                    client.player != null
                                            && client.player.isInWater()
                                            && !client.player.isAutoSpinAttack()
                                            && client.player.getTicksUsingItem()
                                                    >= RIPTIDE_HOLD_TICKS,
                            RIPTIDE_CHARGE_WAIT_TICKS);
                    context.getInput().releaseKey(options -> options.keyUse);
                    final int expectedHits = launch;
                    boolean hitLanded = false;
                    for (int waited = 0; waited < RIPTIDE_HIT_WAIT_TICKS; waited++) {
                        context.waitTick();
                        final double playerZ =
                                server.computeOnServer(current -> player(current, playerId).getZ());
                        if (playerZ > maxZ) {
                            maxZ = playerZ;
                        }
                        if (server.computeOnServer(_ -> hitLog.hits.size() >= expectedHits)) {
                            hitLanded = true;
                            break;
                        }
                    }
                    if (hitLanded && launch < RIPTIDE_LAUNCHES) {
                        context.waitFor(
                                client ->
                                        client.player != null
                                                && client.player.isInWater()
                                                && !client.player.isAutoSpinAttack(),
                                RIPTIDE_CHARGE_WAIT_TICKS);
                        context.getInput().holdKey(options -> options.keyUse);
                    }
                    if (hitLanded) {
                        showHealth(context, server, targetId, stage, caption, "launch " + launch);
                    }
                    if (!hitLanded) {
                        throw new AssertionError(
                                "Expected Riptide launch "
                                        + launch
                                        + " to hit the dummy in "
                                        + stage
                                        + ": "
                                        + server.computeOnServer(_ -> hitLog.describe()));
                    }
                }
            } finally {
                context.getInput().releaseKey(options -> options.keyUse);
            }
            context.waitTicks(END_TAIL_TICKS);
            final HitLog log = closeHitLog(server);
            damage[half] = WEAPON_TARGET_HEALTH - log.finalHealth();
            System.out.println(
                    "AD_RIPTIDE "
                            + stage
                            + " hits="
                            + log.hits.size()
                            + " damage="
                            + health(damage[half])
                            + " maxZ="
                            + blocks(maxZ));
            closeThirdPersonStage(context, stage);
            if (maxZ < RIPTIDE_STAND.z + RIPTIDE_MIN_TRAVEL_BLOCKS) {
                throw new AssertionError(
                        "Expected Riptide to launch the player forward in "
                                + stage
                                + ", maxZ was "
                                + maxZ);
            }
            final boolean everyHitInFull =
                    log.hits.size() == RIPTIDE_LAUNCHES
                            && log.hits.stream()
                                    .allMatch(
                                            hit ->
                                                    hit.amount > 0.0F
                                                            && Math.abs(
                                                                            hit.before
                                                                                    - hit.after
                                                                                    - hit.amount)
                                                                    <= HIT_DAMAGE_EPSILON);
            if (!everyHitInFull) {
                throw new AssertionError(
                        "Expected "
                                + RIPTIDE_LAUNCHES
                                + " Riptide hits, each landing in full, in "
                                + stage
                                + ": "
                                + log.describe());
            }
        }
        server.runOnServer(
                current -> {
                    setDamageRules(current, false, false);
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.fasterEffectTicking, false, current);
                });
        showOverview(
                context,
                "showcase.trident-riptide",
                "Trident Riptide III",
                INVINCIBILITY_AND_COOLDOWN);
        parkTargetAndWait(context, server, targetId);
        if (Math.abs(damage[1] - damage[0]) > HIT_DAMAGE_EPSILON) {
            throw new AssertionError(
                    "Expected back-to-back Riptide launches to deal the same damage with the"
                            + " rules on as off: off="
                            + damage[0]
                            + ", on="
                            + damage[1]);
        }
    }

    private static KnockCase hotbarKnock(
            final String name,
            final String subject,
            final String noun,
            final String dummy,
            final double distance,
            final IntFunction<ItemStack> weapon) {
        return new KnockCase(
                name,
                subject,
                noun,
                dummy,
                distance,
                KNOCK_SHOTS,
                false,
                player -> fillHotbar(player, weapon),
                ready -> waitForClientHotbar(ready, weapon),
                (input, _, shot) -> useHotbarSlot(input, shot - 1),
                options -> options.keyUse);
    }

    private record KnockCase(
            String name,
            String subject,
            String noun,
            String dummy,
            double distance,
            int shots,
            boolean cooldownRuleToo,
            Consumer<ServerPlayer> equip,
            Consumer<ClientGameTestContext> ready,
            IShotInput input,
            Function<Options, KeyMapping> key) {}

    @FunctionalInterface
    private interface IShotInput {
        void fire(ClientGameTestContext context, int targetId, int shot);
    }

    /// Two stages that show how far a target is pushed: the first hits or shots of the case at a
    /// free target on the banded floor of the knockback lane, with the rules off and then on.
    /// Vanilla rejects a hit inside the ten ticks after another one before it reaches the
    /// knockback, so only the first hit of the volley pushes; with {@code disable_i_frames} every
    /// hit takes the full-damage path and pushes (AcceleratedDamageKnockbackScenarios). The caption
    /// holds the target's distance from where it stood, read from the server every tick, and the
    /// stage runs on until the target has come to rest.
    private static void recordKnockback(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final KnockCase knock) {
        final Vec3 start = new Vec3(KNOCK_X, ARENA_Y, KNOCK_STAND.z + knock.distance());
        final double[] pushed = new double[2];
        for (int half = 0; half < 2; half++) {
            final boolean rulesOn = half == 1;
            final String stage = "showcase.knock-" + knock.name() + "-" + (rulesOn ? "on" : "off");
            final Caption caption =
                    halfCaption(
                            knock.subject(),
                            knock.cooldownRuleToo() ? INVINCIBILITY_AND_COOLDOWN : INVINCIBILITY,
                            rulesOn,
                            "Vanilla behaviour (only the first " + knock.noun() + " pushes back)",
                            "Every " + knock.noun() + " pushes the target back");
            if (half > 0) {
                parkTargetAndWait(context, server, DUMMIES.get(knock.dummy()));
            }
            final int targetId =
                    server.computeOnServer(
                            current -> {
                                current.overworld()
                                        .getGameRules()
                                        .set(ModGameRules.instantShoot, true, current);
                                knock.equip().accept(player(current, playerId));
                                return placeFreeTarget(current, knock.dummy(), start);
                            });
            if (half == 0) {
                final Vec3 eyes =
                        server.computeOnServer(
                                current -> entity(current, targetId).getEyePosition());
                enterScene(context, server, playerId, KNOCK_STAND, eyes);
                ClientGameTestPlayerActions.requireVanillaInteractionRanges(context);
            }
            knock.ready().accept(context);
            waitForShot(context, stage, shotTargets(server, List.of(targetId)));
            // The crosshair is picked once a frame, so it must see the target in place before an
            // attack key goes down.
            context.waitTicks(SCENE_SETTLE_TICKS);
            openStage(
                    context,
                    stage,
                    LIVE_STAGE,
                    caption.counter(pushLine(0.0)),
                    caption.words(),
                    idleMetrics(WEAPON_TARGET_HEALTH));
            ClientGameTestStages.pressCadence(context, knock.key(), SAME_KEY_GAP_TICKS);
            openHitLog(
                    server,
                    stage,
                    playerId,
                    targetId,
                    current -> {
                        setDamageRules(current, rulesOn, rulesOn && knock.cooldownRuleToo());
                        resetTarget(current, targetId, WEAPON_TARGET_HEALTH);
                    });
            for (int shot = 1; shot <= knock.shots(); shot++) {
                knock.input().fire(context, targetId, shot);
                showPush(context, server, targetId, stage, caption, start);
            }
            for (int waited = 0; ; waited++) {
                final boolean rested =
                        server.computeOnServer(
                                current -> {
                                    final HitLog log = hitLog;
                                    final LivingEntity target = living(current, targetId);
                                    return log.inputTicks.size() >= knock.shots()
                                            && log.hits.size() >= log.inputTicks.size()
                                            && target.onGround()
                                            && target.getDeltaMovement().horizontalDistanceSqr()
                                                    < KNOCK_REST_SPEED * KNOCK_REST_SPEED;
                                });
                if (rested) {
                    break;
                }
                if (waited >= KNOCK_SLIDE_TICKS) {
                    throw new AssertionError(
                            "Expected the target of "
                                    + stage
                                    + " to come to rest within "
                                    + KNOCK_SLIDE_TICKS
                                    + " ticks of the last "
                                    + knock.noun()
                                    + ": "
                                    + server.computeOnServer(current -> hitLog.describe()));
                }
                context.waitTick();
                showPush(context, server, targetId, stage, caption, start);
            }
            // The target has come to rest: the picture stands still on purpose, so it is a hold.
            final int halfIndex = half;
            ClientGameTestStages.hold(
                    () -> {
                        for (int held = 0; held < KNOCK_HOLD_TICKS; held++) {
                            context.waitTick();
                            pushed[halfIndex] =
                                    showPush(context, server, targetId, stage, caption, start);
                        }
                        context.waitTicks(
                                Math.max(0, END_TAIL_TICKS - (serverTick - lastCaptionChangeTick)));
                    });
            final HitLog log = closeHitLog(server);
            System.out.println("AD_KNOCK " + stage + " pushed=" + blocks(pushed[half]) + " blocks");
            closeStage(context, stage);
            assertCadence(log, knock.shots());
            if (rulesOn) {
                assertEveryHitLands(log);
            } else {
                assertVanillaWindows(log);
            }
        }
        if (pushed[0] <= 0.0 || pushed[1] < pushed[0] * KNOCK_MIN_GAIN) {
            throw new AssertionError(
                    "Expected the "
                            + knock.name()
                            + " target to be pushed with the rule off, and at least "
                            + KNOCK_MIN_GAIN
                            + " times as far with the rule on: "
                            + blocks(pushed[0])
                            + " blocks off, "
                            + blocks(pushed[1])
                            + " blocks on");
        }
        showOverview(
                context,
                "showcase.knock-" + knock.name(),
                knock.subject() + " knockback",
                knock.cooldownRuleToo() ? INVINCIBILITY_AND_COOLDOWN : INVINCIBILITY);
        parkTargetAndWait(context, server, DUMMIES.get(knock.dummy()));
    }

    /// The server tick of the last change of the caption's text and the text then, so a case can
    /// end {@link #END_TAIL_TICKS} after the last number on screen moved.
    private static volatile int lastCaptionChangeTick;

    private static volatile String lastCaptionText = "";

    private static void noteCaption(final String text) {
        if (!text.equals(lastCaptionText)) {
            lastCaptionText = text;
            lastCaptionChangeTick = serverTick;
        }
    }

    private static double showPush(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int targetId,
            final String stage,
            final Caption caption,
            final Vec3 start) {
        final double pushed =
                server.computeOnServer(
                        current -> {
                            final Vec3 at = entity(current, targetId).position();
                            return Math.hypot(at.x - start.x, at.z - start.z);
                        });
        final String metrics = server.computeOnServer(current -> metricsLine(weaponStats.result()));
        noteCaption(pushLine(pushed) + metrics);
        ClientGameTestRecorder.showStep(
                context, stage, caption.counter(pushLine(pushed)), caption.words(), metrics);
        requireNoEntityFillsTheFrame(stage);
        return pushed;
    }

    private static String pushLine(final double pushed) {
        return "pushed " + blocks(pushed) + " blocks";
    }

    /// Sends a dummy to the parking spot and waits until the client has dropped it. A dummy moved
    /// while the client still shows it keeps the body turn of that move
    /// (LivingEntity.java:2791-2812 in the 26.3 sources) and would stand sideways in its next
    /// scene; one the client has dropped is built again facing the way the server turns it.
    private static void parkTargetAndWait(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int targetId) {
        server.runOnServer(current -> parkTarget(current, targetId));
        context.waitFor(client -> client.level.getEntity(targetId) == null, INPUT_WAIT_TICKS);
    }

    private static String blocks(final double distance) {
        return String.format(Locale.ROOT, "%.1f", distance);
    }

    /// The vanilla client's own stab gate, which is what a spear waits on: {@code
    /// Minecraft#startAttack} refuses the swing while {@code Player#cannotAttackWithItem} says the
    /// charge is short ({@code Minecraft.java:1647} in the 26.3 sources), and a spear's {@code
    /// MINIMUM_ATTACK_CHARGE} is 1.0 ({@code Item.java:552}). The client reads the attack speed the
    /// server synced, so a few ticks after the spear arrives it must accept the stab. With the
    /// vanilla delay it would refuse for 23 ticks.
    ///
    /// <p>This is a check, not a stage: a filmed spear stage showed the spear held in the air and
    /// never the swing landing, so the gate is read here and the film does not show it. The take
    /// that filmed it threw {@code IllegalArgumentException: Can't find id for 'minecraft:spear'}
    /// while encoding {@code clientbound/minecraft:damage_event}; why the id is missing is not
    /// established.
    private static void requireSpearGate(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId) {
        final String stage = "showcase.spear";
        server.runOnServer(
                current -> {
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.fasterEffectTicking, true, current);
                    final ServerPlayer player = player(current, playerId);
                    player.getInventory().clearContent();
                    player.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SPEAR));
                    player.getInventory().setSelectedSlot(0);
                    player.connection.send(new ClientboundSetHeldSlotPacket(0));
                    player.resetAttackStrengthTicker();
                });
        // The client resets its own attack-strength ticker when the held item changes, so it needs
        // a few ticks after the spear arrives. A spear's vanilla delay is 23 ticks, far more.
        context.waitTicks(SPEAR_GATE_TICKS);
        final String violation =
                context.computeOnClient(
                        client -> {
                            if (client.player == null) {
                                return "the client player is not available";
                            }
                            final ItemStack held = client.player.getMainHandItem();
                            if (!held.is(Items.NETHERITE_SPEAR)) {
                                return "the client holds " + held + ", not the spear";
                            }
                            if (client.player.cannotAttackWithItem(held, 0)) {
                                return "the vanilla client still refuses a spear stab "
                                        + SPEAR_GATE_TICKS
                                        + " ticks after the spear arrived: attack speed "
                                        + client.player.getAttributeValue(Attributes.ATTACK_SPEED)
                                        + ", charge "
                                        + client.player.getAttackStrengthScale(0.0F)
                                        + ", delay "
                                        + client.player.getCurrentItemAttackStrengthDelay();
                            }
                            return null;
                        });
        if (violation != null) {
            throw new AssertionError(stage + ": " + violation);
        }
        System.out.println(
                "AD_SPEAR "
                        + stage
                        + " accepted after "
                        + SPEAR_GATE_TICKS
                        + " ticks, delay "
                        + context.computeOnClient(
                                client -> client.player.getCurrentItemAttackStrengthDelay()));
        server.runOnServer(
                current -> {
                    current.overworld()
                            .getGameRules()
                            .set(ModGameRules.fasterEffectTicking, false, current);
                    player(current, playerId).getInventory().clearContent();
                });
    }

    private static void fillHotbar(final ServerPlayer player, final IntFunction<ItemStack> weapon) {
        player.getInventory().clearContent();
        for (int slot = 0; slot < HOTBAR_SHOTS; slot++) {
            player.getInventory().setItem(slot, weapon.apply(slot));
        }
    }

    /// Waits until the client's own hotbar holds every weapon: the client sends no use packet for a
    /// slot it still sees empty, so a press before the inventory update arrives would be lost.
    private static void waitForClientHotbar(
            final ClientGameTestContext context, final IntFunction<ItemStack> weapon) {
        context.waitFor(
                client -> {
                    for (int slot = 0; slot < HOTBAR_SHOTS; slot++) {
                        final ItemStack held = client.player.getInventory().getItem(slot);
                        if (!sameWeapon(held, weapon.apply(slot))) {
                            return false;
                        }
                    }
                    return true;
                });
    }

    /// Whether the client's stack is the server-built weapon. {@code isSameItemSameComponents}
    /// never matches an enchanted stack across the two sides: the client's enchantments are holders
    /// from its own registry and the server's template holds the server's, and {@code
    /// Holder.Reference} keeps identity equality ({@code Holder.java:134} in the 26.3 sources). So
    /// enchantments are compared by key and level.
    private static boolean sameWeapon(final ItemStack held, final ItemStack expected) {
        return ItemStack.matchesIgnoringComponents(
                        held, expected, type -> type == DataComponents.ENCHANTMENTS)
                && enchantmentLevels(held).equals(enchantmentLevels(expected));
    }

    private static Map<ResourceKey<Enchantment>, Integer> enchantmentLevels(final ItemStack stack) {
        final Map<ResourceKey<Enchantment>, Integer> levels = new HashMap<>();
        for (var entry : stack.getEnchantments().entrySet()) {
            levels.put(entry.getKey().unwrapKey().orElseThrow(), entry.getIntValue());
        }
        return levels;
    }

    /// Starts the server's log of one half, after the server has set the half's rules and target.
    private static void openHitLog(
            final TestDedicatedServerContext server,
            final String stage,
            final int playerId,
            final int targetId,
            final Consumer<MinecraftServer> prepare) {
        openHitLog(server, stage, playerId, targetId, false, prepare);
    }

    /// {@link #openHitLog} for a half whose target wears Thorns: the log seeds the random sources
    /// Thorns rolls on before every hit (see {@link #THORNS_SEED}) and counts what Thorns did to
    /// the attacker.
    private static void openHitLog(
            final TestDedicatedServerContext server,
            final String stage,
            final int playerId,
            final int targetId,
            final boolean thorns,
            final Consumer<MinecraftServer> prepare) {
        openHitLog(server, stage, playerId, targetId, thorns, _ -> true, HITS, false, prepare);
    }

    /// {@link #openHitLog} for a half that counts only the damage {@code counts} accepts, under the
    /// word {@code noun} on screen, and with {@code oncePerSource} each causing entity (a trident,
    /// a bolt) once however many times it offers damage: a lightning bolt strikes on several ticks.
    private static void openHitLog(
            final TestDedicatedServerContext server,
            final String stage,
            final int playerId,
            final int targetId,
            final boolean thorns,
            final Predicate<DamageSource> counts,
            final String noun,
            final boolean oncePerSource,
            final Consumer<MinecraftServer> prepare) {
        // Cleared so a half that never pushes a caption cannot be checked against the last half's.
        LAST_CAPTION_HEALTH = null;
        server.runOnServer(
                current -> {
                    prepare.accept(current);
                    LIVE_STATS.clear();
                    weaponStats = startStats(current, targetId, counts, noun, oncePerSource);
                    hitLog = new HitLog(stage, playerId, targetId, serverTick, thorns);
                });
    }

    private static HitLog closeHitLog(final TestDedicatedServerContext server) {
        final HitLog log =
                server.computeOnServer(
                        current -> {
                            final HitLog closing = hitLog;
                            hitLog = null;
                            closing.close(
                                    serverTick, living(current, closing.targetId).getHealth());
                            weaponStats.frozen = true;
                            RESULTS.put(closing.stage, weaponStats.result());
                            if (closing.thorns) {
                                ATTACKER_LOWEST.put(closing.stage, closing.attackerLowest);
                            }
                            return closing;
                        });
        System.out.println(log.describe());
        return log;
    }

    /// The opponents the server counts hits on, by entity id. Server thread only.
    private static final Map<Integer, TargetStats> LIVE_STATS = new LinkedHashMap<>();

    /// The counts of the case being filmed against one opponent. Server thread only.
    private static TargetStats weaponStats;

    /// What each closed case counted, by stage id.
    private static final Map<String, Result> RESULTS = new ConcurrentHashMap<>();

    /// The lowest health the attacker reached in each closed Thorns case, by stage id: Thorns hurts
    /// the attacker, so its overview shows that figure next to the dummy's.
    private static final Map<String, Float> ATTACKER_LOWEST = new ConcurrentHashMap<>();

    /// The word the metrics line uses for what it counts when a case counts every damage event.
    private static final String HITS = "hits";

    /// What the server counted of one opponent in one filmed case: the hits offered to it ({@code
    /// ServerLivingEntityEvents.ALLOW_DAMAGE} runs for every hit, also one vanilla's damage
    /// cooldown then drops), the ticks on which an offer took health, its lowest health, and the
    /// damage and healing of the last second and the most of either in any second. {@code counts}
    /// picks the damage the offers count, and {@code noun} is the word that names it on screen:
    /// round 13 counted every damage event, so the fire and lightning ticks of a Channeling case
    /// made "4 of 73 hits" out of eight tridents and four bolts. The damage and healing figures and
    /// the lowest health still follow the opponent's health whatever hurt it.
    private static final class TargetStats {
        private final int targetId;
        private final Predicate<DamageSource> counts;
        private final String noun;
        private final boolean oncePerSource;
        private int lastBoltCounted;
        private final Set<Integer> sources = new HashSet<>();
        private final float[] damage = new float[DPS_WINDOW_TICKS];
        private final float[] healing = new float[DPS_WINDOW_TICKS];
        private int slot;
        private int attempts;
        private int through;
        private int heals;
        private float lowest;
        private float last;
        private float damageWindow;
        private float healingWindow;
        private float peakDamage;
        private float peakHealing;
        private boolean offered;
        private boolean frozen;

        private TargetStats(
                final int targetId,
                final float health,
                final Predicate<DamageSource> counts,
                final String noun,
                final boolean oncePerSource) {
            this.targetId = targetId;
            this.counts = counts;
            this.noun = noun;
            this.oncePerSource = oncePerSource;
            this.lowest = health;
            this.last = health;
        }

        private void offer(final DamageSource source, final int boltsSoFar) {
            if (this.oncePerSource) {
                final Entity direct = source.getDirectEntity();
                if (direct != null && !this.sources.add(direct.getId())) {
                    return;
                }
                // A bolt hurts everything near it on every tick of its flashes and its damage
                // source names no entity, so a bolt counts at its first damage after it appeared.
                if (direct == null && source.is(DamageTypes.LIGHTNING_BOLT)) {
                    if (boltsSoFar == this.lastBoltCounted) {
                        return;
                    }
                    this.lastBoltCounted = boltsSoFar;
                }
            }
            if (!this.frozen && this.counts.test(source)) {
                this.attempts++;
                this.offered = true;
            }
        }

        private void tick(final float health) {
            if (this.frozen) {
                return;
            }
            final float lost = Math.max(0.0F, this.last - health);
            final float gained = Math.max(0.0F, health - this.last);
            if (this.offered && lost > 0.0F) {
                this.through++;
            }
            if (gained > 0.0F) {
                this.heals++;
            }
            this.offered = false;
            this.damageWindow += lost - this.damage[this.slot];
            this.healingWindow += gained - this.healing[this.slot];
            this.damage[this.slot] = lost;
            this.healing[this.slot] = gained;
            this.slot = (this.slot + 1) % DPS_WINDOW_TICKS;
            this.peakDamage = Math.max(this.peakDamage, this.damageWindow);
            this.peakHealing = Math.max(this.peakHealing, this.healingWindow);
            this.lowest = Math.min(this.lowest, health);
            this.last = health;
        }

        private Result result() {
            return new Result(
                    this.noun,
                    this.attempts,
                    this.through,
                    this.heals,
                    this.lowest,
                    Math.max(0.0F, this.damageWindow),
                    this.peakDamage,
                    Math.max(0.0F, this.healingWindow),
                    this.peakHealing);
        }
    }

    private record Result(
            String noun,
            int attempts,
            int through,
            int heals,
            float lowest,
            float damagePerSecond,
            float peakDamagePerSecond,
            float healingPerSecond,
            float peakHealingPerSecond) {}

    private static TargetStats startStats(final MinecraftServer server, final int targetId) {
        return startStats(server, targetId, _ -> true, HITS, false);
    }

    private static TargetStats startStats(
            final MinecraftServer server,
            final int targetId,
            final Predicate<DamageSource> counts,
            final String noun,
            final boolean oncePerSource) {
        final TargetStats stats =
                new TargetStats(
                        targetId,
                        living(server, targetId).getHealth(),
                        counts,
                        noun,
                        oncePerSource);
        LIVE_STATS.put(targetId, stats);
        return stats;
    }

    /// The line of numbers under a case's caption.
    private static String metricsLine(final Result result) {
        return result.through()
                + " of "
                + result.attempts()
                + " "
                + result.noun()
                + " through, lowest "
                + health(result.lowest())
                + ", "
                + health(result.damagePerSecond())
                + " damage/s (max "
                + health(result.peakDamagePerSecond())
                + ")";
    }

    private static String idleMetrics(final float startHealth) {
        return idleMetrics(startHealth, HITS);
    }

    private static String idleMetrics(final float startHealth, final String noun) {
        return metricsLine(new Result(noun, 0, 0, 0, startHealth, 0.0F, 0.0F, 0.0F, 0.0F));
    }

    private static String throughOf(final Result result) {
        return result.through() + " / " + result.attempts();
    }

    private static String rateOf(final Result result) {
        return health(result.damagePerSecond()) + " / " + health(result.peakDamagePerSecond());
    }

    /// The overview of a pair of cases against one opponent: what each case counted, in a table at
    /// the top left over the scene the pair was filmed in. {@code prefix} names the pair's two
    /// stages ({@code prefix-off} and {@code prefix-on}).
    private static void showOverview(
            final ClientGameTestContext context,
            final String prefix,
            final String subject,
            final Rule rule) {
        showOverview(context, prefix, subject, rule, List.of());
    }

    /// {@link #showOverview(ClientGameTestContext, String, String, Rule)} with {@code extraRows}
    /// under the common three.
    private static void showOverview(
            final ClientGameTestContext context,
            final String prefix,
            final String subject,
            final Rule rule,
            final List<List<String>> extraRows) {
        final Result off = RESULTS.get(prefix + "-off");
        final Result on = RESULTS.get(prefix + "-on");
        if (off == null || on == null) {
            throw new AssertionError("Expected both cases of " + prefix + " to have counted hits");
        }
        openOverviewStage(
                context,
                prefix + "-overview",
                subject + ", both cases side by side",
                "Same inputs with " + rule.name() + " " + rule.off() + " and " + rule.on(),
                subject + ": " + rule.name(),
                HITS.equals(off.noun()) ? null : "Counts " + off.noun(),
                List.of("", rule.off(), rule.on()),
                Stream.concat(
                                Stream.of(
                                        List.of(
                                                "Hits through / attempted",
                                                throughOf(off),
                                                throughOf(on)),
                                        List.of(
                                                "Lowest health",
                                                health(off.lowest()),
                                                health(on.lowest())),
                                        List.of("Damage/s now / max", rateOf(off), rateOf(on))),
                                extraRows.stream())
                        .toList());
    }

    /// The overview stage: the table and the caption are up together from the first frame to the
    /// end marker, the reading time and then {@link #END_TAIL_TICKS} more, so the pause to the next
    /// scenario counts from the end of the reading. The table goes after the marker, once the cut's
    /// trail (0.12 s, shorter than the tick `closeStage` waits) is over, so the film never shows
    /// the caption alone.
    private static void openOverviewStage(
            final ClientGameTestContext context,
            final String stage,
            final String title,
            final String subtitle,
            final String header,
            final String status,
            final List<String> columns,
            final List<List<String>> rows) {
        ClientGameTestRecorder.showTable(header, columns, rows, status, true);
        openStage(context, stage, StageOptions.DEFAULT, title, subtitle);
        ClientGameTestStages.hold(context, OVERVIEW_TICKS + END_TAIL_TICKS);
        closeStage(context, stage);
        context.waitTick();
        ClientGameTestRecorder.clearTable();
    }

    /// The overview of a scene with several opponents: a row for each opponent in each case, so the
    /// five columns fit left of the caption (the recorder's R7 fails a table that does not).
    private static void showEffectsOverview(
            final ClientGameTestContext context,
            final EffectScene scene,
            final List<List<Result>> results,
            final Rule rule) {
        final List<List<String>> rows = new ArrayList<>();
        for (int index = 0; index < scene.names().size(); index++) {
            final String name = scene.names().get(index);
            final boolean heals = scene.healers().containsKey(name);
            rows.add(effectsRow(name, rule.off(), heals, results.get(0).get(index)));
            rows.add(effectsRow(name, rule.on(), heals, results.get(1).get(index)));
        }
        openOverviewStage(
                context,
                "showcase." + scene.id() + "-overview",
                "Effects, both cases side by side",
                "Same targets with effect speed vanilla and faster",
                EFFECTS_TITLE,
                null,
                List.of("", "Hits through", "Lowest", "Now/s", "Max/s"),
                rows);
    }

    private static List<String> effectsRow(
            final String name, final String rule, final boolean heals, final Result result) {
        final String label = name + " " + rule;
        if (heals) {
            return List.of(
                    label,
                    result.heals() + " heals",
                    "-",
                    "+" + health(result.healingPerSecond()),
                    "+" + health(result.peakHealingPerSecond()));
        }
        return List.of(
                label,
                String.valueOf(result.through()),
                health(result.lowest()),
                health(result.damagePerSecond()),
                health(result.peakDamagePerSecond()));
    }

    private record Caption(String scene, String words, String healthWord) {
        Caption(final String scene, final String words) {
            this(scene, words, "health");
        }

        Caption withHealthWord(final String word) {
            return new Caption(this.scene, this.words, word);
        }

        String counter(final String counter) {
            return this.scene + ": " + counter;
        }
    }

    private record Rule(String name, String off, String on) {}

    private static final Rule INVINCIBILITY = new Rule("invincibility", "kept", "removed");
    private static final Rule INVINCIBILITY_AND_COOLDOWN =
            new Rule("invincibility and attack cooldown", "kept", "removed");
    private static final Rule EFFECT_SPEED = new Rule("effect speed", "vanilla", "faster");

    private static Caption halfCaption(
            final String subject,
            final Rule rule,
            final boolean rulesOn,
            final String offWords,
            final String onWords) {
        return new Caption(
                subject + ", " + rule.name() + " " + (rulesOn ? rule.on() : rule.off()),
                rulesOn ? onWords : offWords);
    }

    private record HealthReading(float health, String metrics) {}

    private static void showHealth(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int targetId,
            final String stage,
            final Caption caption,
            final String label) {
        final HealthReading reading =
                server.computeOnServer(
                        current ->
                                new HealthReading(
                                        living(current, targetId).getHealth(),
                                        metricsLine(weaponStats.result())));
        ClientGameTestRecorder.showStep(
                context,
                stage,
                caption.counter(
                        label + ", " + caption.healthWord() + " " + health(reading.health())),
                caption.words(),
                reading.metrics());
        LAST_CAPTION_HEALTH = reading.health();
        requireNoEntityFillsTheFrame(stage);
    }

    private static float healthOf(final TestDedicatedServerContext server, final int entityId) {
        return server.computeOnServer(current -> living(current, entityId).getHealth());
    }

    /// Fails unless the half's last caption shows the last hit's health. The cut keeps a stage up
    /// to its end marker, so a caption pushed on the marker's own tick never reaches the film: the
    /// bow half's 8 shots at 5 ticks run up to {@link #HALF_TICKS}, and its last caption was cut
    /// from the take.
    private static void requireLastCaptionShown(final String stage, final HitLog log) {
        final Float caption = LAST_CAPTION_HEALTH;
        if (caption == null) {
            throw new AssertionError("Expected " + stage + " to push a caption");
        }
        if (Math.abs(caption - log.finalHealth()) > 0.05F) {
            throw new AssertionError(
                    "Expected the last caption of "
                            + stage
                            + " to show the last hit's health "
                            + log.finalHealth()
                            + ", it showed "
                            + caption);
        }
    }

    /// Waits until every projectile of the half has reached the target, pushing the caption on
    /// every tick of the wait so the last hits' numbers reach the screen, closes the server's log,
    /// holds the picture until the half has run about two seconds, and checks the log.
    private static HitLog finishHalf(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String stage,
            final Caption caption,
            final String lastLabel,
            final int expectedInputs,
            final boolean rulesOn) {
        final int targetId = server.computeOnServer(current -> hitLog.targetId);
        for (int waited = 0; ; waited++) {
            final boolean landed =
                    server.computeOnServer(
                            current -> {
                                final HitLog log = hitLog;
                                return log.inputTicks.size() >= expectedInputs
                                        && log.hits.size() >= log.inputTicks.size();
                            });
            if (landed) {
                break;
            }
            if (waited >= INPUT_WAIT_TICKS) {
                throw new AssertionError(
                        "Expected every attack or shot of "
                                + stage
                                + " to reach the target: "
                                + server.computeOnServer(current -> hitLog.describe()));
            }
            context.waitTick();
            // The last projectiles land after the last input, so the caption is pushed again on
            // every tick of the wait: a number that changes on a tick is on screen on the next
            // frame, and the hold that follows shows the target's final health.
            showHealth(context, server, targetId, stage, caption, lastLabel);
        }
        // The loop breaks on the tick the last hit landed, before pushing that tick's caption, so
        // the health the last hit left is pushed here.
        showHealth(context, server, targetId, stage, caption, lastLabel);
        final HitLog log = closeHitLog(server);
        // The cut keeps a stage up to its end marker, so the half holds its last picture before
        // the marker until it has run about two seconds, and never less than the last caption
        // needs to be drawn.
        context.waitTicks(END_TAIL_TICKS);
        requireLastCaptionShown(stage, log);
        closeStage(context, stage);
        assertCadence(log, expectedInputs);
        if (rulesOn) {
            assertEveryHitLands(log);
        } else {
            assertVanillaWindows(log);
        }
        return log;
    }

    /// Every attack or shot reached the server, exactly {@link #SAME_KEY_GAP_TICKS} ticks after the
    /// one before. R1 checks the press that began each one ({@link
    /// ClientGameTestStages#pressCadence}), and this checks the arrows and hits themselves: a bow
    /// or trident arrow loads at the release, so its arrival is not the press's, and only the gaps
    /// between arrivals are checked.
    private static void assertCadence(final HitLog log, final int expectedInputs) {
        if (log.inputTicks.size() != expectedInputs) {
            throw new AssertionError(
                    "Expected "
                            + expectedInputs
                            + " attacks or shots in "
                            + log.stage
                            + ", the server saw "
                            + log.inputTicks.size()
                            + ": "
                            + log.describe());
        }
        if (log.minGap() != SAME_KEY_GAP_TICKS || log.maxGap() != SAME_KEY_GAP_TICKS) {
            throw new AssertionError(
                    "Expected presses of one key to reach the server exactly "
                            + SAME_KEY_GAP_TICKS
                            + " ticks apart in "
                            + log.stage
                            + ", the gaps ran from "
                            + log.minGap()
                            + " to "
                            + log.maxGap()
                            + ": "
                            + log.describe());
        }
    }

    /// With the rules on, every hit that reaches the target takes health off it.
    private static void assertEveryHitLands(final HitLog log) {
        for (Hit hit : log.hits) {
            if (hit.damage() <= 0.0F) {
                throw new AssertionError(
                        "Expected every hit in "
                                + log.stage
                                + " to damage the target, the hit at tick "
                                + hit.tick
                                + " left it at "
                                + hit.after
                                + ": "
                                + log.describe());
            }
        }
    }

    /// With the rules off, only a hit outside vanilla's damage cooldown lands in full. A hit inside
    /// it deals at most what its amount exceeds the window's largest amount so far by
    /// (LivingEntity.java:1219-1226 in the 26.3 sources), so it never lands in full, and a stronger
    /// later hit, such as a full-power arrow after a weak one, still deals the difference. Whether
    /// a hit is inside comes from the target's own cooldown when it arrives: a window opened before
    /// the log (rehearsal r17's first bow-off arrow) has no logged opener, so only the strict bound
    /// applies until the next window opens.
    private static void assertVanillaWindows(final HitLog log) {
        float windowTop = Float.NaN;
        int covered = 0;
        for (Hit hit : log.hits) {
            if (!hit.inCooldown) {
                if (hit.damage() <= 0.0F) {
                    throw new AssertionError(
                            "Expected the hit at tick "
                                    + hit.tick
                                    + " in "
                                    + log.stage
                                    + ", outside the damage cooldown, to damage the target: "
                                    + log.describe());
                }
                windowTop = hit.amount;
                continue;
            }
            covered++;
            final float allowed =
                    Float.isNaN(windowTop)
                            ? hit.amount - HIT_DAMAGE_EPSILON
                            : Math.max(0.0F, hit.amount - windowTop) + HIT_DAMAGE_EPSILON;
            if (hit.damage() > allowed) {
                throw new AssertionError(
                        "Expected vanilla's damage cooldown to keep the hit at tick "
                                + hit.tick
                                + " in "
                                + log.stage
                                + " to at most "
                                + health(allowed)
                                + ": "
                                + log.describe());
            }
            if (!Float.isNaN(windowTop)) {
                windowTop = Math.max(windowTop, hit.amount);
            }
        }
        if (covered == 0) {
            throw new AssertionError(
                    "Expected vanilla's damage cooldown to cover some hits in "
                            + log.stage
                            + ": "
                            + log.describe());
        }
    }

    private static void setEffectRules(final MinecraftServer server, final boolean on) {
        final GameRules rules = server.overworld().getGameRules();
        rules.set(ModGameRules.fasterEffectTicking, on, server);
        rules.set(ModGameRules.disableIframes, on, server);
        rules.set(ModGameRules.instantShoot, false, server);
        rules.set(ModGameRules.disableAttackCooldown, false, server);
    }

    private static int effectGridBlockX(final int col) {
        return EFFECT_GRID_FIRST_COL_X + col * EFFECT_GRID_COL_STEP;
    }

    private static int effectGridBlockZ(final int row) {
        return EFFECT_GRID_FRONT_ROW_Z - row * EFFECT_GRID_ROW_STEP;
    }

    private static Vec3 effectGridCenter(final int row, final int col) {
        return new Vec3(effectGridBlockX(col) + 0.5, ARENA_Y, effectGridBlockZ(row) + 0.5);
    }

    private static List<Vec3> effectGridCenters() {
        final List<Vec3> centers = new ArrayList<>(EFFECT_GRID_ROWS * EFFECT_GRID_COLUMNS);
        for (int row = 0; row < EFFECT_GRID_ROWS; row++) {
            for (int col = 0; col < EFFECT_GRID_COLUMNS; col++) {
                centers.add(effectGridCenter(row, col));
            }
        }
        return centers;
    }

    /// Twelve effect targets on a regular 3x4 grid (4.0-block column spacing, 4.0-block row
    /// spacing, uniform 3x3 cell footprints): Fire, Lava, Poison and Wither in the front row,
    /// Freezing, Cactus, Drying and Drowning in the middle row, and Starving, Regeneration,
    /// Saturated and PoisonCloud in the back row, filmed from an elevated stand so every target and
    /// name tag clears the row in front. One healer has Regeneration II and the other keeps a full
    /// food bar and full saturation for the whole half, so it heals from saturation without running
    /// dry. The caption is the same on every tick, and the text display over each target carries
    /// its counts.
    private static EffectScene effectsScene() {
        return new EffectScene(
                "effects",
                EFFECTS_STAND,
                EFFECTS_VIEW,
                EFFECT_GRID_ROWS,
                EFFECT_GRID_COLUMNS,
                List.of(
                        "Fire",
                        "Lava",
                        "Poison",
                        "Wither",
                        "Freezing",
                        "Cactus",
                        "Drying",
                        "Drowning",
                        "Starving",
                        "Regeneration",
                        "Saturated",
                        "PoisonCloud"),
                Map.of(
                        "Regeneration",
                        Optional.of(MobEffects.REGENERATION),
                        "Saturated",
                        Optional.empty()),
                Set.of("Fire", "Poison", "Wither"),
                Set.of("Drowning"),
                (current, previous) -> {
                    final ServerLevel level = current.overworld();
                    final int fire = placeTarget(current, "Fire", effectGridCenter(0, 0));
                    final int lava = placeTarget(current, "Lava", effectGridCenter(0, 1));
                    final int poison = placeTarget(current, "Poison", effectGridCenter(0, 2));
                    final int wither = placeTarget(current, "Wither", effectGridCenter(0, 3));
                    final int freezing = placeTarget(current, "Freezing", effectGridCenter(1, 0));
                    final int cactus =
                            placeTarget(
                                    current,
                                    "Cactus",
                                    effectGridCenter(1, 1).add(0.0, CACTUS_COLLISION_HEIGHT, 0.0));
                    final int drying =
                            previous.isEmpty()
                                    ? spawnMob(
                                            current,
                                            EntityTypes.COD,
                                            "Drying",
                                            effectGridCenter(1, 2))
                                    : previous.get(DRYING_INDEX);
                    final int drowning = placeTarget(current, "Drowning", effectGridCenter(1, 3));
                    final int starving = placeTarget(current, "Starving", effectGridCenter(2, 0));
                    final int regeneration =
                            placeTarget(current, "Regeneration", effectGridCenter(2, 1));
                    final int saturated = placeTarget(current, "Saturated", effectGridCenter(2, 2));
                    final int clouded = placeTarget(current, "PoisonCloud", effectGridCenter(2, 3));
                    // The camera stands about 14 blocks from the tank, past the default 10 within
                    // which the client draws the below-name line (Attributes.java:22-24).
                    living(current, drowning)
                            .getAttribute(Attributes.BELOW_NAME_DISTANCE)
                            .setBaseValue(32.0);
                    final LivingEntity fish = living(current, drying);
                    fish.getAttribute(Attributes.MAX_HEALTH).setBaseValue(EFFECT_TARGET_HEALTH);
                    fish.setHealth(EFFECT_TARGET_HEALTH);
                    fish.setAirSupply(0);
                    fish.setPos(
                            effectGridCenter(1, 2).x,
                            effectGridCenter(1, 2).y,
                            effectGridCenter(1, 2).z);
                    // Saturation, hunger and regeneration start at the marker; until then the
                    // targets keep the dummies' 17 food, at which neither healing nor starving runs
                    // (FoodData.java:45-60 in the 26.3 sources).
                    living(current, regeneration).setHealth(EFFECT_TARGET_HEALTH / 2.0F);
                    living(current, saturated).setHealth(EFFECT_TARGET_HEALTH / 2.0F);
                    if (previous.size() > CLOUD_INDEX) {
                        final Entity oldCloud = level.getEntity(previous.get(CLOUD_INDEX));
                        if (oldCloud != null) {
                            oldCloud.discard();
                        }
                    }
                    final Vec3 cloudCenter = effectGridCenter(2, 3);
                    final AreaEffectCloud cloud =
                            new AreaEffectCloud(level, cloudCenter.x, ARENA_Y, cloudCenter.z);
                    cloud.setPotionContents(
                            new PotionContents(
                                    Optional.of(Potions.POISON),
                                    Optional.empty(),
                                    List.of(),
                                    Optional.empty()));
                    cloud.setRadius(2.5F);
                    // Accelerated ageing must not expire the cloud before its half ends
                    // (AreaEffectCloud.java:191). Scene cleanup discards it.
                    cloud.setDuration(AreaEffectCloud.INFINITE_DURATION);
                    cloud.setWaitTime(0);
                    level.addFreshEntity(cloud);
                    final List<Integer> targets =
                            List.of(
                                    fire,
                                    lava,
                                    poison,
                                    wither,
                                    freezing,
                                    cactus,
                                    drying,
                                    drowning,
                                    starving,
                                    regeneration,
                                    saturated,
                                    clouded,
                                    cloud.getId());
                    setDamageEffects(current, targets);
                    return targets;
                },
                (current, targets) -> {
                    setDamageEffects(current, targets);
                    living(current, targets.get(FREEZING_INDEX)).setTicksFrozen(0);
                    living(current, targets.get(DRYING_INDEX)).setAirSupply(0);
                    final ServerPlayer starving = player(current, targets.get(STARVING_INDEX));
                    starving.getFoodData().setFoodLevel(0);
                    starving.getFoodData().setSaturation(0.0F);
                    player(current, targets.get(REGENERATION_INDEX))
                            .addEffect(
                                    new MobEffectInstance(
                                            MobEffects.REGENERATION,
                                            REGENERATION_TICKS,
                                            REGENERATION_AMPLIFIER));
                    FED.add(targets.get(SATURATED_INDEX));
                });
    }

    /// Sets fire, poison and wither on the fire, poison and wither targets with full durations.
    private static void setDamageEffects(
            final MinecraftServer server, final List<Integer> targets) {
        final LivingEntity fire = living(server, targets.get(0));
        final LivingEntity poison = living(server, targets.get(2));
        final LivingEntity wither = living(server, targets.get(3));
        fire.setRemainingFireTicks(400);
        poison.addEffect(new MobEffectInstance(MobEffects.POISON, 320, 0));
        wither.addEffect(new MobEffectInstance(MobEffects.WITHER, 400, 0));
        if (fire.getRemainingFireTicks() <= 0
                || !poison.hasEffect(MobEffects.POISON)
                || !wither.hasEffect(MobEffects.WITHER)) {
            throw new AssertionError(
                    "Expected to set fire, poison and wither on the effect targets");
        }
    }

    /// One effect scenario: about two seconds with faster_effect_ticking and disable_i_frames off,
    /// then the same targets with fresh health and the same effects with both rules on. Every
    /// target loses more health (a healer gains more) with the rules on than with them off, a
    /// healer heals ten times as fast with them on, and a target under water keeps its air and
    /// health with them off and runs out of air and drowns with them on.
    ///
    /// Each half's targets, effects and cloud are in place, shown by the client and facing the
    /// camera before the half's marker. Until the marker the targets are invulnerable, so every
    /// curve still starts from full health at the marker.
    private static void recordEffectScene(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final EffectScene scene) {
        enterScene(context, server, playerId, scene.stand(), scene.view());
        server.runOnServer(current -> player(current, playerId).getInventory().clearContent());
        final int count = scene.names().size();
        final float[][] change = new float[2][count];
        final int[][] air = new int[2][count];
        final List<Map<String, HealLog>> heals = new ArrayList<>();
        final List<List<Result>> results = new ArrayList<>();
        List<Integer> targets = List.of();
        for (int half = 0; half < 2; half++) {
            final boolean rulesOn = half == 1;
            final String stage = "showcase." + scene.id() + "-" + (rulesOn ? "on" : "off");
            final List<Integer> previous = targets;
            targets =
                    server.computeOnServer(
                            current -> {
                                setEffectRules(current, rulesOn);
                                final List<Integer> ids = scene.setup().place(current, previous);
                                ids.forEach(
                                        id -> entity(current, id).setPermanentlyInvulnerable(true));
                                return ids;
                            });
            final List<Integer> placed = targets;
            final List<Integer> shown = targets.subList(0, count);
            final List<Integer> labelIds =
                    server.computeOnServer(current -> spawnLabels(current, shown));
            final List<Vec3> placedPositions =
                    server.computeOnServer(
                            current ->
                                    shown.stream()
                                            .map(id -> entity(current, id).position())
                                            .toList());
            final SceneGridCheck.GridMetrics gridMetrics =
                    SceneGridCheck.requireRegularGrid(
                            stage,
                            placedPositions,
                            scene.gridRows(),
                            scene.gridColumns(),
                            EFFECT_GRID_TOLERANCE);
            System.out.println(
                    "AD_GRID "
                            + stage
                            + " rows="
                            + gridMetrics.rows()
                            + " cols="
                            + gridMetrics.columns()
                            + " colSpacing="
                            + blocks(gridMetrics.columnSpacing())
                            + " rowSpacing="
                            + blocks(gridMetrics.rowSpacing()));
            final List<ShotTarget> shot = shotTargets(server, placed);
            waitForShot(context, stage, shot);
            context.waitTicks(SCENE_SETTLE_TICKS);
            requireShot(context, stage, "at its marker", shot);
            final String[] starting = caption(rulesOn);
            openStage(context, stage, LIVE_STAGE, starting[0], starting[1]);
            final float[] start =
                    server.computeOnServer(
                            current -> {
                                placed.forEach(
                                        id ->
                                                entity(current, id)
                                                        .setPermanentlyInvulnerable(false));
                                scene.start().begin(current, placed);
                                LIVE_STATS.clear();
                                shown.forEach(id -> startStats(current, id));
                                if (rulesOn) {
                                    // The recording player's own effect is what the client can be
                                    // compared against: EffectSyncTicker resends an effect to its
                                    // holder's connection, and the only connection a real client
                                    // holds is its own player's. Water breathing carries no
                                    // attribute modifier (MobEffects.java:57), so it leaves the
                                    // field of view alone, and the icon is off so the HUD is
                                    // unchanged.
                                    player(current, playerId)
                                            .addEffect(
                                                    new MobEffectInstance(
                                                            MobEffects.WATER_BREATHING,
                                                            REGENERATION_TICKS,
                                                            0,
                                                            false,
                                                            false,
                                                            false));
                                }
                                for (Map.Entry<String, Optional<Holder<MobEffect>>> healer :
                                        scene.healers().entrySet()) {
                                    final LivingEntity target =
                                            healerOf(current, shown, scene, healer.getKey());
                                    final HealLog log = new HealLog(serverTick);
                                    final MobEffectInstance instance =
                                            healer.getValue().map(target::getEffect).orElse(null);
                                    if (instance != null) {
                                        log.durationOpen = instance.getDuration();
                                        log.amplifier = instance.getAmplifier();
                                    }
                                    HEAL_LOGS.put(target.getId(), log);
                                }
                                return healthsOf(current, shown);
                            });
            final String startingAir =
                    server.computeOnServer(current -> airLine(current, shown, scene));
            System.out.println(
                    "AD_CURVE "
                            + stage
                            + " 0 ticks: "
                            + String.join(" | ", starting)
                            + startingAir);
            int pushedTick = serverTick;
            for (int tick = 1; tick <= 3 * READING_TICKS; tick++) {
                context.waitTick();
                final String[] label =
                        server.computeOnServer(
                                current -> {
                                    updateLabels(current, shown, scene, labelIds);
                                    return caption(rulesOn);
                                });
                final int now = serverTick;
                requireCaptionIsFresh(stage, now, pushedTick);
                // Pushed on every tick, as before the caption became fixed, so the cut and the
                // freshness check treat this scene like every other live one.
                context.runOnClient(
                        _ -> ClientGameTestRecordingHud.showStep(stage, label[0], label[1]));
                pushedTick = now;
                if (tick % READING_TICKS == 0) {
                    final String airLabel =
                            server.computeOnServer(current -> airLine(current, shown, scene));
                    final float[] healths =
                            server.computeOnServer(current -> healthsOf(current, shown));
                    System.out.println(
                            "AD_CURVE "
                                    + stage
                                    + " "
                                    + tick
                                    + " ticks: "
                                    + java.util.Arrays.toString(healths)
                                    + airLabel);
                    requireShot(context, stage, "after " + tick + " ticks", shot);
                    if (rulesOn && tick == READING_TICKS) {
                        requireClientEffectDurationSynchronized(context, server, playerId, stage);
                        // The check waits for a resend tick, so the caption it left on screen is
                        // older than the freshness bound allows; push it again from here.
                        final String[] refreshed = caption(rulesOn);
                        context.runOnClient(
                                _ ->
                                        ClientGameTestRecordingHud.showStep(
                                                stage, refreshed[0], refreshed[1]));
                        pushedTick = serverTick;
                    }
                }
            }
            final Map<String, HealLog> halfHeals = new LinkedHashMap<>();
            final int[] halfAir = air[half];
            final List<Result> halfResults = new ArrayList<>();
            final float[] end =
                    server.computeOnServer(
                            current -> {
                                updateLabels(current, shown, scene, labelIds);
                                for (int id : shown) {
                                    final TargetStats stats = LIVE_STATS.get(id);
                                    stats.frozen = true;
                                    halfResults.add(stats.result());
                                }
                                for (Map.Entry<String, Optional<Holder<MobEffect>>> healer :
                                        scene.healers().entrySet()) {
                                    final LivingEntity target =
                                            healerOf(current, shown, scene, healer.getKey());
                                    final HealLog log = HEAL_LOGS.remove(target.getId());
                                    log.closeTick = serverTick;
                                    if (healer.getValue().isPresent()) {
                                        final MobEffectInstance instance =
                                                target.getEffect(healer.getValue().get());
                                        log.durationClose =
                                                instance == null ? 0 : instance.getDuration();
                                    }
                                    halfHeals.put(healer.getKey(), log);
                                }
                                for (int index = 0; index < count; index++) {
                                    halfAir[index] =
                                            living(current, shown.get(index)).getAirSupply();
                                }
                                return healthsOf(current, shown);
                            });
            heals.add(halfHeals);
            results.add(halfResults);
            for (int index = 0; index < count; index++) {
                change[half][index] = end[index] - start[index];
            }
            // The caption carries numbers that change every tick, so the last one stays on screen
            // for the tail before the end marker.
            context.waitTicks(END_TAIL_TICKS);
            closeStage(context, stage);
            server.runOnServer(
                    current -> {
                        labelIds.forEach(id -> entity(current, id).discard());
                        LIVE_STATS.clear();
                    });
        }
        // The targets stop taking damage before the overview, or a death message from the last
        // second lands in the chat under the table.
        final List<Integer> shownTargets = targets;
        server.runOnServer(
                current -> {
                    setEffectRules(current, false);
                    shownTargets.forEach(
                            id -> entity(current, id).setPermanentlyInvulnerable(true));
                });
        ClientGameTestCommands.clearChat(context);
        showEffectsOverview(context, scene, results, EFFECT_SPEED);
        final List<Integer> finished = targets;
        server.runOnServer(
                current -> {
                    setEffectRules(current, false);
                    finished.forEach(target -> parkTarget(current, target));
                });
        assertHealingAccelerated(scene, heals);
        assertDrowning(scene, change, air);
        assertEffectsAccelerated(scene, change);
    }

    /// Ticks the metrics over an opponent keep their text still.
    private static final Map<Integer, String> LABEL_TEXT = new HashMap<>();

    /// Blocks above an opponent's feet where its metrics hang: over the name tag.
    private static final double LABEL_HEIGHT = 3.0;

    private static final int LABEL_LINE_WIDTH = 120;

    /// One text display above each of a scene's opponents, for the numbers the caption has no room
    /// for when a scene has several opponents. Returns their entity ids in target order. An effect
    /// target's count is the hits that got through with no "of N": no invulnerability frame blocks
    /// an effect's damage, so every attempt is a hit.
    private static List<Integer> spawnLabels(
            final MinecraftServer server, final List<Integer> shown) {
        final List<Integer> ids = new ArrayList<>();
        final ServerLevel level = server.overworld();
        for (int target : shown) {
            final Display.TextDisplay display =
                    EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.COMMAND);
            if (display == null) {
                throw new AssertionError("Expected to create a text display");
            }
            setLabel(server, display, labelPosition(server, target), "no hits yet");
            level.addFreshEntity(display);
            ids.add(display.getId());
        }
        return ids;
    }

    private static Vec3 labelPosition(final MinecraftServer server, final int target) {
        return entity(server, target).position().add(0.0, LABEL_HEIGHT, 0.0);
    }

    /// Writes the text display's text and position the way the data command does: the entity loads
    /// a tag, and a text display has no public setter for its text ({@code Display.java:719}).
    private static void setLabel(
            final MinecraftServer server, final Entity display, final Vec3 at, final String text) {
        if (text.equals(LABEL_TEXT.get(display.getId()))) {
            return;
        }
        final CompoundTag tag = new CompoundTag();
        final ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(at.x));
        pos.add(DoubleTag.valueOf(at.y));
        pos.add(DoubleTag.valueOf(at.z));
        tag.put("Pos", pos);
        tag.putString("billboard", "center");
        tag.putInt("line_width", LABEL_LINE_WIDTH);
        tag.putString("text", text);
        display.load(
                TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag));
        LABEL_TEXT.put(display.getId(), text);
    }

    private static void updateLabels(
            final MinecraftServer server,
            final List<Integer> shown,
            final EffectScene scene,
            final List<Integer> labels) {
        for (int index = 0; index < shown.size(); index++) {
            final TargetStats stats = LIVE_STATS.get(shown.get(index));
            if (stats == null) {
                continue;
            }
            final Result result = stats.result();
            final String text;
            if (scene.healers().containsKey(scene.names().get(index))) {
                text =
                        "heals "
                                + result.heals()
                                + "\n+"
                                + health(result.healingPerSecond())
                                + "/s (max +"
                                + health(result.peakHealingPerSecond())
                                + ")";
            } else {
                text =
                        result.through()
                                + " hits through\nlowest "
                                + health(result.lowest())
                                + "\n"
                                + health(result.damagePerSecond())
                                + "/s (max "
                                + health(result.peakDamagePerSecond())
                                + ")";
            }
            setLabel(
                    server,
                    entity(server, labels.get(index)),
                    labelPosition(server, shown.get(index)),
                    text);
        }
    }

    /// Fails unless a resend from {@code EffectSyncTicker} reaches the vanilla client. The server
    /// burns ten durations a tick with the rule on ({@code MobEffectInstanceMixin}), and the ticker
    /// resends every effect to its own holder's connection every ten ticks.
    ///
    /// <p>The check first gives the client a duration the server does not hold, then requires the
    /// next resend to put it back. Comparing the two durations without that step proves nothing:
    /// the client runs the same {@code MobEffectInstanceMixin}, and {@code VirtualTime.isEnabled()}
    /// reads the server's game rule through {@code ServerContext}, which a client GameTest shares
    /// with its dedicated server, so the client burns ten durations a tick too and tracks the
    /// server with no resend at all.
    ///
    /// <p>The subject is the recording player, not an effect target. A target is a {@link
    /// ServerPlayer} whose connection is a fake {@code EmbeddedChannel}, so the ticker sends its
    /// effects there and the recording client never receives them: a target's effect is absent on
    /// the client, not merely stale.
    private static void requireClientEffectDurationSynchronized(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int playerId,
            final String stage) {
        while (server.computeOnServer(_ -> serverTick) % 10 != 1) {
            context.waitTick();
        }
        final int serverDuration =
                server.computeOnServer(
                        current -> {
                            final MobEffectInstance effect =
                                    player(current, playerId).getEffect(MobEffects.WATER_BREATHING);
                            if (effect == null) {
                                throw new AssertionError(
                                        "Expected the recording player to hold the water breathing effect in "
                                                + stage);
                            }
                            return effect.getDuration();
                        });
        final int given = serverDuration + EFFECT_SYNC_TOLERANCE_TICKS * 10;
        context.runOnClient(
                client -> {
                    client.player.removeEffect(MobEffects.WATER_BREATHING);
                    client.player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.WATER_BREATHING, given, 0, false, false, false));
                });
        // The read is already on a resend tick, so the next one is ten ticks out: wait for the
        // tick count to pass a whole resend period before reading again.
        final int perturbed = server.computeOnServer(_ -> serverTick);
        while (server.computeOnServer(_ -> serverTick) - perturbed < 10
                || server.computeOnServer(_ -> serverTick) % 10 != 1) {
            context.waitTick();
        }
        final int[] read = new int[2];
        read[0] =
                server.computeOnServer(
                        current -> {
                            final MobEffectInstance effect =
                                    player(current, playerId).getEffect(MobEffects.WATER_BREATHING);
                            if (effect == null) {
                                throw new AssertionError(
                                        "Expected the recording player to hold the water breathing effect in "
                                                + stage);
                            }
                            return effect.getDuration();
                        });
        read[1] =
                context.computeOnClient(
                        client -> {
                            final MobEffectInstance effect =
                                    client.player.getEffect(MobEffects.WATER_BREATHING);
                            if (effect == null) {
                                throw new AssertionError(
                                        "Expected the vanilla client to receive the water breathing effect in "
                                                + stage);
                            }
                            return effect.getDuration();
                        });
        if (Math.abs(read[0] - read[1]) > EFFECT_SYNC_TOLERANCE_TICKS) {
            throw new AssertionError(
                    "Expected the accelerated effect duration to reach the vanilla client in "
                            + stage
                            + ": the client was given "
                            + given
                            + ", the server holds "
                            + read[0]
                            + " and the client "
                            + read[1]);
        }
        System.out.println(
                "AD_EFFECT_SYNC "
                        + stage
                        + " given="
                        + given
                        + " server="
                        + read[0]
                        + " client="
                        + read[1]);
    }

    private static LivingEntity healerOf(
            final MinecraftServer server,
            final List<Integer> shown,
            final EffectScene scene,
            final String healer) {
        return living(server, shown.get(scene.names().indexOf(healer)));
    }

    /// The air of every target under water, for the take's log; the below-name line shows it on
    /// screen.
    private static String airLine(
            final MinecraftServer server, final List<Integer> shown, final EffectScene scene) {
        final StringBuilder line = new StringBuilder();
        for (String name : scene.underWater()) {
            line.append(" | ")
                    .append(name)
                    .append(" air ")
                    .append(living(server, shown.get(scene.names().indexOf(name))).getAirSupply());
        }
        return line.toString();
    }

    /// The checks of the drowning stage this scene took over: with the rules off a target under
    /// water keeps at least 200 of its air and all of its health, and with them on its air runs out
    /// and drowning damage starts.
    private static void assertDrowning(
            final EffectScene scene, final float[][] change, final int[][] air) {
        for (String name : scene.underWater()) {
            final int index = scene.names().indexOf(name);
            if (air[0][index] < 200 || change[0][index] != 0.0F) {
                throw new AssertionError(
                        "Expected vanilla air to last for "
                                + name
                                + ", air was "
                                + air[0][index]
                                + " and health changed by "
                                + change[0][index]);
            }
            if (air[1][index] > 0 || change[1][index] >= 0.0F) {
                throw new AssertionError(
                        "Expected "
                                + name
                                + "'s air to run out and drowning damage to start, air was "
                                + air[1][index]
                                + " and health changed by "
                                + change[1][index]);
            }
        }
    }

    /// The tick log of every healer and the checks that it heals ten times as fast with the rules
    /// on. A healer that heals from an effect is checked exactly against the effect itself: each
    /// half heals once for every remaining duration the half covered at which the effect applies
    /// ({@code shouldApplyEffectTickThisTick}), and the half covers one duration a tick with the
    /// rules off and ten with them on. Regeneration II applies at most once in 25 durations
    /// (RegenerationMobEffect.java:21-24 in the 26.3 sources), so one heal tick is one application.
    /// A healer that heals from saturation has no vanilla API for its cadence (the 10-tick timer is
    /// FoodData.java:47), so its vanilla rate is measured from the gaps between its heals with the
    /// rules off (so its rules-off check only catches an uneven cadence), and each half must heal
    /// within one heal of that rate, times ten with the rules on.
    private static void assertHealingAccelerated(
            final EffectScene scene, final List<Map<String, HealLog>> heals) {
        final List<String> failures = new ArrayList<>();
        for (Map.Entry<String, Optional<Holder<MobEffect>>> healer : scene.healers().entrySet()) {
            final String name = healer.getKey();
            final HealLog off = heals.get(0).get(name);
            final HealLog on = heals.get(1).get(name);
            if (off.healTicks.size() < 2 || on.healTicks.isEmpty()) {
                failures.add(
                        String.format(
                                Locale.ROOT,
                                "Expected %s in showcase.%s to heal at least twice with the rules"
                                        + " off and at least once with them on: off[%s] on[%s]",
                                name,
                                scene.id(),
                                off,
                                on));
                continue;
            }
            final double offPerTick = off.healed / (double) off.ticks();
            final double onPerTick = on.healed / (double) on.ticks();
            final String line =
                    String.format(
                            Locale.ROOT,
                            "AD_TICKLOG showcase.%s heal %s off[%s] on[%s] offPerTick=%.4f"
                                    + " onPerTick=%.4f onOverOff=%.2f",
                            scene.id(),
                            name,
                            off,
                            on,
                            offPerTick,
                            onPerTick,
                            onPerTick / offPerTick);
            System.out.println(line);
            if (healer.getValue().isPresent()) {
                final MobEffect effect = healer.getValue().get().value();
                checkEffectHeals(name, "off", effect, off, 1, line, failures);
                checkEffectHeals(name, "on", effect, on, VirtualTime.ACCELERATION, line, failures);
                continue;
            }
            final float step = off.healPerStep();
            final double vanillaPerTick = step * off.stepsPerTick();
            final double expectedOn = VirtualTime.ACCELERATION * vanillaPerTick * on.ticks();
            if (Math.abs(off.healed - vanillaPerTick * off.ticks()) > step) {
                failures.add(
                        String.format(
                                Locale.ROOT,
                                "Expected %s to heal at an even rate with the rules off: %s",
                                name,
                                line));
            }
            if (Math.abs(on.healed - expectedOn) > step) {
                failures.add(
                        String.format(
                                Locale.ROOT,
                                "Expected %s to heal %.1f, %d times its rules-off rate, with the"
                                        + " rules on: %s",
                                name,
                                expectedOn,
                                VirtualTime.ACCELERATION,
                                line));
            }
        }
        if (!failures.isEmpty()) {
            throw new AssertionError(String.join("\n", failures));
        }
    }

    private static void checkEffectHeals(
            final String name,
            final String half,
            final MobEffect effect,
            final HealLog log,
            final int durationsPerTick,
            final String line,
            final List<String> failures) {
        final int covered = log.durationOpen - log.durationClose;
        final int expectedCovered = durationsPerTick * log.ticks();
        int expectedHeals = 0;
        for (int duration = log.durationOpen; duration > log.durationClose; duration--) {
            if (effect.shouldApplyEffectTickThisTick(duration, log.amplifier)) {
                expectedHeals++;
            }
        }
        if (covered != expectedCovered || log.healTicks.size() != expectedHeals) {
            failures.add(
                    String.format(
                            Locale.ROOT,
                            "Expected %s with the rules %s to cover %d durations in %d ticks and"
                                    + " heal %d times, it covered %d and healed %d times: %s",
                            name,
                            half,
                            expectedCovered,
                            log.ticks(),
                            expectedHeals,
                            covered,
                            log.healTicks.size(),
                            line));
        }
    }

    /// The caption of one effect half: the title names the scene and its rules, and the subtitle
    /// says where the figures are. The figures are on the targets, not in the caption: twelve
    /// targets' numbers do not fit its half of the screen.
    private static String[] caption(final boolean rulesOn) {
        return new String[] {
            EFFECTS_TITLE + ": " + (rulesOn ? "much faster" : "Vanilla behaviour (slow)"),
            "The text over each target counts its hits, lowest health and damage per second"
        };
    }

    private static float[] healthsOf(final MinecraftServer server, final List<Integer> targets) {
        final float[] values = new float[targets.size()];
        for (int index = 0; index < values.length; index++) {
            values[index] = living(server, targets.get(index)).getHealth();
        }
        return values;
    }

    /// Where the server holds each of a scene's targets, and the way it turns them.
    private static List<ShotTarget> shotTargets(
            final TestDedicatedServerContext server, final List<Integer> targets) {
        return server.computeOnServer(
                current -> {
                    final List<ShotTarget> shot = new ArrayList<>();
                    for (int id : targets) {
                        final Entity entity = entity(current, id);
                        shot.add(
                                new ShotTarget(
                                        id,
                                        entity.getName().getString(),
                                        entity.position(),
                                        entity.getYRot(),
                                        entity instanceof ServerPlayer));
                    }
                    return shot;
                });
    }

    private static void waitForShot(
            final ClientGameTestContext context, final String stage, final List<ShotTarget> shot) {
        try {
            context.waitFor(client -> shotViolation(client, shot) == null, 200);
        } catch (AssertionError timeout) {
            throw new AssertionError(
                    stage
                            + ": the client never showed the scene in place: "
                            + context.computeOnClient(client -> shotViolation(client, shot)),
                    timeout);
        }
    }

    /// Fails unless the client shows every target of the scene where the server holds it, with
    /// every player-shaped target facing the camera.
    private static void requireShot(
            final ClientGameTestContext context,
            final String stage,
            final String when,
            final List<ShotTarget> shot) {
        final String violation = context.computeOnClient(client -> shotViolation(client, shot));
        if (violation != null) {
            throw new AssertionError(stage + " " + when + ": " + violation);
        }
    }

    private static String shotViolation(final Minecraft client, final List<ShotTarget> shot) {
        final Vec3 camera = client.player.getEyePosition();
        for (ShotTarget target : shot) {
            final Entity entity = client.level.getEntity(target.id());
            if (entity == null) {
                return target.label() + " is not in the client's world";
            }
            final double dx = entity.getX() - target.position().x;
            final double dz = entity.getZ() - target.position().z;
            // A fish on land flops about its cell; a pinned target and the cloud stay put.
            final double reach = entity instanceof Mob ? 2.0 : 0.1;
            if (dx * dx + dz * dz > reach * reach) {
                return target.label() + " is not at its place";
            }
            if (!target.faces() || !(entity instanceof LivingEntity living)) {
                continue;
            }
            final float body = Mth.wrapDegrees(living.yBodyRot - target.yaw());
            final float head = Mth.wrapDegrees(living.getYHeadRot() - target.yaw());
            if (Math.abs(body) > YAW_TOLERANCE_DEGREES || Math.abs(head) > YAW_TOLERANCE_DEGREES) {
                return String.format(
                        Locale.ROOT,
                        "%s is turned %.0f degrees (body) and %.0f degrees (head) from its yaw %.0f"
                                + " (client yaw %.0f, %d ticks on the client)",
                        target.label(),
                        body,
                        head,
                        target.yaw(),
                        living.getYRot(),
                        living.tickCount);
            }
            // Yaw 0 faces +Z, so a yaw points along (-sin, cos).
            final Vec3 toCamera = camera.subtract(entity.position());
            final float towardCamera = (float) Math.toDegrees(Math.atan2(-toCamera.x, toCamera.z));
            final float offCamera = Mth.wrapDegrees(towardCamera - target.yaw());
            if (Math.abs(offCamera) > CAMERA_TOLERANCE_DEGREES) {
                return String.format(
                        Locale.ROOT,
                        "%s faces %.0f degrees away from the camera",
                        target.label(),
                        offCamera);
            }
        }
        return null;
    }

    private static void assertEffectsAccelerated(final EffectScene scene, final float[][] change) {
        for (int index = 0; index < scene.names().size(); index++) {
            final String name = scene.names().get(index);
            final boolean heals = scene.healers().containsKey(name);
            final float off = heals ? change[0][index] : -change[0][index];
            final float on = heals ? change[1][index] : -change[1][index];
            if (on <= 0.0F || on <= off) {
                throw new AssertionError(
                        "Expected "
                                + name
                                + " to "
                                + (heals ? "heal" : "lose health")
                                + " faster with the rules on: "
                                + off
                                + " with them off, "
                                + on
                                + " with them on");
            }
            if (scene.slowInVanilla().contains(name) && off > 4.0F) {
                throw new AssertionError(
                        "Expected vanilla effect ticking to take at most four health from "
                                + name
                                + " in three readings, it took "
                                + off);
            }
        }
    }

    /// Fails when the caption was pushed more than {@link #CAPTION_LAG_TICKS} ticks ago. This
    /// measures the push cadence, not the screen: {@code runOnClient} blocks until the client
    /// thread has applied the push, and the HUD renders the step it holds every frame, so the
    /// caption on screen is at most one tick older than the last push.
    private static void requireCaptionIsFresh(
            final String stage, final int now, final int pushedTick) {
        if (now - pushedTick > CAPTION_LAG_TICKS) {
            throw new AssertionError(
                    "Expected the caption of "
                            + stage
                            + " to be at most "
                            + CAPTION_LAG_TICKS
                            + " ticks old, it was pushed "
                            + (now - pushedTick)
                            + " ticks ago");
        }
    }

    /// One no-AI mob, for a fish out of water.
    private static int spawnMob(
            final MinecraftServer server,
            final EntityType<? extends Mob> type,
            final String name,
            final Vec3 position) {
        final ServerLevel level = server.overworld();
        final Mob target = type.create(level, EntitySpawnReason.COMMAND);
        if (target == null) {
            throw new AssertionError("Expected to create " + name);
        }
        target.setPos(position.x, position.y, position.z);
        target.setNoAi(true);
        target.setPersistenceRequired();
        target.setCustomName(Component.literal(name));
        target.setCustomNameVisible(true);
        level.addFreshEntity(target);
        return target.getId();
    }

    private static void cellFootprint(final ServerLevel level, final int x, final int z) {
        for (int dx = -EFFECT_CELL_HALF_SIZE; dx <= EFFECT_CELL_HALF_SIZE; dx++) {
            for (int dz = -EFFECT_CELL_HALF_SIZE; dz <= EFFECT_CELL_HALF_SIZE; dz++) {
                setBlock(
                        level,
                        x + dx,
                        ARENA_Y - 1,
                        z + dz,
                        dx == 0 && dz == 0 ? Blocks.STONE : Blocks.STONE_BRICKS);
                setBlock(level, x + dx, ARENA_Y, z + dz, Blocks.AIR);
                setBlock(level, x + dx, ARENA_Y + 1, z + dz, Blocks.AIR);
            }
        }
    }

    private static void plainCell(final ServerLevel level, final int x, final int z) {
        cellFootprint(level, x, z);
    }

    private static void lavaCell(final ServerLevel level, final int x, final int z) {
        cellFootprint(level, x, z);
        setBlock(level, x, ARENA_Y, z, Blocks.LAVA);
        setBlock(level, x + 1, ARENA_Y, z, Blocks.GLASS);
        setBlock(level, x - 1, ARENA_Y, z, Blocks.GLASS);
        setBlock(level, x, ARENA_Y, z + 1, Blocks.GLASS);
        setBlock(level, x, ARENA_Y, z - 1, Blocks.GLASS);
    }

    private static void snowCell(final ServerLevel level, final int x, final int z) {
        cellFootprint(level, x, z);
        setBlock(level, x, ARENA_Y, z, Blocks.POWDER_SNOW);
    }

    private static void cactusCell(final ServerLevel level, final int x, final int z) {
        cellFootprint(level, x, z);
        setBlock(level, x, ARENA_Y - 2, z, Blocks.STONE);
        setBlock(level, x, ARENA_Y - 1, z, Blocks.SAND);
        setBlock(level, x, ARENA_Y, z, Blocks.CACTUS);
    }

    private static void drowningCell(final ServerLevel level, final int x, final int z) {
        cellFootprint(level, x, z);
        // Two blocks of water so the target's eyes sit under the surface, held in by glass inside
        // the same 3x3 cell footprint as every other effect setup.
        for (int y = ARENA_Y; y <= ARENA_Y + 1; y++) {
            setBlock(level, x, y, z, Blocks.WATER);
            setBlock(level, x + 1, y, z, Blocks.GLASS);
            setBlock(level, x - 1, y, z, Blocks.GLASS);
            setBlock(level, x, y, z + 1, Blocks.GLASS);
            setBlock(level, x, y, z - 1, Blocks.GLASS);
        }
    }

    private static void setBlock(
            final ServerLevel level, final int x, final int y, final int z, final Block block) {
        level.setBlockAndUpdate(new BlockPos(x, y, z), block.defaultBlockState());
    }

    private static ItemStack loadedCrossbow(final ItemStack projectile) {
        final ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.set(
                DataComponents.CHARGED_PROJECTILES,
                ChargedProjectiles.ofNonEmpty(List.of(projectile)));
        return crossbow;
    }

    /// A firework rocket with one small-ball explosion, which is what makes
    /// FireworkRocketEntity#dealExplosionDamage deal damage at all: a rocket item with no {@code
    /// FIREWORKS} component has no explosion to apply.
    private static ItemStack fireworkRocket() {
        final ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        final FireworkExplosion explosion =
                new FireworkExplosion(
                        FireworkExplosion.Shape.SMALL_BALL,
                        IntList.of(0xFF5555),
                        IntList.of(0xFFFFFF),
                        true,
                        true);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(explosion)));
        return rocket;
    }

    private static void giveSword(final ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setSelectedSlot(0);
        player.getInventory().setItem(0, new ItemStack(Items.WOODEN_SWORD));
    }

    /// One decimal for every health figure the caption prints, so a rocket's fractional damage
    /// reads like the other scenarios' numbers.
    private static String health(final float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static Vec3 chest(final TestDedicatedServerContext server, final int entityId) {
        return server.computeOnServer(current -> chest(entity(current, entityId)));
    }

    private static Vec3 chest(final Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    private static Entity entity(final MinecraftServer server, final int entityId) {
        final Entity entity = server.overworld().getEntity(entityId);
        if (entity == null) {
            throw new AssertionError("Expected entity " + entityId + " in the showcase arena");
        }
        return entity;
    }

    private static LivingEntity living(final MinecraftServer server, final int entityId) {
        final Entity entity = entity(server, entityId);
        if (!(entity instanceof LivingEntity living)) {
            throw new AssertionError("Expected a living entity at " + entityId);
        }
        return living;
    }

    private static ServerPlayer player(final MinecraftServer server, final int playerId) {
        final Entity entity = server.overworld().getEntity(playerId);
        if (!(entity instanceof ServerPlayer player)) {
            throw new AssertionError("Expected the showcase player at entity id " + playerId);
        }
        return player;
    }

    /// Connects a player-shaped, survival target the way a vanilla GameTest does, so the vanilla
    /// client renders it as a player the mod's damage applies to. Its food level sits below the
    /// regeneration threshold and above starvation, so its health only changes when something hits
    /// it. Creates a dummy once, parked far from the arena, and remembers its id.
    ///
    /// A dummy entering the client's view is spawned with the last rotation its ServerEntity sent
    /// (ClientboundAddEntityPacket.java:45-49, ServerEntity.java:93 and 201-205 in the 26.3
    /// sources), and the client builds its body from that, so the dummy holds its shown yaw from
    /// before it joins.
    private static void createDummy(final MinecraftServer server, final String name) {
        final ServerLevel level = server.overworld();
        final CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        final ServerPlayer target =
                new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        final float yaw = DUMMY_YAWS.get(name);
        target.setYRot(yaw);
        target.setYHeadRot(yaw);
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        // A player a player hits is knocked back on its own client: Player#causeExtraKnockback
        // sends the target's motion to its connection and restores the server's copy
        // (Player.java:1141-1145 in the 26.3 sources). The fake client has no client to apply it,
        // so the motion is kept here and applied at the start of the target's next tick, as a
        // real client applies it.
        channel.pipeline()
                .addFirst(
                        new ChannelOutboundHandlerAdapter() {
                            @Override
                            public void write(
                                    final ChannelHandlerContext context,
                                    final Object message,
                                    final ChannelPromise promise)
                                    throws Exception {
                                if (message instanceof ClientboundSetEntityMotionPacket motion
                                        && motion.id() == target.getId()) {
                                    PENDING_MOTION.put(motion.id(), motion.movement());
                                }
                                super.write(context, message, promise);
                            }
                        });
        server.getPlayerList().placeNewPlayer(connection, target, cookie);
        // ServerPlayer#isInvulnerableTo rejects every damage source until the client acknowledges
        // the world load, which a real client does with this packet after its 60-tick load timer;
        // the fake client is already loaded.
        target.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        target.setGameMode(GameType.SURVIVAL);
        target.teleportTo(level, PARKING.x, PARKING.y, PARKING.z, Set.of(), yaw, 0.0F, false);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(EFFECT_TARGET_HEALTH);
        target.setHealth(EFFECT_TARGET_HEALTH);
        target.getFoodData().setFoodLevel(17);
        target.getFoodData().setSaturation(0.0F);
        // A projectile knocks its target along the line it came in on (LivingEntity.java:1293-1305
        // and Projectile.java:444-448 in the 26.3 sources), which is towards the camera, and nine
        // crossbow shots in a row walked the dummy into the lens. Full resistance zeroes the
        // knockback before it moves anything (LivingEntity.java:1647-1649).
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        target.setCustomName(Component.literal(name));
        target.setCustomNameVisible(true);
        DUMMIES.put(name, target.getId());
        TRACKED.put(target.getUUID(), new TrackedTarget(target.getUUID(), name, PARKING));
        publishTrackedIds();
    }

    /// Publishes the tracked ids for the client thread, which must not read {@link #TRACKED} while
    /// the server thread changes it.
    private static void publishTrackedIds() {
        final Map<UUID, Vec3> anchors = new LinkedHashMap<>();
        TRACKED.forEach(
                (id, tracked) -> {
                    if (tracked.anchor() != null) {
                        anchors.put(id, tracked.anchor());
                    }
                });
        TRACKED_ANCHORS = Map.copyOf(anchors);
    }

    /// An effect target: pinned in its cell with full effect-target health, facing the camera.
    private static int placeTarget(
            final MinecraftServer server, final String name, final Vec3 position) {
        return placeTarget(server, name, position, EFFECT_TARGET_HEALTH);
    }

    /// Moves a pre-created dummy to its scenario position with a fresh health pool, facing its yaw,
    /// and pins it there so knockback cannot move it out of the shot.
    private static int placeTarget(
            final MinecraftServer server,
            final String name,
            final Vec3 position,
            final float health) {
        final Integer id = DUMMIES.get(name);
        if (id == null) {
            throw new AssertionError("Expected the dummy " + name + " to exist");
        }
        resetTarget(server, id, health);
        final ServerPlayer target = player(server, id);
        target.teleportTo(
                server.overworld(),
                position.x,
                position.y,
                position.z,
                Set.of(),
                DUMMY_YAWS.get(name),
                0.0F,
                false);
        TRACKED.put(target.getUUID(), new TrackedTarget(target.getUUID(), name, position));
        publishTrackedIds();
        return id;
    }

    /// Moves a pre-created dummy to a knockback stage's start with a fresh health pool and lets
    /// real knockback move it: nothing pins it and its knockback resistance is zero, so every hit
    /// that takes vanilla's full-damage path pushes it along the floor. {@link #parkTarget}
    /// restores the resistance.
    private static int placeFreeTarget(
            final MinecraftServer server, final String name, final Vec3 position) {
        final int id = placeTarget(server, name, position, WEAPON_TARGET_HEALTH);
        final ServerPlayer target = player(server, id);
        target.setDeltaMovement(Vec3.ZERO);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        TRACKED.put(target.getUUID(), new TrackedTarget(target.getUUID(), name, null));
        publishTrackedIds();
        return id;
    }

    /// Gives a dummy a fresh health pool and clears what the last half left on it: fire, frost,
    /// effects, stuck arrows, spent air and the feeding.
    private static void resetTarget(
            final MinecraftServer server, final int targetId, final float health) {
        FED.remove(targetId);
        final ServerPlayer target = player(server, targetId);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        target.setHealth(health);
        target.damageCooldownTime = 0;
        target.getFoodData().setFoodLevel(17);
        target.getFoodData().setSaturation(0.0F);
        target.setRemainingFireTicks(0);
        target.setTicksFrozen(0);
        target.setArrowCount(0);
        target.setAirSupply(target.getMaxAirSupply());
        target.removeAllEffects();
    }

    /// Sends a dummy back to the parking spot so the next scenario's shot is clean; any other
    /// entity is discarded.
    private static void parkTarget(final MinecraftServer server, final int entityId) {
        FED.remove(entityId);
        final Entity target = server.overworld().getEntity(entityId);
        if (target instanceof ServerPlayer player) {
            final String name =
                    DUMMIES.entrySet().stream()
                            .filter(entry -> entry.getValue() == entityId)
                            .map(Map.Entry::getKey)
                            .findFirst()
                            .orElseThrow();
            player.removeAllEffects();
            player.setDeltaMovement(Vec3.ZERO);
            player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
            player.setRemainingFireTicks(0);
            player.setHealth(player.getMaxHealth());
            player.teleportTo(
                    server.overworld(),
                    PARKING.x,
                    PARKING.y,
                    PARKING.z,
                    Set.of(),
                    DUMMY_YAWS.get(name),
                    0.0F,
                    false);
            TRACKED.put(player.getUUID(), new TrackedTarget(player.getUUID(), name, PARKING));
            publishTrackedIds();
        } else if (target != null) {
            target.discard();
        }
    }

    private static void restoreState(final MinecraftServer server) {
        restoreRules(server);
        setWeather(server, false, false);
        clearFireAround(server.overworld(), RANGE_TARGET);
        TRACKED.clear();
        publishTrackedIds();
        hitLog = null;
        FED.clear();
        final Objective air = server.getScoreboard().getObjective(AIR_OBJECTIVE);
        if (air != null) {
            server.getScoreboard().removeObjective(air);
        }
        HEAL_LOGS.clear();
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if (player.getCustomName() != null) {
                server.getPlayerList().remove(player);
            }
        }
        if (!server.getPlayerList().getPlayers().isEmpty()) {
            final ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.removeEffect(MobEffects.WATER_BREATHING);
            player.setAirSupply(player.getMaxAirSupply());
            player.getInventory().clearContent();
        }
    }

    private static void restoreRules(final MinecraftServer server) {
        final GameRules rules = server.overworld().getGameRules();
        rules.set(ModGameRules.disableIframes, false, server);
        rules.set(ModGameRules.fasterEffectTicking, false, server);
        rules.set(ModGameRules.disableAttackCooldown, false, server);
        rules.set(ModGameRules.instantShoot, false, server);
    }
}

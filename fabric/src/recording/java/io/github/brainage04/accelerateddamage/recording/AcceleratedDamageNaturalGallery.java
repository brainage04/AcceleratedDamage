package io.github.brainage04.accelerateddamage.recording;

import com.mojang.authlib.GameProfile;
import io.github.brainage04.accelerateddamage.config.AcceleratedDamageConfigManager;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.GalleryBot;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Takes Accelerated Damage's two pairs of store pictures: arrows in a meadow, a sword in a desert.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class AcceleratedDamageNaturalGallery implements FabricClientGameTest {
    // The places are picked for the valley-range-around-ocean world in gallery-worlds.json.
    private static final GalleryView ARROW_VIEW =
            new GalleryView(264.0D, 111.33D, 141.4D, 180.0F, 3.094F);
    private static final BlockPos LEFT_ARCHER = new BlockPos(258, 0, 134);
    private static final BlockPos RIGHT_ARCHER = new BlockPos(269, 0, 134);
    private static final GalleryView MELEE_VIEW =
            new GalleryView(-202.0D, 64.0D, 2160.9D, 180.0F, 13.5F);
    private static final Vec3 OPPONENT = new Vec3(-202.0D, 64.0D, 2157.9D);

    private static final double AIM_LIFT = 0.42D;
    private static final int RAPID_FIRE_TICKS = 6;
    private static final int BARRAGE_TICKS = 3;
    private static final int BARRAGE_SHOTS = 12;
    private static final int NEAR_SHOTS = 8;
    private static final int STUCK_ARROWS = 24;
    private static final int MELEE_BURST_TICKS = 3;
    private static final int MELEE_HITS_PER_TICK = 2;
    private static final int VOLLEY_TICKS = 13;
    private static final int SECOND_SHOT_TICK = 11;
    private static final double HALF_DRAWN_LIFT = 1.1D;

    private NaturalGallery gallery;

    @Override
    public void runTest(final ClientGameTestContext context) {
        NaturalGallery.run(
                context,
                Difficulty.NORMAL,
                level -> {
                    ClientGameTestScenes.runCommand(level.getServer(), "team add gallery");
                    ClientGameTestScenes.runCommand(
                            level.getServer(), "team modify gallery nametagVisibility never");
                    return ARROW_VIEW;
                },
                this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        if (this.gallery.wants("01-arrow-stream-before")) {
            this.arrows(false);
            this.arrows(true);
        }
        if (this.gallery.wants("03-melee-combo-before")) {
            this.melee(false);
            this.melee(true);
        }
    }

    private void arrows(final boolean accelerated) {
        final String shot = accelerated ? "02-arrow-stream-after" : "01-arrow-stream-before";
        // The viewer has the owner's own profile, so the left archer only borrows the skin.
        final GameProfile owner = this.gallery.roster().owner();
        final List<GalleryBot> archers =
                this.gallery.join(
                        List.of(
                                new GameProfile(
                                        UUIDUtil.createOfflinePlayerUUID("Archer"),
                                        "Archer",
                                        owner.properties()),
                                this.gallery.roster().friend("d3rLord3")));
        final ServerPlayer left = archers.get(0).player();
        final ServerPlayer right = archers.get(1).player();
        this.gallery.onServer(
                viewer -> {
                    accelerate(viewer.level().getServer(), accelerated, accelerated, false);
                    this.clearScene(viewer, ARROW_VIEW);
                    viewer.setGameMode(GameType.SPECTATOR);
                    ARROW_VIEW.place(viewer);
                    archer(left, LEFT_ARCHER, 0.2D, Items.IRON_CHESTPLATE);
                    archer(right, RIGHT_ARCHER, 0.8D, Items.DIAMOND_CHESTPLATE);
                    aimAt(left, chest(right));
                    aimAt(right, chest(left));
                    draw(left);
                    draw(right);
                    archers.forEach(GalleryBot::sync);
                });
        this.gallery.look(ARROW_VIEW, CameraType.FIRST_PERSON);
        this.gallery.waitForHands();
        this.gallery.settle();

        this.gallery.onServer(
                _ -> {
                    for (int tick = 0; tick < BowItem.MAX_DRAW_DURATION; tick++) {
                        right.doTick();
                    }
                });
        for (int tick = 0; tick < VOLLEY_TICKS; tick++) {
            final int current = tick;
            this.gallery.onServer(
                    _ -> {
                        if (current == 0 || !accelerated && current == SECOND_SHOT_TICK) {
                            release(
                                    right,
                                    chest(left)
                                            .add(
                                                    0.0D,
                                                    current == 0 ? 0.0D : HALF_DRAWN_LIFT,
                                                    0.0D));
                        } else if (accelerated && current >= VOLLEY_TICKS - BARRAGE_TICKS) {
                            barrage(right, left, current - (VOLLEY_TICKS - BARRAGE_TICKS));
                        } else if (accelerated
                                && current >= VOLLEY_TICKS - BARRAGE_TICKS - RAPID_FIRE_TICKS) {
                            shoot(right, chest(left));
                            shoot(right, chest(left));
                        }
                        right.doTick();
                    });
            this.gallery.context().waitTick();
        }
        this.gallery.onServer(
                viewer -> {
                    final long flying =
                            looseArrows(viewer.level(), ARROW_VIEW).stream()
                                    .filter(arrow -> arrow.getDeltaMovement().lengthSqr() > 1.0E-4D)
                                    .count();
                    ClientGameTestScenes.require(
                            left.isAlive()
                                    && left.hurtTime > 0
                                    && (accelerated
                                            ? flying >= STUCK_ARROWS
                                            : flying == 1 && left.getArrowCount() == 1),
                            shot
                                    + ": the left archer has "
                                    + left.getArrowCount()
                                    + " arrows stuck and hurt time "
                                    + left.hurtTime
                                    + ", and "
                                    + flying
                                    + " arrows fly");
                });
        this.capture(shot, ARROW_VIEW);
        this.gallery.dismissBots();
    }

    private static void archer(
            final ServerPlayer player,
            final BlockPos column,
            final double offset,
            final Item chestplate) {
        GalleryKit.wearing(null, chestplate, Items.IRON_LEGGINGS, Items.DIAMOND_BOOTS)
                .holding(Items.BOW)
                .backpack(new ItemStack(Items.ARROW, 64))
                .equip(player);
        standAt(player, new Vec3(column.getX() + offset, 0.0D, column.getZ()));
        toughen(player, 200.0D);
    }

    private static void release(final ServerPlayer shooter, final Vec3 aim) {
        aimAt(shooter, aim);
        newArrows(
                shooter,
                () -> {
                    shooter.releaseUsingItem();
                    draw(shooter);
                });
    }

    /** Spreads one tick of arrows along their flight, so the stream has no gaps between ticks. */
    private static void barrage(
            final ServerPlayer shooter, final ServerPlayer target, final int volley) {
        final Vec3 aim = chest(target);
        for (int shot = 0; shot < BARRAGE_SHOTS; shot++) {
            final double up = ((shot * 7 + volley * 5) % 9 - 4) * 0.065D;
            final double side = ((shot * 5 + volley * 3) % 7 - 3) * 0.075D;
            final double progress = (double) shot / BARRAGE_SHOTS;
            for (AbstractArrow arrow : shoot(shooter, aim.add(0.0D, up, side))) {
                final Vec3 velocity = arrow.getDeltaMovement();
                fly(
                        arrow,
                        arrow.position()
                                .add(velocity.scale(progress))
                                .add(0.0D, up * 0.65D, side * 0.85D),
                        velocity);
            }
        }
        if (volley < BARRAGE_TICKS - 1) {
            return;
        }
        // Slower arrows fill the first blocks in front of the bow.
        for (int shot = 0; shot < NEAR_SHOTS; shot++) {
            final double up = (shot * 5 % 7 - 3) * 0.065D;
            final double side = (shot * 3 % 5 - 2) * 0.07D;
            final double progress = 2.0D * shot / NEAR_SHOTS;
            for (AbstractArrow arrow : shoot(shooter, aim.add(0.0D, up, side))) {
                final Vec3 velocity = arrow.getDeltaMovement().scale(0.32D);
                fly(
                        arrow,
                        arrow.position()
                                .add(velocity.normalize().scale(0.95D))
                                .add(velocity.scale(progress))
                                .add(0.0D, up * 0.5D, side * 0.65D),
                        velocity);
            }
        }
        target.setArrowCount(Math.max(target.getArrowCount(), STUCK_ARROWS));
        push(target, new Vec3(-0.55D, 0.28D, 0.0D));
    }

    private static List<AbstractArrow> shoot(final ServerPlayer shooter, final Vec3 aim) {
        shooter.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
        aimAt(shooter, aim);
        return newArrows(
                shooter,
                () -> {
                    draw(shooter);
                    shooter.releaseUsingItem();
                    draw(shooter);
                });
    }

    private static List<AbstractArrow> newArrows(final ServerPlayer shooter, final Runnable shot) {
        final List<AbstractArrow> before = looseArrows(shooter.level(), ARROW_VIEW);
        shot.run();
        final List<AbstractArrow> arrows =
                new ArrayList<>(looseArrows(shooter.level(), ARROW_VIEW));
        arrows.removeAll(before);
        ClientGameTestScenes.require(
                !arrows.isEmpty(), shooter.getScoreboardName() + "'s bow shot nothing");
        arrows.forEach(arrow -> arrow.setCritArrow(false));
        return arrows;
    }

    private static List<AbstractArrow> looseArrows(
            final ServerLevel level, final GalleryView view) {
        return level.getEntitiesOfClass(
                AbstractArrow.class, AABB.ofSize(view.position(), 64.0D, 32.0D, 64.0D));
    }

    private static void fly(final AbstractArrow arrow, final Vec3 position, final Vec3 velocity) {
        arrow.setPos(position);
        arrow.setDeltaMovement(velocity);
        arrow.setYRot((float) Math.toDegrees(Mth.atan2(velocity.x, velocity.z)));
        arrow.setXRot((float) Math.toDegrees(Mth.atan2(velocity.y, velocity.horizontalDistance())));
        arrow.yRotO = arrow.getYRot();
        arrow.xRotO = arrow.getXRot();
    }

    private void melee(final boolean accelerated) {
        final String shot = accelerated ? "04-melee-combo-after" : "03-melee-combo-before";
        final ClientGameTestContext context = this.gallery.context();
        final GalleryBot bot =
                this.gallery
                        .join(List.of(this.gallery.roster().friend("NineTailDemonFox")))
                        .getFirst();
        final ServerPlayer opponent = bot.player();
        this.gallery.onServer(
                viewer -> {
                    accelerate(viewer.level().getServer(), false, accelerated, accelerated);
                    this.clearScene(viewer, MELEE_VIEW);
                    GalleryKit.wearing(
                                    null,
                                    Items.IRON_CHESTPLATE,
                                    Items.DIAMOND_LEGGINGS,
                                    Items.IRON_BOOTS)
                            .holding(Items.DIAMOND_SWORD)
                            .equip(opponent);
                    standAt(opponent, OPPONENT);
                    toughen(opponent, 120.0D);
                    viewer.setGameMode(GameType.SURVIVAL);
                    swordsman(viewer.level()).equip(viewer);
                    MELEE_VIEW.place(viewer);
                    aimAt(opponent, viewer.getEyePosition());
                    bot.sync();
                });
        this.gallery.look(MELEE_VIEW, CameraType.FIRST_PERSON);
        this.gallery.waitForHands();
        this.gallery.settle();
        context.waitTicks(
                this.gallery
                        .server()
                        .computeOnServer(
                                server ->
                                        Mth.ceil(
                                                this.gallery
                                                        .viewer(server)
                                                        .getCurrentItemAttackStrengthDelay())));
        this.gallery.aimAt(opponent, opponent.getBbHeight() / 2.0D);
        final GalleryView camera =
                context.computeOnClient(
                        client ->
                                new GalleryView(
                                        client.player.position(),
                                        client.player.getYRot(),
                                        client.player.getXRot()));
        int landed = 0;
        for (int tick = 0; tick < MELEE_BURST_TICKS; tick++) {
            final int current = tick;
            landed +=
                    this.gallery
                            .server()
                            .computeOnServer(
                                    server ->
                                            combo(this.gallery.viewer(server), opponent, current));
            if (tick == MELEE_BURST_TICKS - 1) {
                swing(context);
            }
            context.waitTick();
        }
        final int hits = landed;
        ClientGameTestScenes.require(
                accelerated
                        ? hits == MELEE_BURST_TICKS * MELEE_HITS_PER_TICK
                        : hits == 1 || hits == 2,
                shot + ": " + hits + " hits landed");
        this.gallery.onServer(
                _ ->
                        ClientGameTestScenes.require(
                                opponent.hurtTime > 0
                                        && accelerated
                                                == opponent.getHealth()
                                                        <= opponent.getMaxHealth() - 24.0F,
                                shot + ": the opponent has " + opponent.getHealth() + " health"));
        this.capture(shot, camera);
        this.gallery.dismissBots();
    }

    private static int combo(
            final ServerPlayer viewer, final ServerPlayer opponent, final int tick) {
        int landed = 0;
        for (int hit = 0; hit < MELEE_HITS_PER_TICK; hit++) {
            final float health = opponent.getHealth();
            hit(viewer, opponent);
            landed += opponent.getHealth() < health ? 1 : 0;
        }
        if (landed == 0) {
            return 0;
        }
        push(opponent, new Vec3(0.0D, tick == 0 ? 0.10D : 0.16D, -0.14D));
        if (landed == 1) {
            final Vec3 at = middle(opponent);
            particles(opponent, ParticleTypes.SWEEP_ATTACK, at.add(0.0D, 0.25D, 0.55D), 1);
            particles(opponent, ParticleTypes.ENCHANTED_HIT, at, 14);
            particles(opponent, ParticleTypes.DAMAGE_INDICATOR, at, 4);
        } else if (tick == MELEE_BURST_TICKS - 2) {
            sweep(viewer, opponent, 0.95D, 0.35D, 0.72D, 0.45D);
        } else if (tick == MELEE_BURST_TICKS - 1) {
            opponent.setXRot(-22.0F);
            sweep(viewer, opponent, 0.65D, 0.05D, 0.25D, 0.55D);
            final Vec3 at = middle(opponent);
            final ServerLevel level = opponent.level();
            level.sendParticles(
                    ParticleTypes.ENCHANTED_HIT,
                    at.x,
                    at.y + 0.10D,
                    at.z,
                    56,
                    0.65D,
                    0.60D,
                    0.45D,
                    0.20D);
            level.sendParticles(
                    ParticleTypes.CRIT, at.x, at.y + 0.10D, at.z, 48, 0.65D, 0.60D, 0.45D, 0.18D);
            level.sendParticles(
                    ParticleTypes.DAMAGE_INDICATOR,
                    at.x,
                    at.y + 0.20D,
                    at.z,
                    18,
                    0.50D,
                    0.40D,
                    0.35D,
                    0.12D);
        }
        return landed;
    }

    private static void particles(
            final ServerPlayer opponent,
            final ParticleOptions kind,
            final Vec3 at,
            final int count) {
        final double spread = count == 1 ? 0.0D : 0.45D;
        opponent.level()
                .sendParticles(
                        kind,
                        at.x,
                        at.y,
                        at.z,
                        count,
                        spread,
                        spread,
                        spread,
                        count == 1 ? 0.0D : 0.15D);
    }

    /** Three sweep arcs around the opponent: two at the sides and a higher one in the middle. */
    private static void sweep(
            final ServerPlayer viewer,
            final ServerPlayer opponent,
            final double side,
            final double up,
            final double middleUp,
            final double towardsViewer) {
        final Vec3 middle = middle(opponent);
        final Vec3 near =
                middle.add(
                        viewer.getEyePosition().subtract(middle).normalize().scale(towardsViewer));
        for (Vec3 offset :
                List.of(
                        new Vec3(-side, up, 0.0D),
                        new Vec3(0.0D, middleUp, 0.0D),
                        new Vec3(side, up, 0.0D))) {
            final Vec3 at = near.add(offset);
            opponent.level()
                    .sendParticles(
                            ParticleTypes.SWEEP_ATTACK,
                            at.x,
                            at.y,
                            at.z,
                            0,
                            0.0D,
                            0.0D,
                            0.0D,
                            0.0D);
        }
    }

    private static void hit(final ServerPlayer viewer, final ServerPlayer opponent) {
        viewer.setOnGround(true);
        viewer.setSprinting(false);
        viewer.fallDistance = 0.0D;
        viewer.attack(opponent);
    }

    private static void swing(final ClientGameTestContext context) {
        context.runOnClient(
                client ->
                        client.player.swing(
                                InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false));
        context.waitTick();
    }

    private void capture(final String name, final GalleryView view) {
        this.gallery.requireViewer(view);
        this.gallery.context().runOnClient(client -> client.gui.hud.getChat().clearMessages(true));
        this.gallery.capture(name);
    }

    private void clearScene(final ServerPlayer viewer, final GalleryView view) {
        this.gallery.clearScene(viewer.level(), view.position());
        for (GalleryBot bot : this.gallery.bots()) {
            bot.player().setGameMode(GameType.SURVIVAL);
            ClientGameTestScenes.runCommand(
                    viewer.level().getServer(),
                    "team join gallery " + bot.player().getScoreboardName());
        }
        viewer.level()
                .getEntitiesOfClass(Mob.class, AABB.ofSize(view.position(), 64.0D, 32.0D, 64.0D))
                .forEach(Entity::discard);
    }

    private static void accelerate(
            final MinecraftServer server,
            final boolean instantShoot,
            final boolean noIframes,
            final boolean noCooldown) {
        final var config = AcceleratedDamageConfigManager.config();
        config.setInstantShoot(instantShoot);
        config.setDisableIFrames(noIframes);
        config.setDisableAttackCooldown(noCooldown);
        config.setFasterEffectTicking(false);
    }

    private static GalleryKit swordsman(final ServerLevel level) {
        final ItemStack sword =
                ClientGameTestScenes.enchanted(
                        level, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 4);
        ClientGameTestScenes.enchant(level, sword, Enchantments.UNBREAKING, 3);
        sword.setDamageValue(64);
        return GalleryKit.wearing(
                        Items.IRON_HELMET,
                        Items.DIAMOND_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.DIAMOND_BOOTS)
                .hotbar(
                        sword,
                        worn(Items.DIAMOND_AXE, 41),
                        worn(Items.IRON_SHOVEL, 23),
                        worn(Items.DIAMOND_PICKAXE, 92),
                        new ItemStack(Items.COOKED_BEEF, 24),
                        new ItemStack(Items.GOLDEN_APPLE, 4),
                        new ItemStack(Items.LAVA_BUCKET),
                        new ItemStack(Items.SANDSTONE, 48),
                        new ItemStack(Items.WATER_BUCKET))
                .backpack(new ItemStack(Items.ARROW, 32))
                .vitals(18.0F, 18, 22, 0.58F, 0.0F);
    }

    private static ItemStack worn(final Item item, final int damage) {
        final ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    private static void toughen(final ServerPlayer player, final double health) {
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        player.setHealth((float) health);
    }

    private static void standAt(final ServerPlayer player, final Vec3 column) {
        new GalleryView(column.x, groundY(player, column), column.z, 0.0F, 0.0F).place(player);
        player.setOnGround(true);
    }

    /** A bot has no client to move it, so knockback has to place it. */
    private static void push(final ServerPlayer player, final Vec3 offset) {
        final Vec3 to = player.position().add(offset);
        final double ground = groundY(player, to);
        new GalleryView(to.x, Math.max(to.y, ground), to.z, player.getYRot(), player.getXRot())
                .place(player);
        player.setOnGround(to.y <= ground);
    }

    private static int groundY(final ServerPlayer player, final Vec3 column) {
        return ClientGameTestScenes.topY(
                player.level(),
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mth.floor(column.x),
                Mth.floor(column.z));
    }

    private static void draw(final ServerPlayer player) {
        player.startUsingItem(InteractionHand.MAIN_HAND);
    }

    private static void aimAt(final ServerPlayer player, final Vec3 point) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, point);
        player.setYHeadRot(player.getYRot());
        player.setYBodyRot(player.getYRot());
    }

    private static Vec3 middle(final ServerPlayer player) {
        return player.getBoundingBox().getCenter();
    }

    /** A little above the middle, because the arrow drops on its way. */
    private static Vec3 chest(final ServerPlayer player) {
        return middle(player).add(0.0D, AIM_LIFT, 0.0D);
    }
}

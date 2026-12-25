package io.github.brainage04.telekinesis;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.minecraftmodconventions.BlastStand;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.ShowcaseStandard;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariants;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The showcase film. Each feature is a pair of stages at one site: the same view, tool and input
 * with Telekinesis off, then with it on. The player types the command that switches it, and each
 * stage checks on the server where the drops its caption names ended up.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class TelekinesisShowcase {
    private static final float NORTH = 180.0F;
    private static final double CENTRE_X = 8.5D;

    /**
     * No vanilla drop gets into pickup range here, so no scene has to step back. A player picks up
     * what touches the box one block around it (Player.java:463), whose near side is at 10.8. A
     * chest's stack starts at 8.875 at most, flies at 0.115 blocks a tick at most
     * (Containers.java:32-46) and lies still after 1.78 blocks, so its near side is at 10.78 at
     * most. It doesn't bounce: landing on such ground takes its fall away (Entity.java:849-868).
     * Every other drop starts slower or lower.
     */
    private static final double STAND_Z = 12.1D;

    /**
     * The reach of an attack, three blocks, ends here for something in the lowest row of the wall.
     * Hung higher, its drop could fall below the picture.
     */
    private static final double HANGING_STAND_Z = 11.82D;

    /**
     * Entities stand as near to the player as their cell lets them: a vehicle's cargo starts inside
     * the cell, wherever the vehicle stands in it.
     */
    private static final double ENTITY_Z = 8.95D;

    private static final double CUSHION_Z = 9.5D;

    /**
     * From here the axe just reaches the top log. A log hardly ever slides into pickup range from
     * so high, and then the scene fails.
     */
    private static final double TREE_STAND_Z = 11.92D;

    private static final double TNT_STAND_Z = 12.5D;
    private static final double ANCHOR_STAND_Z = 10.9D;

    /** The view shows the ore in the floor and, above the hotbar, the player's own feet. */
    private static final double ORE_IN_FLOOR_AIM_Z = 11.3D;

    /** The site is one chunk, so no stage loads another. */
    private static final int SITE_SIZE = 16;

    private static final int SITE_HEIGHT = 11;
    private static final int SITE_DEPTH = 3;

    // The vignette starts fully dark on joining and fades by 1% a tick (Hud.java:1057).
    private static final int VIGNETTE_FADE_TICKS = 300;
    // A new tool's name stays over the hotbar for at most 40 ticks (Hud.java:1201).
    private static final int TOOL_NAME_TICKS = 40;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int ACTION_TIMEOUT_TICKS = 300;
    private static final int RENDER_IDLE_TICKS = 5;
    private static final int TYPE_VISIBLE_TICKS = 8;
    private static final int COMMAND_SETTLE_TICKS = 4;
    private static final int PUNCH_TICKS = 3;
    private static final int MAX_PUNCHES = 12;
    private static final int CLICK_TICKS = SharedConstants.TICKS_PER_SECOND / 5;
    private static final int LEAF_DECAY_TICK_SPEED = 600;
    private static final int TREE_TURN_TICKS = 12;
    private static final long OAK_SEED = 4L;

    /** An oak's leaves start this many logs from the ground with this seed. */
    private static final int BARE_LOGS = 3;

    /** The view on the ground around the trunk. */
    private static final float FALLEN_TREE_PITCH = 24.0F;

    /** The edge of the top log's underside, just within the reach of 4.5 blocks. */
    private static final double TOP_LOG_AIM_Z = 8.97D;

    private static final double ARRIVED = 0.01D;
    private static final double AT_YOUR_FEET = 0.5D;

    /** Player.aiStep reaches this far for items (Player.java:463). */
    private static final Vec3 PICKUP_REACH = new Vec3(1.0D, 0.5D, 1.0D);

    /** Half the height of the picture one block ahead of the camera. */
    private static final double HALF_PICTURE =
            Math.tan(Math.toRadians(ShowcaseStandard.DEFAULT_FOV / 2.0D));

    /** The armour bar is the highest part of the player's bars (Hud.java:789 and 823). */
    private static final double BARS_HEIGHT = 39.0D + 10.0D;

    private static final double ABOVE_BARS =
            1.0D
                    - 2.0D
                            * BARS_HEIGHT
                            * ShowcaseStandard.SHOWCASE_GUI_SCALE
                            / ShowcaseStandard.SHOWCASE_HEIGHT;

    private static final double PICTURE_ASPECT =
            (double) ShowcaseStandard.SHOWCASE_WIDTH / ShowcaseStandard.SHOWCASE_HEIGHT;
    private static final float LOOK_AROUND_PITCH = 20.0F;
    private static final List<Item> LEAF_DROPS =
            List.of(Items.OAK_SAPLING, Items.STICK, Items.APPLE);
    // Full stacks stay apart on the ground (ItemEntity.areMergable), so many are in view.
    private static final int EMERALD_STACKS = 27;
    private static final int LEAST_VISIBLE_STACKS = 5;
    private static final String EACH_FEATURE_HAS_ITS_OWN_VIEW =
            "Another thing to break, which the view is on from the start";

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final int floor;
    private final BlockPos target;
    private final int tickSpeed;
    private Vec3 aim = Vec3.ZERO;
    private int targetId;
    private Item tool = Items.AIR;
    private List<BlockPos> trunk = List.of();
    private @Nullable BlastStand blastStand;

    private TelekinesisShowcase(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int floor) {
        this.context = context;
        this.server = server;
        this.floor = floor;
        this.target = new BlockPos(8, floor, 8);
        this.tickSpeed =
                server.computeOnServer(
                        minecraftServer ->
                                minecraftServer.getGameRules().get(GameRules.RANDOM_TICK_SPEED));
    }

    public static void film(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final int floor =
                server.computeOnServer(
                        minecraftServer -> {
                            prepareWorld(minecraftServer);
                            return minecraftServer
                                    .overworld()
                                    .getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8);
                        });
        context.runOnClient(
                client -> {
                    // film-setting: a section that was just built must not fade in on film
                    client.options.chunkSectionFadeInTime().set(0.0D);
                    // film-setting: no section may blink out when the player moves
                    client.smartCull = false;
                });
        final boolean enabled =
                server.computeOnServer(_ -> TelekinesisConfigManager.config().enabled());
        server.runOnServer(_ -> TelekinesisConfigManager.setEnabled(true));
        try {
            new TelekinesisShowcase(context, server, floor).film();
        } finally {
            server.runOnServer(_ -> TelekinesisConfigManager.setEnabled(enabled));
        }
    }

    private static void prepareWorld(final MinecraftServer server) {
        // film-setting: the whole film has one time of day and clear weather
        command(server, "gamerule advance_time false");
        // film-setting: the whole film has one time of day and clear weather
        command(server, "gamerule advance_weather false");
        command(server, "gamerule spawn_mobs false");
        // film-setting: the whole film has one time of day and clear weather
        command(server, "time set noon");
        // film-setting: the whole film has one time of day and clear weather
        command(server, "weather clear");
        final ServerPlayer player = player(server);
        server.getPlayerList().op(new NameAndId(player.getUUID(), player.getScoreboardName()));
    }

    private void film() {
        this.context.waitTicks(VIGNETTE_FADE_TICKS);
        for (Pair pair : this.pairs()) {
            this.stage(pair, pair.id() + ".off", pair.off(), "disable", false, pair.playOff());
            this.stage(pair, pair.id() + ".on", pair.on(), "enable", true, pair.playOn());
        }
        final Pair full =
                new Pair(
                        "full-inventory",
                        "Mining with a full inventory",
                        "Vanilla behavior (the diamond stays at the ore)",
                        "The diamond drops at your feet",
                        player -> {
                            this.placeOreInFloor(player);
                            for (int slot = 1; slot < Inventory.INVENTORY_SIZE; slot++) {
                                player.getInventory()
                                        .setItem(
                                                slot,
                                                new ItemStack(
                                                        Items.COBBLESTONE,
                                                        Items.COBBLESTONE
                                                                .getDefaultMaxStackSize()));
                            }
                        },
                        List.of(Drop.withFortune(Items.DIAMOND)),
                        this::mineAndLeaveAtTheOre,
                        this::mineAndDropAtYourFeet);
        this.stage(full, full.id() + ".off", full.off(), "disable", false, full.playOff());
        this.stage(full, full.id() + ".on", full.on(), "enable", false, full.playOn());
        final Pair everyone =
                new Pair(
                        "server",
                        "The switch for the whole server",
                        "Off for everyone: the diamonds drop at the ore",
                        "On for everyone: the diamonds go straight to you",
                        this::placeOre,
                        List.of(Drop.withFortune(Items.DIAMOND)),
                        this::mineTarget,
                        this::mineTarget);
        this.stage(
                everyone,
                "server.off",
                everyone.off(),
                "config enabled disable",
                false,
                everyone.playOff());
        this.stage(
                everyone,
                "server.on",
                everyone.on(),
                "config enabled enable",
                true,
                everyone.playOn());
    }

    private List<Pair> pairs() {
        return List.of(
                new Pair(
                        "mining",
                        "Mining a block",
                        "Vanilla behavior (the diamonds drop at the ore)",
                        "The diamonds and the XP go straight to you",
                        this::placeOre,
                        List.of(Drop.withFortune(Items.DIAMOND)),
                        this::mineTarget,
                        () -> {
                            this.mineTarget();
                            this.expectExperience();
                        }),
                new Pair(
                        "chest",
                        "Breaking a chest",
                        "Vanilla behavior (everything drops on the floor)",
                        "The chest and its stacks go straight to you",
                        this::placeChest,
                        List.of(
                                Drop.exactly(Items.CHEST, 1),
                                Drop.exactly(Items.DIAMOND, 3),
                                Drop.exactly(Items.EMERALD, 12),
                                Drop.exactly(Items.IRON_INGOT, 16)),
                        this::mineTarget,
                        this::mineTarget),
                new Pair(
                        "tree",
                        "Felling a tree",
                        "Vanilla behavior (logs and leaf drops fall)",
                        "Logs, then the leaf drops, go straight to you",
                        this::growTree,
                        List.of(),
                        this::fellTreeAndLookAtTheDrops,
                        this::fellTreeAndOpenInventory),
                new Pair(
                        "mob",
                        "Killing a mob",
                        "Vanilla behavior (its loot drops on the floor)",
                        "Its loot, sword and XP go straight to you",
                        this::spawnHusk,
                        List.of(Drop.exactly(Items.IRON_SWORD, 1)),
                        this::punchTarget,
                        () -> {
                            this.punchTarget();
                            this.expectExperience();
                        }),
                new Pair(
                        "item-frame",
                        "Breaking an item frame",
                        "Vanilla behavior (diamond and frame drop)",
                        "The diamond, then the frame, go straight to you",
                        this::hangFrame,
                        List.of(Drop.exactly(Items.DIAMOND, 1), Drop.exactly(Items.ITEM_FRAME, 1)),
                        this::doubleClick,
                        this::doubleClick),
                new Pair(
                        "painting",
                        "Breaking a painting",
                        "Vanilla behavior (it drops on the floor)",
                        "The painting goes straight to you",
                        this::hangPainting,
                        List.of(Drop.exactly(Items.PAINTING, 1)),
                        this::punchTarget,
                        this::punchTarget),
                new Pair(
                        "armour-stand",
                        "Breaking an armour stand",
                        "Vanilla behavior (the stand and its armour drop)",
                        "The stand and its armour go straight to you",
                        this::placeArmourStand,
                        List.of(
                                Drop.exactly(Items.ARMOR_STAND, 1),
                                Drop.exactly(Items.IRON_HELMET, 1),
                                Drop.exactly(Items.IRON_CHESTPLATE, 1)),
                        this::doubleClick,
                        this::doubleClick),
                new Pair(
                        "cushion",
                        "Breaking a cushion",
                        "Vanilla behavior (it drops on the floor)",
                        "The cushion goes straight to you",
                        this::placeCushion,
                        List.of(Drop.exactly(Items.CUSHION.pick(DyeColor.LIGHT_BLUE), 1)),
                        this::punchTarget,
                        this::punchTarget),
                new Pair(
                        "chest-boat",
                        "Breaking a chest boat",
                        "Vanilla behavior (boat and emeralds drop)",
                        "The boat and its emeralds go straight to you",
                        player -> this.placeVehicle(player, EntityTypes.OAK_CHEST_BOAT),
                        List.of(
                                Drop.exactly(Items.OAK_CHEST_BOAT, 1),
                                Drop.exactly(Items.EMERALD, 3)),
                        this::punchTarget,
                        this::punchTarget),
                new Pair(
                        "chest-minecart",
                        "Breaking a chest minecart",
                        "Vanilla behavior (cart and emeralds drop)",
                        "The cart and its emeralds go straight to you",
                        player -> this.placeVehicle(player, EntityTypes.CHEST_MINECART),
                        List.of(
                                Drop.exactly(Items.CHEST_MINECART, 1),
                                Drop.exactly(Items.EMERALD, 3)),
                        this::punchTarget,
                        this::punchTarget),
                new Pair(
                        "tnt",
                        "TNT you lit",
                        "Vanilla behavior (the emeralds in the chest scatter)",
                        "The emeralds in the chest go straight to you",
                        this::placeTnt,
                        List.of(
                                Drop.scattered(Items.CHEST, 1),
                                Drop.scattered(
                                        Items.EMERALD,
                                        EMERALD_STACKS * Items.EMERALD.getDefaultMaxStackSize())),
                        this::lightTnt,
                        this::lightTnt),
                new Pair(
                        "respawn-anchor",
                        "A respawn anchor you set off",
                        "Vanilla behavior (the emeralds in the chest scatter)",
                        "The emeralds in the chest go straight to you",
                        this::placeAnchor,
                        List.of(
                                Drop.scattered(
                                        Items.EMERALD,
                                        EMERALD_STACKS * Items.EMERALD.getDefaultMaxStackSize())),
                        this::setOffAnchor,
                        this::setOffAnchor));
    }

    private void stage(
            final Pair pair,
            final String name,
            final String subtitle,
            final String switched,
            final boolean toPlayer,
            final Runnable play) {
        final Arrival arrival =
                this.server.computeOnServer(
                        minecraftServer -> this.arrive(player(minecraftServer), pair));
        this.context.waitFor(
                client ->
                        client.player.position().distanceTo(arrival.position()) < ARRIVED
                                && ItemStack.isSameItem(
                                        client.player.getMainHandItem(), arrival.tool())
                                && client.player.totalExperience == 0,
                LOAD_TIMEOUT_TICKS);
        this.context.waitTicks(TOOL_NAME_TICKS);
        this.drawWholeView();
        // The last scene's smoke can outlive the cut.
        this.context.runOnClient(client -> client.particleEngine.clearParticles());
        ClientGameTestPlayerActions.lookAt(this.context, this.aim);
        ClientGameTestCommands.clearChat(this.context);

        final String id = "telekinesis." + name;
        ClientGameTestStages.markStage(id);
        if (name.endsWith(".off")) {
            ClientGameTestStages.allowNewStart(this.context, EACH_FEATURE_HAS_ITS_OWN_VIEW);
        }
        ClientGameTestRecorder.showStep(this.context, id, pair.title(), subtitle);
        final String line = "telekinesis " + switched;
        this.type(line);
        final List<String> answers = ClientGameTestCommands.chatLines(this.context);
        final String expected = switched.endsWith("enable") ? "is now On" : "is now Off";
        check(
                answers.stream().anyMatch(answer -> answer.contains(expected)),
                "/" + line + " must succeed, but answered " + answers);

        play.run();
        final List<Drop> drops = pair.drops();
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> this.reached(player(minecraftServer), drops, toPlayer),
                ACTION_TIMEOUT_TICKS,
                id
                        + ": the drops "
                        + drops
                        + (toPlayer ? " reach the player" : " stay in the world"));
        ClientGameTestStages.endStage(this.context, id);
        if (!toPlayer) {
            ClientGameTestWaits.waitForServer(
                    this.context,
                    this.server,
                    minecraftServer ->
                            this.dropped(player(minecraftServer)).stream()
                                    .allMatch(TelekinesisShowcase::liesStill),
                    ACTION_TIMEOUT_TICKS,
                    id + ": the drops lie still");
        }
        this.server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    if (!toPlayer) {
                        // The fire of a blast goes on burning what it scattered.
                        final boolean scattered = drops.stream().anyMatch(Drop::scattered);
                        check(
                                scattered || this.reached(player, drops, false),
                                id + ": the drops must lie there to the end of the scene");
                        this.checkDropsInPicture(player, id, scattered);
                    }
                    if (this.blastStand != null) {
                        this.blastStand.requireUnharmed(player);
                        // The fire of the respawn anchor burns what it scattered, the TNT has none.
                        check(
                                toPlayer
                                        || this.visibleStacks(player, Items.EMERALD)
                                                >= LEAST_VISIBLE_STACKS,
                                id + ": the player must see the emeralds that lie around");
                    }
                });
        if (this.context.computeOnClient(client -> client.gui.screen() != null)) {
            this.context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        }
    }

    private void checkDropsInPicture(
            final ServerPlayer player, final String id, final boolean scattered) {
        final AABB pickup =
                player.getBoundingBox().inflate(PICKUP_REACH.x, PICKUP_REACH.y, PICKUP_REACH.z);
        final Inventory inventory = player.getInventory();
        final boolean hasRoom = inventory.getFreeSlot() >= 0;
        if (hasRoom) {
            check(
                    inventory.getItem(0).getItem() == this.tool,
                    id + ": the player picked up " + inventory.getItem(0));
            for (int slot = 1; slot < Inventory.INVENTORY_SIZE; slot++) {
                final ItemStack picked = inventory.getItem(slot);
                check(
                        picked.isEmpty() || isLeafDrop(picked),
                        id + ": the player picked up " + picked);
            }
        }
        for (final ItemEntity drop : this.dropped(player)) {
            if (isLeafDrop(drop.getItem())) {
                continue;
            }
            final String what = id + ": " + drop.getItem() + " at " + drop.position();
            final double gap = Math.sqrt(pickup.distanceToSqr(drop.getBoundingBox()));
            Telekinesis.LOGGER.info("{} is {} blocks out of pickup range", what, gap);
            // With the mod, what doesn't fit is dropped at the player's feet.
            check(gap > 0.0D || id.endsWith(".on"), what + " is in pickup range");
            check(
                    scattered || isInPicture(player, drop.getBoundingBox().getCenter()),
                    what + " is not in view");
        }
    }

    /** The crown reaches almost to the player, so its drops may land at the player's feet. */
    private static boolean isLeafDrop(final ItemStack stack) {
        return LEAF_DROPS.stream().anyMatch(stack::is);
    }

    /** How many drops of this item the player sees, in the picture and not behind a block. */
    private long visibleStacks(final ServerPlayer player, final Item item) {
        return this.dropped(player, item).stream()
                .map(drop -> drop.getBoundingBox().getCenter())
                .filter(
                        middle ->
                                isInPicture(player, middle)
                                        && player.level()
                                                        .clip(
                                                                new ClipContext(
                                                                        player.getEyePosition(),
                                                                        middle,
                                                                        ClipContext.Block.COLLIDER,
                                                                        ClipContext.Fluid.NONE,
                                                                        player))
                                                        .getType()
                                                == HitResult.Type.MISS)
                .count();
    }

    private static boolean liesStill(final ItemEntity drop) {
        return drop.onGround() && drop.getDeltaMovement().horizontalDistance() < ARRIVED;
    }

    private static boolean isInPicture(final ServerPlayer player, final Vec3 point) {
        final Vec3 towards = point.subtract(player.getEyePosition());
        final Vec3 ahead = player.getLookAngle();
        final Vec3 up = player.getUpVector(1.0F);
        final double half = HALF_PICTURE * towards.dot(ahead);
        final double height = towards.dot(up);
        return half > 0.0D
                && Math.abs(towards.dot(ahead.cross(up))) < half * PICTURE_ASPECT
                && height < half
                && height > -half * ABOVE_BARS;
    }

    private void drawWholeView() {
        ClientGameTestWaits.waitForWholeView(this.context, RENDER_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            this.context.runOnClient(
                    client -> {
                        client.player.setYRot(side.toYRot());
                        client.player.setXRot(LOOK_AROUND_PITCH);
                    });
            this.context.waitTick();
            ClientGameTestWaits.waitForRenderSettled(
                    this.context, RENDER_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        }
    }

    private void type(final String line) {
        ClientGameTestStages.hold(
                () -> {
                    ClientGameTestCommands.typeCommand(this.context, line, TYPE_VISIBLE_TICKS);
                    this.context.waitTicks(COMMAND_SETTLE_TICKS);
                });
    }

    private boolean reached(
            final ServerPlayer player, final List<Drop> drops, final boolean toPlayer) {
        if (toPlayer) {
            return this.dropped(player).isEmpty()
                    && drops.stream()
                            .allMatch(
                                    drop ->
                                            drop.allows(
                                                    player.getInventory().countItem(drop.item())));
        }
        return drops.stream()
                .allMatch(
                        drop -> {
                            final int inWorld =
                                    this.dropped(player, drop.item()).stream()
                                            .mapToInt(entity -> entity.getItem().getCount())
                                            .sum();
                            return player.getInventory().countItem(drop.item()) == 0
                                    && (drop.scattered()
                                            ? inWorld > 0
                                                    && inWorld <= drop.most()
                                                    && (drop.most() < LEAST_VISIBLE_STACKS
                                                            || this.visibleStacks(
                                                                            player, drop.item())
                                                                    >= LEAST_VISIBLE_STACKS)
                                            : drop.allows(inWorld));
                        });
    }

    private List<ItemEntity> dropped(final ServerPlayer player) {
        return player.level().getEntitiesOfClass(ItemEntity.class, this.site());
    }

    private List<ItemEntity> dropped(final ServerPlayer player, final Item item) {
        return player.level()
                .getEntitiesOfClass(
                        ItemEntity.class, this.site(), entity -> entity.getItem().is(item));
    }

    private AABB site() {
        return new AABB(
                0, this.floor - SITE_DEPTH, 0, SITE_SIZE, this.floor + SITE_HEIGHT, SITE_SIZE);
    }

    /** Clears the site, builds the scene and puts the player in front of it, off camera. */
    private Arrival arrive(final ServerPlayer player, final Pair pair) {
        final ServerLevel level = player.level();
        level.getEntitiesOfClass(
                        Entity.class,
                        this.site().inflate(8.0D),
                        entity -> !(entity instanceof Player))
                .forEach(Entity::discard);
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        0,
                        this.floor - SITE_DEPTH,
                        0,
                        SITE_SIZE - 1,
                        this.floor + SITE_HEIGHT,
                        SITE_SIZE - 1)) {
            level.setBlock(
                    pos,
                    (pos.getY() >= this.floor
                                    ? Blocks.AIR
                                    : pos.getY() == this.floor - 1
                                            ? Blocks.GRASS_BLOCK
                                            : Blocks.DIRT)
                            .defaultBlockState(),
                    Block.UPDATE_CLIENTS);
        }
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        -SITE_SIZE,
                        this.floor - SITE_DEPTH,
                        -SITE_SIZE,
                        SITE_SIZE * 2,
                        this.floor + SITE_DEPTH,
                        SITE_SIZE * 2)) {
            if (level.getBlockState(pos).is(Blocks.FIRE)) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
        command(level.getServer(), "gamerule random_tick_speed " + this.tickSpeed);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
        player.totalExperience = 0;
        player.getInventory().setSelectedSlot(0);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(FoodConstants.MAX_FOOD);
        player.getFoodData().setSaturation(FoodConstants.START_SATURATION);
        player.removeAllEffects();
        player.clearFire();
        player.teleportTo(level, CENTRE_X, this.floor, STAND_Z, Set.of(), NORTH, 0.0F, true);
        player.setDeltaMovement(Vec3.ZERO);
        this.aim = Vec3.atCenterOf(this.target);
        this.blastStand = null;
        pair.build().accept(player);
        this.tool = player.getMainHandItem().getItem();
        return new Arrival(player.position(), player.getMainHandItem().copy());
    }

    private void placeOre(final ServerPlayer player) {
        this.placeOre(player, this.target);
    }

    private void placeOre(final ServerPlayer player, final BlockPos ore) {
        player.level().setBlockAndUpdate(ore, Blocks.DIAMOND_ORE.defaultBlockState());
        hold(player, enchanted(player, Items.DIAMOND_PICKAXE, Enchantments.FORTUNE));
    }

    private void placeOreInFloor(final ServerPlayer player) {
        this.aim = new Vec3(CENTRE_X, this.floor, ORE_IN_FLOOR_AIM_Z);
        this.placeOre(player, this.oreInFloor());
    }

    private BlockPos oreInFloor() {
        return BlockPos.containing(CENTRE_X, this.floor - 1.0D, ORE_IN_FLOOR_AIM_Z);
    }

    private void placeChest(final ServerPlayer player) {
        fillChest(
                player.level(),
                this.target,
                new ItemStack(Items.DIAMOND, 3),
                new ItemStack(Items.EMERALD, 12),
                new ItemStack(Items.IRON_INGOT, 16));
        this.aim = new Vec3(CENTRE_X, this.floor + 0.2D, this.target.getZ() + 0.9D);
        hold(player, new ItemStack(Items.DIAMOND_AXE));
    }

    private static void fillChest(
            final ServerLevel level, final BlockPos pos, final ItemStack... stacks) {
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        final ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos);
        check(chest != null, "Expected a chest at " + pos);
        for (int slot = 0; slot < stacks.length; slot++) {
            chest.setItem(slot, stacks[slot]);
        }
    }

    private static ItemStack[] emeralds() {
        final ItemStack[] stacks = new ItemStack[EMERALD_STACKS];
        for (int stack = 0; stack < stacks.length; stack++) {
            stacks[stack] = new ItemStack(Items.EMERALD, Items.EMERALD.getDefaultMaxStackSize());
        }
        return stacks;
    }

    private void growTree(final ServerPlayer player) {
        final ServerLevel level = player.level();
        check(
                level.registryAccess()
                        .lookupOrThrow(Registries.FEATURE)
                        .getOrThrow(TreeFeatures.OAK)
                        .value()
                        .place(
                                level,
                                level.getChunkSource().getGenerator(),
                                RandomSource.create(OAK_SEED),
                                this.target),
                "The oak must grow");
        this.trunk =
                Stream.iterate(this.target, BlockPos::above)
                        .takeWhile(log -> level.getBlockState(log).is(Blocks.OAK_LOG))
                        .toList();
        player.teleportTo(CENTRE_X, this.floor, TREE_STAND_Z);
        hold(player, new ItemStack(Items.DIAMOND_AXE));
    }

    private void spawnHusk(final ServerPlayer player) {
        final Husk husk = this.spawn(player, EntityTypes.HUSK, ENTITY_Z, 0.9D);
        husk.setNoAi(true);
        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        husk.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        husk.setHealth(1.0F);
        hold(player, new ItemStack(Items.DIAMOND_SWORD));
    }

    private void hangFrame(final ServerPlayer player) {
        final ItemFrame frame =
                new ItemFrame(player.level(), this.wall(player.level()), Direction.SOUTH);
        frame.setItem(new ItemStack(Items.DIAMOND));
        this.hang(player, frame);
    }

    private void hangPainting(final ServerPlayer player) {
        final ServerLevel level = player.level();
        this.hang(
                player,
                new Painting(
                        level,
                        this.wall(level),
                        Direction.SOUTH,
                        level.registryAccess()
                                .lookupOrThrow(Registries.PAINTING_VARIANT)
                                .getOrThrow(PaintingVariants.KEBAB)));
    }

    /** Builds a wall behind the target and returns the lowest place in front of it. */
    private BlockPos wall(final ServerLevel level) {
        final BlockPos middle = this.target.above();
        for (BlockPos pos :
                BlockPos.betweenClosed(middle.offset(-1, -1, 0), middle.offset(1, 1, 0))) {
            level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        }
        return this.target.south();
    }

    private void hang(final ServerPlayer player, final Entity hanging) {
        check(player.level().addFreshEntity(hanging), "The picture must hang");
        this.targetId = hanging.getId();
        this.aim = new Vec3(CENTRE_X, this.floor + 0.5D, this.target.getZ() + 1.03D);
        player.teleportTo(CENTRE_X, this.floor, HANGING_STAND_Z);
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private void placeArmourStand(final ServerPlayer player) {
        final ArmorStand stand = this.spawn(player, EntityTypes.ARMOR_STAND, ENTITY_Z, 0.9D);
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private void placeCushion(final ServerPlayer player) {
        this.spawn(player, EntityTypes.CUSHION, CUSHION_Z, 0.25D).setColor(DyeColor.LIGHT_BLUE);
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private <T extends Entity & Container> void placeVehicle(
            final ServerPlayer player, final EntityType<T> type) {
        this.spawn(player, type, ENTITY_Z, 0.3D).setItem(0, new ItemStack(Items.EMERALD, 3));
        hold(player, new ItemStack(Items.DIAMOND_SWORD));
    }

    private <T extends Entity> T spawn(
            final ServerPlayer player,
            final EntityType<T> type,
            final double z,
            final double aimHeight) {
        final T entity = type.create(player.level(), EntitySpawnReason.COMMAND);
        check(entity != null, "Could not create " + type);
        final Vec3 at = new Vec3(CENTRE_X, this.floor, z);
        entity.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        entity.setYHeadRot(0.0F);
        entity.setYBodyRot(0.0F);
        check(player.level().addFreshEntity(entity), "Could not spawn " + type);
        this.targetId = entity.getId();
        this.aim = at.add(0.0D, aimHeight, 0.0D);
        return entity;
    }

    private void placeTnt(final ServerPlayer player) {
        layBlastGround(player.level(), this.target);
        player.level().setBlockAndUpdate(this.target, Blocks.TNT.defaultBlockState());
        fillChest(player.level(), blastChest(this.target), emeralds());
        player.teleportTo(CENTRE_X, this.floor, TNT_STAND_Z);
        this.aim = new Vec3(CENTRE_X, this.floor + 0.9D, this.target.getZ() + 1.0D);
        this.blastStand =
                BlastStand.behind(player, this.target.south(2), Vec3.atBottomCenterOf(this.target));
        wearBlastArmour(player);
        hold(player, new ItemStack(Items.FLINT_AND_STEEL));
    }

    /** One empty block apart, as the block that covers the player is. */
    private static BlockPos blastChest(final BlockPos blast) {
        return blast.east(2);
    }

    /** Ground that no blast breaks, or its dirt would fly into pickup range. */
    private static void layBlastGround(final ServerLevel level, final BlockPos blast) {
        for (final BlockPos ground :
                BlockPos.betweenClosed(blast.offset(-6, -1, -4), blast.offset(6, -1, 7))) {
            level.setBlockAndUpdate(ground, Blocks.OBSIDIAN.defaultBlockState());
        }
    }

    private void placeAnchor(final ServerPlayer player) {
        final BlockPos anchor = this.target.north(2);
        player.level()
                .setBlockAndUpdate(
                        anchor,
                        Blocks.RESPAWN_ANCHOR
                                .defaultBlockState()
                                .setValue(RespawnAnchorBlock.CHARGE, 4));
        // The chests keep the fire of the blast off the player.
        layBlastGround(player.level(), anchor);
        for (int x = -2; x <= 2; x++) {
            player.level()
                    .setBlockAndUpdate(
                            this.target.offset(x, 0, 1), Blocks.ENDER_CHEST.defaultBlockState());
        }
        fillChest(player.level(), blastChest(anchor), emeralds());
        player.teleportTo(CENTRE_X, this.floor, ANCHOR_STAND_Z);
        this.aim = Vec3.atCenterOf(anchor).add(0.0D, 0.4D, 0.0D);
        wearBlastArmour(player);
    }

    /** The armour bar shows why the player lives through the blast. */
    private static void wearBlastArmour(final ServerPlayer player) {
        for (final Map.Entry<EquipmentSlot, Item> piece :
                Map.of(
                                EquipmentSlot.HEAD, Items.DIAMOND_HELMET,
                                EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE,
                                EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS,
                                EquipmentSlot.FEET, Items.DIAMOND_BOOTS)
                        .entrySet()) {
            player.setItemSlot(
                    piece.getKey(),
                    enchanted(player, piece.getValue(), Enchantments.BLAST_PROTECTION));
        }
    }

    private void mineTarget() {
        ClientGameTestPlayerActions.mine(this.context, this.target);
    }

    private void expectExperience() {
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> player(minecraftServer).totalExperience > 0,
                ACTION_TIMEOUT_TICKS,
                "the experience goes to the player");
    }

    private void mineAndLeaveAtTheOre() {
        ClientGameTestPlayerActions.mine(this.context, this.oreInFloor());
        final Vec3 ore = Vec3.atCenterOf(this.oreInFloor());
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final List<ItemEntity> diamonds = this.dropped(player, Items.DIAMOND);
                    return !diamonds.isEmpty()
                            && diamonds.stream()
                                    .allMatch(
                                            item ->
                                                    item.position().distanceTo(ore)
                                                            < item.distanceTo(player));
                },
                ACTION_TIMEOUT_TICKS,
                "without the mod the diamonds stay at the ore");
    }

    private void mineAndDropAtYourFeet() {
        ClientGameTestPlayerActions.mine(this.context, this.oreInFloor());
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final List<ItemEntity> items = this.dropped(player);
                    return !items.isEmpty()
                            && items.stream()
                                    .allMatch(
                                            item ->
                                                    item.getItem().is(Items.DIAMOND)
                                                            && item.distanceTo(player)
                                                                    < AT_YOUR_FEET);
                },
                ACTION_TIMEOUT_TICKS,
                "a diamond that does not fit lands at the player's feet");
    }

    private void fellTreeAndLookAtTheDrops() {
        this.fellTree();
        ClientGameTestStages.allowClosingTurn(
                this.context,
                "the logs and leaf drops on the ground",
                "they fall from a tree that is higher than the picture");
        ClientGameTestPlayerActions.turnPitch(this.context, FALLEN_TREE_PITCH, TREE_TURN_TICKS);
    }

    private void fellTreeAndOpenInventory() {
        this.fellTree();
        this.context.getInput().pressKey(options -> options.keyInventory);
        this.context.waitForScreen(InventoryScreen.class);
    }

    private void fellTree() {
        ClientGameTestStages.allowTurn(
                this.context, "The view goes up the trunk with the axe, and down to what fell");
        this.fellTrunk();
        this.type("gamerule random_tick_speed " + LEAF_DECAY_TICK_SPEED);
        // The last leaves go at random, some of them out of view.
        ClientGameTestStages.hold(
                () ->
                        ClientGameTestWaits.waitForServer(
                                this.context,
                                this.server,
                                minecraftServer -> {
                                    final ServerPlayer player = player(minecraftServer);
                                    return player.level()
                                                    .getBlockStates(this.site())
                                                    .noneMatch(state -> state.is(Blocks.OAK_LEAVES))
                                            && this.dropped(player).stream()
                                                    .allMatch(Entity::onGround);
                                },
                                ACTION_TIMEOUT_TICKS,
                                "the leaves decay, and what they drop lies on the ground"));
        this.server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final boolean delivered = TelekinesisPlayerSettings.isEffective(player);
                    check(
                            this.countTreeDrop(player, Items.OAK_LOG, delivered)
                                    == this.trunk.size(),
                            "Every log goes where the caption says");
                    check(
                            LEAF_DROPS.stream()
                                            .mapToInt(
                                                    item ->
                                                            this.countTreeDrop(
                                                                    player, item, delivered))
                                            .sum()
                                    > 0,
                            "At least one leaf drop goes where the caption says, but on the ground lie "
                                    + this.dropped(player));
                });
    }

    private int countTreeDrop(
            final ServerPlayer player, final Item item, final boolean inInventory) {
        return inInventory
                ? player.getInventory().countItem(item)
                : this.dropped(player, item).stream()
                        .mapToInt(drop -> drop.getItem().getCount())
                        .sum();
    }

    /** Holds the attack key through the whole trunk, as a player does. */
    private void fellTrunk() {
        ClientGameTestPlayerActions.requireLookingAtBlock(this.context, this.trunk.getFirst());
        this.context.getInput().holdKey(options -> options.keyAttack);
        try {
            for (int index = 0; index < this.trunk.size(); index++) {
                final BlockPos log = this.trunk.get(index);
                // From the first leaves up, only a log's underside is free.
                if (log.equals(this.trunk.getLast())) {
                    this.aimAtLog(log, new Vec3(CENTRE_X, log.getY(), TOP_LOG_AIM_Z));
                } else {
                    this.aimAtLog(
                            log,
                            index < BARE_LOGS ? Vec3.atCenterOf(log) : Vec3.atBottomCenterOf(log));
                }
                this.context.waitFor(
                        client -> client.level.getBlockState(log).isAir(), ACTION_TIMEOUT_TICKS);
                final List<BlockPos> later = this.trunk.subList(index + 1, this.trunk.size());
                check(
                        this.context.computeOnClient(
                                client ->
                                        later.stream()
                                                .noneMatch(
                                                        next ->
                                                                client.level
                                                                        .getBlockState(next)
                                                                        .isAir())),
                        "The axe broke a log before the crosshair was brought to it");
            }
        } finally {
            this.context.getInput().releaseKey(options -> options.keyAttack);
        }
    }

    /** The held axe goes through the leaves in front of a log, and may break it during the turn. */
    private void aimAtLog(final BlockPos log, final Vec3 point) {
        ClientGameTestPlayerActions.lookAt(this.context, point);
        check(
                this.context.computeOnClient(
                        client ->
                                client.level.getBlockState(log).isAir()
                                        || client.hitResult instanceof BlockHitResult hit
                                                && (hit.getBlockPos().equals(log)
                                                        || client.level
                                                                .getBlockState(hit.getBlockPos())
                                                                .is(Blocks.OAK_LEAVES))),
                "The crosshair must be on the log at " + log + " or on leaves in front of it");
    }

    /** Punches the target until it is gone, one press per attack cooldown. */
    private void punchTarget() {
        for (int punch = 0; punch < MAX_PUNCHES; punch++) {
            this.context.waitFor(
                    client -> client.player.getAttackStrengthScale(0.0F) >= 1.0F,
                    ACTION_TIMEOUT_TICKS);
            ClientGameTestPlayerActions.attackEntity(this.context, this.targetId);
            this.context.waitTicks(PUNCH_TICKS);
            if (this.targetIsGone()) {
                return;
            }
        }
        throw new AssertionError("The target survived " + MAX_PUNCHES + " punches");
    }

    private boolean targetIsGone() {
        return this.server.computeOnServer(
                minecraftServer -> {
                    final Entity entity = minecraftServer.overworld().getEntity(this.targetId);
                    return entity == null || !entity.isAlive();
                });
    }

    /**
     * The second punch breaks an armour stand only within five ticks of the first
     * (ArmorStand.java:330), and a frame before its diamond can be picked up.
     */
    private void doubleClick() {
        for (int click = 0; click < 2; click++) {
            ClientGameTestPlayerActions.requireLookingAtEntity(this.context, this.targetId);
            this.context.getInput().pressKey(options -> options.keyAttack);
            this.context.waitTicks(CLICK_TICKS - 1);
        }
        this.context.waitTicks(PUNCH_TICKS);
        check(this.targetIsGone(), "Two clicks must break the target");
    }

    private void lightTnt() {
        ClientGameTestPlayerActions.useOnBlock(this.context, this.target);
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer ->
                        !minecraftServer
                                .overworld()
                                .getEntitiesOfClass(PrimedTnt.class, this.site())
                                .isEmpty(),
                ACTION_TIMEOUT_TICKS,
                "the flint and steel primes the TNT");
        this.waitUntilDestroyed(blastChest(this.target));
        this.server.runOnServer(
                minecraftServer ->
                        check(
                                minecraftServer
                                        .overworld()
                                        .getEntitiesOfClass(PrimedTnt.class, this.site())
                                        .isEmpty(),
                                "No TNT may be left"));
    }

    private void setOffAnchor() {
        final BlockPos anchor = this.target.north(2);
        ClientGameTestPlayerActions.useOnBlock(this.context, anchor);
        this.waitUntilDestroyed(blastChest(anchor));
    }

    private void waitUntilDestroyed(final BlockPos chest) {
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer ->
                        !minecraftServer.overworld().getBlockState(chest).is(Blocks.CHEST),
                ACTION_TIMEOUT_TICKS,
                "the blast destroys the chest");
    }

    private static void hold(final ServerPlayer player, final ItemStack tool) {
        player.getInventory().setItem(0, tool);
    }

    private static ItemStack enchanted(
            final ServerPlayer player, final Item item, final ResourceKey<Enchantment> key) {
        final ItemStack stack = new ItemStack(item);
        final var enchantment =
                player.level()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(key);
        stack.enchant(enchantment, enchantment.value().getMaxLevel());
        return stack;
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void command(final MinecraftServer server, final String command) {
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack()
                                .withPermission(PermissionSet.ALL_PERMISSIONS)
                                .withSuppressedOutput(),
                        command);
    }

    private static void check(final boolean condition, final String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }

    /** A blast's fire may burn a part of what it scatters. */
    private record Drop(Item item, int least, int most, boolean scattered) {
        private static final int MOST_WITH_FORTUNE_III = 4;

        private static Drop exactly(final Item item, final int count) {
            return new Drop(item, count, count, false);
        }

        private static Drop withFortune(final Item item) {
            return new Drop(item, 1, MOST_WITH_FORTUNE_III, false);
        }

        private static Drop scattered(final Item item, final int count) {
            return new Drop(item, count, count, true);
        }

        private boolean allows(final int count) {
            return count >= this.least && count <= this.most;
        }
    }

    private record Arrival(Vec3 position, ItemStack tool) {}

    private record Pair(
            String id,
            String title,
            String off,
            String on,
            Consumer<ServerPlayer> build,
            List<Drop> drops,
            Runnable playOff,
            Runnable playOn) {}
}

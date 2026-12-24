package io.github.brainage04.telekinesis;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.CameraType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariants;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The film of Telekinesis' showcase: one captioned stage per feature.
 *
 * <p>Every stage plays like a person: the player starts the stage already looking at the block or
 * entity it acts on, walks with the movement keys, mines and attacks with the held attack key and
 * uses with the use key, within vanilla reach. {@link ClientGameTestPlayerActions} keeps it that
 * way and fails the stage when the crosshair is not on the target or the target is out of reach.
 *
 * <p>Server-side calls only build the scene, spawn the stage's mobs, set game rules and place the
 * player between stages, before that stage is filmed. Each stage checks on the server that the
 * drops went where its caption says, so a take cannot show something its caption does not claim.
 */
@SuppressWarnings("UnstableApiUsage")
public final class TelekinesisShowcase {
    private static final int FLOOR_Y = 63;
    private static final int STAND_Y = FLOOR_Y + 1;
    private static final int STAGE_MIN_X = -110;
    private static final int STAGE_MAX_X = 278;
    private static final int STAGE_MIN_Z = -16;
    private static final int STAGE_MAX_Z = 8;

    private static final int MINING_X = -96;
    private static final int CHEST_X = -72;
    private static final int TREE_X = -48;
    private static final int MOB_X = -24;
    private static final int TNT_X = 0;
    private static final int ANCHOR_X = 24;
    private static final int FULL_X = 48;
    private static final int OFF_X = 72;
    private static final int CREDITED_X = 96;
    private static final int GOLEM_X = 120;
    private static final int FRAME_X = 144;
    private static final int STAND_X = 168;
    private static final int PAINTING_X = 192;
    private static final int BOAT_X = 216;
    private static final int CART_X = 240;
    private static final int CUSHION_X = 264;

    private static final double NEAR_Z = 4.5D;

    /** Far enough back that the golem reads as a figure in the scene, not a wall of pixels. */
    private static final double FAR_Z = 8.5D;

    /** Steps back far enough that both the chest's and the mob's scattered drops fit one frame. */
    private static final int BOTH_DROPS_STEP_BACK_TICKS = 15;

    /** Vanilla gives a new item 10 ticks before a player may pick it up; wait past that. */
    private static final int PICKUP_DELAY_TICKS = 30;

    /** Two blocks from the oak's trunk: close enough to break it from where the stage starts. */
    private static final double TREE_START_Z = 2.5D;

    /** How close the player stands to the TNT to light it: inside reach, back from the blast. */
    private static final double TNT_LIGHT_DISTANCE = 3.0D;

    /** How far the player steps back from the lit TNT, outside a power-4 blast's damage. */
    private static final double TNT_SAFE_DISTANCE = 7.0D;

    /**
     * Where the player stands to use the anchor and the Nether bed: the far edge of vanilla reach.
     */
    private static final double BLAST_STAND_Z = -1.0D;

    private static final int NETHER_FLOOR_Y = 200;
    private static final BlockPos NETHER_BED_FOOT = new BlockPos(0, NETHER_FLOOR_Y + 1, -6);

    /** The longest oak the tree stage can fell: its top log has to be inside vanilla reach. */
    private static final int MAX_TREE_LOGS = 7;

    /** The log after the bottom two: the player walks under the trunk as this one breaks. */
    private static final int LOG_BROKEN_WHILE_WALKING_IN = 2;

    /** Where the player stops walking in, under the trunk, in blocks along z. */
    private static final double TRUNK_STAND_Z = 0.8D;

    /** The most punches a breakable entity may take before the stage fails. */
    private static final int MAX_PUNCHES = 12;

    /** The shortest gap a painting or a frame needs: a one-block stone wall behind it. */
    private static final int WALL_Z = 1;

    private static final float NORTH = 180.0F;
    private static final int RENDER_DISTANCE = 12;
    private static final int NORMAL_FOV = 70;
    private static final int BLAST_FOV = 45;

    private static final int BLAST_PROTECTION_LEVEL = 4;
    private static final int CLICK_TICKS = SharedConstants.TICKS_PER_SECOND / 5;
    private static final int COMMAND_VISIBLE_TICKS = 8;
    private static final int COMMAND_RESULT_TICKS = 4;

    private static final int LEAF_DECAY_TICK_SPEED = 300;
    private static final int SETTLE_TICKS = 15;
    private static final int CAPTION_LEAD_TICKS = 6;
    private static final int HOLD_AFTER_END_TICKS = 6;
    private static final int STEP_BACK_TICKS = 7;

    private static final Map<String, String[]> CAPTIONS = loadCaptions();

    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int ACTION_TIMEOUT_TICKS = 200;

    /** Ticks a block may take to break before the stage fails. */
    private static final int BREAK_TIMEOUT_TICKS = 300;

    private static final long BEFORE_MILLIS = 400L;
    private static final long AFTER_MILLIS = 600L;

    /** The pause after the caption before the TNT stage's right click: about half a second in. */
    private static final long TNT_USE_DELAY_MILLIS = 400L;

    private TelekinesisShowcase() {}

    public static Properties serverProperties() {
        final Properties serverProperties = ClientGameTestServers.flatServerProperties();
        serverProperties.setProperty("view-distance", Integer.toString(RENDER_DISTANCE));
        return serverProperties;
    }

    /** Builds every stage's scene before the client joins, so none of it is filmed. */
    public static void buildWorld(final TestDedicatedServerContext server) {
        logged(connected -> connected.runOnServer(TelekinesisShowcase::buildStages)).accept(server);
    }

    public static void film(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        logged(connected -> filmStages(context, connected)).accept(server);
    }

    private static void filmStages(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final boolean previousTelekinesis =
                server.computeOnServer(
                        minecraftServer -> {
                            final boolean enabled = TelekinesisConfigManager.config().enabled();
                            TelekinesisConfigManager.setEnabled(true);
                            final ServerPlayer player = player(minecraftServer);
                            TelekinesisPlayerSettings.setEnabled(player, true);
                            minecraftServer
                                    .getPlayerList()
                                    .op(
                                            new NameAndId(
                                                    player.getUUID(), player.getScoreboardName()));
                            return enabled;
                        });
        context.runOnClient(
                client -> {
                    // film-setting: the stages are filmed out to the horizon
                    client.options.renderDistance().set(RENDER_DISTANCE);
                    // The server only sends chunks out to the render distance the client last told
                    // it.
                    client.options.broadcastOptions();
                    // film-setting: fewer particles keep the drops in view
                    client.options.particles().set(ParticleStatus.DECREASED);
                    // film-setting: a section that was just built must not fade in on film
                    client.options.chunkSectionFadeInTime().set(0.0D);
                    // film-setting: no section may blink out when the player moves
                    client.smartCull = false;
                    // film-setting: a new item's name must be gone before each stage
                    client.options.notificationDisplayTime().set(0.5D);
                    // film-setting: the film is in first person
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                });
        try {
            mining(context, server);
            chest(context, server);
            tree(context, server);
            mobKill(context, server);
            creditedKill(context, server);
            uncreditedKill(context, server);
            itemFrame(context, server);
            armourStand(context, server);
            painting(context, server);
            cushion(context, server);
            chestBoat(context, server);
            chestMinecart(context, server);
            tnt(context, server);
            respawnAnchor(context, server);
            fullInventory(context, server);
            turnedOff(context, server);
            netherBed(context, server);
        } finally {
            server.runOnServer(
                    minecraftServer -> TelekinesisConfigManager.setEnabled(previousTelekinesis));
            context.runOnClient(
                    client -> {
                        // film-setting: puts the first-person view back after the film
                        client.options.setCameraType(CameraType.FIRST_PERSON);
                        // film-setting: puts the normal view back after the film
                        client.options.fov().set(NORMAL_FOV);
                    });
        }
    }

    /**
     * Prints a failure before it leaves {@code step}: the harness stops the recording in a {@code
     * finally}, and when that fails too, its exception replaces this one.
     */
    private static Consumer<TestDedicatedServerContext> logged(
            final Consumer<TestDedicatedServerContext> step) {
        return server -> {
            try {
                step.accept(server);
            } catch (RuntimeException | Error failure) {
                Telekinesis.LOGGER.error("Telekinesis recording step failed", failure);
                throw failure;
            }
        };
    }

    private static void mining(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos ore = new BlockPos(MINING_X, STAND_Y, 2);
        prepare(
                context,
                server,
                MINING_X,
                NEAR_Z,
                NORMAL_FOV,
                Vec3.atCenterOf(ore),
                player -> {
                    player.level().setBlockAndUpdate(ore, Blocks.DIAMOND_ORE.defaultBlockState());
                    player.getInventory()
                            .setItem(0, pickaxe(player.level(), Enchantments.FORTUNE, 3));
                });
        final String id = "telekinesis.mining";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        mine(context, server, ore);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkAtLeast(player, Items.DIAMOND, 1);
                    check(player.totalExperience > 0, "The ore's experience must go to the miner");
                    checkNoItemsAt(player.level(), MINING_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void chest(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos chest = new BlockPos(CHEST_X, STAND_Y, 2);
        final List<ItemStack> contents =
                List.of(
                        new ItemStack(Items.DIAMOND, 3),
                        new ItemStack(Items.EMERALD, 12),
                        new ItemStack(Items.IRON_INGOT, 16),
                        new ItemStack(Items.GOLD_INGOT, 5),
                        new ItemStack(Items.GOLDEN_APPLE, 1));
        prepare(
                context,
                server,
                CHEST_X,
                NEAR_Z,
                NORMAL_FOV,
                Vec3.atCenterOf(chest),
                player -> {
                    final ServerLevel level = player.level();
                    level.setBlockAndUpdate(
                            chest,
                            Blocks.CHEST
                                    .defaultBlockState()
                                    .setValue(ChestBlock.FACING, Direction.SOUTH));
                    final ChestBlockEntity entity = (ChestBlockEntity) level.getBlockEntity(chest);
                    check(entity != null, "The chest stage needs its chest");
                    for (int slot = 0; slot < contents.size(); slot++) {
                        entity.setItem(slot * 3, contents.get(slot).copy());
                    }
                    player.getInventory().setItem(0, axe(level));
                });
        final String id = "telekinesis.chest";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        mine(context, server, chest);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.CHEST, 1);
                    for (ItemStack stack : contents) {
                        checkCount(player, stack.getItem(), stack.getCount());
                    }
                    checkNoItemsAt(player.level(), CHEST_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void tree(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final List<BlockPos> logs =
                server.computeOnServer(
                        minecraftServer -> {
                            final ServerLevel level = minecraftServer.overworld();
                            final List<BlockPos> found = new ArrayList<>();
                            final BlockPos.MutableBlockPos cursor =
                                    new BlockPos.MutableBlockPos(TREE_X, STAND_Y, 0);
                            while (level.getBlockState(cursor).is(Blocks.OAK_LOG)) {
                                found.add(cursor.immutable());
                                cursor.move(Direction.UP);
                            }
                            return List.copyOf(found);
                        });
        check(logs.size() >= 4, "The tree stage needs an oak of at least four logs, got " + logs);
        check(
                logs.size() <= MAX_TREE_LOGS,
                "The tree stage's oak must be at most "
                        + MAX_TREE_LOGS
                        + " logs tall so its top log is inside vanilla reach, got "
                        + logs.size()
                        + ": "
                        + logs);
        prepare(
                context,
                server,
                TREE_X,
                TREE_START_Z,
                NORMAL_FOV,
                Vec3.atCenterOf(logs.getFirst()),
                player -> player.getInventory().setItem(0, axe(player.level())));
        final String id = "telekinesis.tree";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        fellTree(context, logs);
        // Leaves take minutes to decay, so the player speeds it up on camera.
        type(context, "gamerule random_tick_speed " + LEAF_DECAY_TICK_SPEED);
        // No walk-out: stand where the trunk was and look straight up at the leaves coming down.
        ClientGameTestPlayerActions.lookStraightUp(context);
        final AABB canopy = new AABB(TREE_X - 4, STAND_Y, -4, TREE_X + 5, STAND_Y + 10, 5);
        context.waitFor(
                client ->
                        client.level
                                .getBlockStates(canopy)
                                .noneMatch(state -> state.is(Blocks.OAK_LEAVES)),
                BREAK_TIMEOUT_TICKS);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.OAK_LOG, logs.size());
                    check(
                            count(player, Items.OAK_SAPLING)
                                            + count(player, Items.STICK)
                                            + count(player, Items.APPLE)
                                    > 0,
                            "The decayed leaves must pay the feller at least one sapling, stick or"
                                    + " apple");
                    checkNoItemsAt(player.level(), TREE_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
        server.runOnServer(
                minecraftServer -> command(minecraftServer, "gamerule random_tick_speed 3"));
    }

    /**
     * Holds the attack key through the whole felling, as a player does: the crosshair moves to each
     * log in turn and the third breaks while the player walks in under the trunk, so the swing
     * never stops between logs. The guard checks the log under the crosshair before each break; the
     * whole trunk is asserted by the caller once the stage's action is over.
     */
    private static void fellTree(final ClientGameTestContext context, final List<BlockPos> logs) {
        ClientGameTestPlayerActions.requireLookingAtBlock(context, logs.getFirst());
        context.getInput().holdKey(options -> options.keyAttack);
        try {
            for (int index = 0; index < logs.size(); index++) {
                final BlockPos log = logs.get(index);
                if (index == LOG_BROKEN_WHILE_WALKING_IN) {
                    walkUnderTheTrunk(context, log);
                    continue;
                }
                ClientGameTestPlayerActions.lookAtBlock(context, log);
                ClientGameTestPlayerActions.requireLookingAtBlock(context, log);
                context.waitFor(
                        client -> client.level.getBlockState(log).isAir(), BREAK_TIMEOUT_TICKS);
            }
        } finally {
            context.getInput().releaseKey(options -> options.keyUp);
            context.getInput().releaseKey(options -> options.keyAttack);
        }
    }

    /**
     * Breaks the log that is overhead as the player steps into the trunk's gap: the forward key
     * goes down first, the crosshair follows the log up, and the key comes back up under the trunk.
     */
    private static void walkUnderTheTrunk(final ClientGameTestContext context, final BlockPos log) {
        context.getInput().holdKey(options -> options.keyUp);
        try {
            ClientGameTestPlayerActions.lookAtBlock(context, log);
            ClientGameTestPlayerActions.requireLookingAtBlock(context, log);
            context.waitFor(
                    client -> client.player.position().z() <= TRUNK_STAND_Z, ACTION_TIMEOUT_TICKS);
            context.waitFor(client -> client.level.getBlockState(log).isAir(), BREAK_TIMEOUT_TICKS);
        } finally {
            context.getInput().releaseKey(options -> options.keyUp);
        }
    }

    private static void mobKill(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final Vec3 huskAt = new Vec3(MOB_X + 0.5D, STAND_Y, 2.5D);
        final AtomicInteger huskId = new AtomicInteger();
        prepare(
                context,
                server,
                MOB_X,
                NEAR_Z,
                NORMAL_FOV,
                huskAt.add(0.0D, 1.1D, 0.0D),
                player -> {
                    final Husk husk = spawnHusk(player.level(), huskAt, Items.IRON_SWORD, 1.0F);
                    huskId.set(husk.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                });
        context.waitFor(
                client -> !client.level.getEntitiesOfClass(Husk.class, siteBox(MOB_X)).isEmpty(),
                LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.mob";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        ClientGameTestPlayerActions.attackEntity(context, huskId.get());
        context.waitFor(
                client ->
                        client.level.getEntitiesOfClass(Husk.class, siteBox(MOB_X)).stream()
                                .allMatch(husk -> husk.isDeadOrDying()),
                ACTION_TIMEOUT_TICKS);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.IRON_SWORD, 1);
                    check(
                            player.totalExperience > 0,
                            "The husk's experience must go to its killer");
                    checkNoItemsAt(player.level(), MOB_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    /**
     * The player's hit, then a death from lava: the game credits the player's hit for five seconds,
     * so the loot of a husk the lava finished still comes to the player who punched it.
     */
    private static void creditedKill(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos pool = new BlockPos(CREDITED_X, STAND_Y, 2);
        final Vec3 huskAt = new Vec3(CREDITED_X + 0.5D, STAND_Y, 2.5D);
        final AtomicInteger huskId = new AtomicInteger();
        prepare(
                context,
                server,
                CREDITED_X,
                NEAR_Z,
                NORMAL_FOV,
                huskAt.add(0.0D, 1.1D, 0.0D),
                player -> {
                    final ServerLevel level = player.level();
                    // A one-block lava basin the husk stands in, walled in stone so the lava stays
                    // put. Its health carries it past the punch; the lava finishes it.
                    level.setBlockAndUpdate(pool, Blocks.LAVA.defaultBlockState());
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        level.setBlockAndUpdate(
                                pool.relative(side), Blocks.STONE.defaultBlockState());
                    }
                    final Husk husk = spawnHusk(level, huskAt, Items.DIAMOND_SWORD, 44.0F);
                    huskId.set(husk.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                });
        context.waitFor(
                client ->
                        !client.level.getEntitiesOfClass(Husk.class, siteBox(CREDITED_X)).isEmpty(),
                LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.credited_kill";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        ClientGameTestPlayerActions.attackEntity(context, huskId.get());
        context.waitFor(
                client ->
                        client.level.getEntitiesOfClass(Husk.class, siteBox(CREDITED_X)).stream()
                                .allMatch(Husk::isDeadOrDying),
                BREAK_TIMEOUT_TICKS);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.DIAMOND_SWORD, 2);
                    check(
                            player.totalExperience > 0,
                            "A kill the game credits after the player's hit pays its experience");
                    checkNoItemsAt(player.level(), CREDITED_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    /**
     * The same death, but the game credits the iron golem that did it: the husk never had the
     * player's hit, so the loot stays where the game spawned it.
     */
    private static void uncreditedKill(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        // The husk stands in the foreground and the golem comes in from behind it, so the kill, the
        // dying husk and the sword it leaves on the ground all stay in view.
        final Vec3 huskAt = new Vec3(GOLEM_X - 1.0D, STAND_Y, 2.0D);
        final Vec3 golemAt = new Vec3(GOLEM_X + 2.0D, STAND_Y, 1.5D);
        prepare(
                context,
                server,
                GOLEM_X,
                FAR_Z,
                NORMAL_FOV,
                huskAt.add(0.0D, 1.0D, 0.0D),
                player -> {
                    final ServerLevel level = player.level();
                    spawnHusk(level, huskAt, Items.DIAMOND_SWORD, 4.0F);
                    final IronGolem golem =
                            EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
                    check(golem != null, "The uncredited kill stage needs its golem");
                    // A player-made golem never turns on the player, only on the husk it sees.
                    golem.setPlayerCreated(true);
                    golem.setPersistenceRequired();
                    golem.snapTo(golemAt.x, golemAt.y, golemAt.z, 0.0F, 0.0F);
                    level.addFreshEntity(golem);
                });
        context.waitFor(
                client ->
                        !client.level.getEntitiesOfClass(Husk.class, siteBox(GOLEM_X)).isEmpty()
                                && !client.level
                                        .getEntitiesOfClass(IronGolem.class, siteBox(GOLEM_X))
                                        .isEmpty(),
                LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.uncredited_kill";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        context.waitFor(
                client ->
                        client.level.getEntitiesOfClass(Husk.class, siteBox(GOLEM_X)).stream()
                                .allMatch(Husk::isDeadOrDying),
                ACTION_TIMEOUT_TICKS);
        context.waitTicks(PICKUP_DELAY_TICKS);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> {
                    final List<ItemEntity> items =
                            minecraftServer
                                    .overworld()
                                    .getEntitiesOfClass(ItemEntity.class, siteBox(GOLEM_X));
                    return items.stream().anyMatch(item -> item.getItem().is(Items.DIAMOND_SWORD));
                },
                ACTION_TIMEOUT_TICKS,
                "the golem's kill leaves the husk's sword on the ground");
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.DIAMOND_SWORD, 0);
                    check(
                            player.totalExperience == 0,
                            "A kill the game credits to a mob pays the player nothing");
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void itemFrame(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos wall = new BlockPos(FRAME_X, STAND_Y + 1, WALL_Z);
        final BlockPos frameAt = wall.south();
        final Vec3 frameLook = new Vec3(FRAME_X + 0.5D, STAND_Y + 1.5D, frameAt.getZ() + 0.03D);
        final AtomicInteger frameId = new AtomicInteger();
        prepare(
                context,
                server,
                FRAME_X,
                NEAR_Z,
                NORMAL_FOV,
                frameLook,
                player -> {
                    final ServerLevel level = player.level();
                    for (int y = -1; y <= 1; y++) {
                        level.setBlockAndUpdate(
                                wall.offset(0, y, 0), Blocks.STONE.defaultBlockState());
                    }
                    final ItemFrame frame = new ItemFrame(level, frameAt, Direction.SOUTH);
                    frame.setItem(new ItemStack(Items.DIAMOND));
                    check(level.addFreshEntity(frame), "The frame stage needs its item frame");
                    frameId.set(frame.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                });
        context.waitFor(
                client -> client.level.getEntity(frameId.get()) != null, LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.item_frame";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        punchUntilGone(context, frameLook, frameId.get());
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.DIAMOND, 1);
                    checkCount(player, Items.ITEM_FRAME, 1);
                    checkNoItemsAt(player.level(), FRAME_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void armourStand(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final Vec3 standAt = new Vec3(STAND_X + 0.5D, STAND_Y, 2.5D);
        final Vec3 standLook = standAt.add(0.0D, 1.0D, 0.0D);
        final AtomicInteger standId = new AtomicInteger();
        prepare(
                context,
                server,
                STAND_X,
                NEAR_Z,
                NORMAL_FOV,
                standLook,
                player -> {
                    final ServerLevel level = player.level();
                    final ArmorStand stand = new ArmorStand(level, standAt.x, standAt.y, standAt.z);
                    stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                    check(level.addFreshEntity(stand), "The stand stage needs its armour stand");
                    standId.set(stand.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                });
        context.waitFor(
                client -> client.level.getEntity(standId.get()) != null, LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.armour_stand";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        // An armour stand breaks on the second punch, which has to land within five ticks of the
        // first (ArmorStand.java:330), so a player double-clicks it, here at five clicks a second.
        ClientGameTestPlayerActions.requireLookingAtEntity(context, standId.get());
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(CLICK_TICKS - 1);
        ClientGameTestPlayerActions.requireLookingAtEntity(context, standId.get());
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitFor(
                client -> client.level.getEntity(standId.get()) == null, ACTION_TIMEOUT_TICKS);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.ARMOR_STAND, 1);
                    checkCount(player, Items.IRON_HELMET, 1);
                    checkCount(player, Items.DIAMOND_SWORD, 1);
                    checkNoItemsAt(player.level(), STAND_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void painting(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos wall = new BlockPos(PAINTING_X, STAND_Y + 1, WALL_Z);
        final BlockPos paintingAt = wall.south();
        final Vec3 paintingLook =
                new Vec3(PAINTING_X + 0.5D, STAND_Y + 1.5D, paintingAt.getZ() + 0.03D);
        final AtomicInteger paintingId = new AtomicInteger();
        prepare(
                context,
                server,
                PAINTING_X,
                NEAR_Z,
                NORMAL_FOV,
                paintingLook,
                player -> {
                    final ServerLevel level = player.level();
                    for (int y = -1; y <= 1; y++) {
                        level.setBlockAndUpdate(
                                wall.offset(0, y, 0), Blocks.STONE.defaultBlockState());
                    }
                    final Painting picture =
                            new Painting(
                                    level,
                                    paintingAt,
                                    Direction.SOUTH,
                                    level.registryAccess()
                                            .lookupOrThrow(Registries.PAINTING_VARIANT)
                                            .getOrThrow(PaintingVariants.KEBAB));
                    check(level.addFreshEntity(picture), "The painting stage needs its painting");
                    paintingId.set(picture.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                });
        context.waitFor(
                client -> client.level.getEntity(paintingId.get()) != null, LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.painting";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        punchUntilGone(context, paintingLook, paintingId.get());
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.PAINTING, 1);
                    checkNoItemsAt(player.level(), PAINTING_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void cushion(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final Vec3 cushionAt = new Vec3(CUSHION_X + 0.5D, STAND_Y, 2.5D);
        final Vec3 cushionLook = cushionAt.add(0.0D, 0.25D, 0.0D);
        final AtomicInteger cushionId = new AtomicInteger();
        prepare(
                context,
                server,
                CUSHION_X,
                NEAR_Z,
                NORMAL_FOV,
                cushionLook,
                player -> {
                    final ServerLevel level = player.level();
                    final Cushion cushion =
                            EntityTypes.CUSHION.create(level, EntitySpawnReason.COMMAND);
                    check(cushion != null, "The cushion stage needs its cushion");
                    cushion.setColor(DyeColor.LIGHT_BLUE);
                    cushion.snapTo(cushionAt.x, cushionAt.y, cushionAt.z, 0.0F, 0.0F);
                    check(level.addFreshEntity(cushion), "The cushion must spawn");
                    cushionId.set(cushion.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                });
        context.waitFor(
                client -> client.level.getEntity(cushionId.get()) != null, LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.cushion";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        punchUntilGone(context, cushionLook, cushionId.get());
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.CUSHION.pick(DyeColor.LIGHT_BLUE), 1);
                    checkNoItemsAt(player.level(), CUSHION_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void chestBoat(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final Vec3 boatAt = new Vec3(BOAT_X + 0.5D, STAND_Y, 2.5D);
        final Vec3 boatLook = boatAt.add(0.0D, 0.3D, 0.0D);
        final AtomicInteger boatId = new AtomicInteger();
        prepare(
                context,
                server,
                BOAT_X,
                NEAR_Z,
                NORMAL_FOV,
                boatLook,
                player -> {
                    final ServerLevel level = player.level();
                    final ChestBoat boat =
                            EntityTypes.OAK_CHEST_BOAT.create(level, EntitySpawnReason.COMMAND);
                    check(boat != null, "The boat stage needs its chest boat");
                    boat.snapTo(boatAt.x, boatAt.y, boatAt.z, 0.0F, 0.0F);
                    boat.setItem(0, new ItemStack(Items.EMERALD, 3));
                    check(level.addFreshEntity(boat), "The chest boat must spawn");
                    boatId.set(boat.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                });
        context.waitFor(client -> client.level.getEntity(boatId.get()) != null, LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.chest_boat";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        punchUntilGone(context, boatLook, boatId.get());
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.OAK_CHEST_BOAT, 1);
                    checkCount(player, Items.EMERALD, 3);
                    checkNoItemsAt(player.level(), BOAT_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void chestMinecart(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final Vec3 cartAt = new Vec3(CART_X + 0.5D, STAND_Y, 2.5D);
        final Vec3 cartLook = cartAt.add(0.0D, 0.35D, 0.0D);
        final AtomicInteger cartId = new AtomicInteger();
        prepare(
                context,
                server,
                CART_X,
                NEAR_Z,
                NORMAL_FOV,
                cartLook,
                player -> {
                    final ServerLevel level = player.level();
                    final MinecartChest cart =
                            EntityTypes.CHEST_MINECART.create(level, EntitySpawnReason.COMMAND);
                    check(cart != null, "The cart stage needs its chest minecart");
                    cart.snapTo(cartAt.x, cartAt.y, cartAt.z, 0.0F, 0.0F);
                    cart.setItem(0, new ItemStack(Items.EMERALD, 3));
                    check(level.addFreshEntity(cart), "The chest minecart must spawn");
                    cartId.set(cart.getId());
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                });
        context.waitFor(client -> client.level.getEntity(cartId.get()) != null, LOAD_TIMEOUT_TICKS);
        final String id = "telekinesis.chest_cart";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        punchUntilGone(context, cartLook, cartId.get());
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.CHEST_MINECART, 1);
                    checkCount(player, Items.EMERALD, 3);
                    checkNoItemsAt(player.level(), CART_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void tnt(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos tnt = new BlockPos(TNT_X, STAND_Y, -6);
        final BlockPos chest = tnt.east();
        final Vec3 tntAt = Vec3.atCenterOf(tnt);
        prepare(
                context,
                server,
                TNT_X,
                tnt.getZ() + TNT_LIGHT_DISTANCE,
                BLAST_FOV,
                tntAt,
                player -> {
                    final ServerLevel level = player.level();
                    level.setBlockAndUpdate(tnt, Blocks.TNT.defaultBlockState());
                    emeraldChest(level, chest);
                    player.getInventory().setItem(0, new ItemStack(Items.FLINT_AND_STEEL));
                });
        final String id = "telekinesis.tnt";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, TNT_USE_DELAY_MILLIS);
        ClientGameTestPlayerActions.useOnBlock(context, tnt);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer ->
                        !minecraftServer
                                .overworld()
                                .getEntitiesOfClass(PrimedTnt.class, siteBox(TNT_X))
                                .isEmpty(),
                ACTION_TIMEOUT_TICKS,
                "the player's flint and steel primes the TNT");
        // Back away from the blast while the fuse burns down.
        ClientGameTestPlayerActions.walkAwayFrom(context, tntAt, TNT_SAFE_DISTANCE);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer ->
                        minecraftServer.overworld().getBlockState(chest).isAir()
                                && minecraftServer
                                        .overworld()
                                        .getEntitiesOfClass(PrimedTnt.class, siteBox(TNT_X))
                                        .isEmpty(),
                ACTION_TIMEOUT_TICKS,
                "the blast destroys the chest and no TNT is left");
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.EMERALD, 64);
                    checkNoItemsAt(player.level(), TNT_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void respawnAnchor(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos anchor = new BlockPos(ANCHOR_X, STAND_Y, -6);
        final BlockPos chest = anchor.east(2);
        prepare(
                context,
                server,
                ANCHOR_X,
                BLAST_STAND_Z,
                BLAST_FOV,
                Vec3.atCenterOf(anchor),
                player -> {
                    final ServerLevel level = player.level();
                    level.setBlockAndUpdate(
                            anchor,
                            Blocks.RESPAWN_ANCHOR
                                    .defaultBlockState()
                                    .setValue(RespawnAnchorBlock.CHARGE, 4));
                    emeraldChest(level, chest);
                    wearBlastArmour(player);
                });
        emptyHand(context);
        final String id = "telekinesis.respawn_anchor";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        ClientGameTestPlayerActions.useOnBlock(context, anchor);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> minecraftServer.overworld().getBlockState(chest).isAir(),
                ACTION_TIMEOUT_TICKS,
                "the anchor's blast destroys the chest");
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.EMERALD, 64);
                    checkNoItemsAt(player.level(), ANCHOR_X);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    private static void fullInventory(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos ore = new BlockPos(FULL_X, STAND_Y, 2);
        prepare(
                context,
                server,
                FULL_X,
                NEAR_Z,
                NORMAL_FOV,
                Vec3.atCenterOf(ore),
                player -> {
                    player.level().setBlockAndUpdate(ore, Blocks.DIAMOND_ORE.defaultBlockState());
                    player.getInventory().setItem(0, pickaxe(player.level(), null, 0));
                    for (int slot = 1; slot < 36; slot++) {
                        player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                    }
                });
        final String id = "telekinesis.full_inventory";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        mine(context, server, ore);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer ->
                        !minecraftServer
                                .overworld()
                                .getEntitiesOfClass(ItemEntity.class, siteBox(FULL_X))
                                .isEmpty(),
                ACTION_TIMEOUT_TICKS,
                "the diamond that does not fit lands on the ground");
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final List<ItemEntity> items =
                            player.level().getEntitiesOfClass(ItemEntity.class, siteBox(FULL_X));
                    check(
                            items.size() == 1
                                    && items.getFirst().getItem().is(Items.DIAMOND)
                                    && items.getFirst().position().distanceTo(player.position())
                                            < 1.0D,
                            "The diamond that does not fit must lie at the player's feet: "
                                    + items);
                });
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        context.getInput().holdKeyFor(options -> options.keyDown, STEP_BACK_TICKS);
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    /**
     * The negative case for the two most valuable positives: with the personal setting off, a
     * broken chest and a killed mob both leave everything in the world, on camera.
     */
    private static void turnedOff(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        // The chest breaks from the edge of reach, so its scattered contents land well outside the
        // player's pickup range; a break closer than that lets vanilla collect the emeralds.
        final BlockPos chest = new BlockPos(OFF_X + 3, STAND_Y, 2);
        final Vec3 huskAt = new Vec3(OFF_X - 1.5D, STAND_Y, 2.5D);
        final Vec3 bothDrops = new Vec3(OFF_X + 1.0D, STAND_Y + 0.5D, 2.5D);
        final AtomicInteger huskId = new AtomicInteger();
        prepare(
                context,
                server,
                OFF_X,
                NEAR_Z,
                NORMAL_FOV,
                huskAt.add(0.0D, 1.1D, 0.0D),
                player -> {
                    final ServerLevel level = player.level();
                    emeraldChest(level, chest);
                    final Husk husk = spawnHusk(level, huskAt, Items.IRON_SWORD, 1.0F);
                    huskId.set(husk.getId());
                    player.getInventory().setItem(0, axe(level));
                });
        final String id = "telekinesis.off";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        type(context, "telekinesis disable");
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> !TelekinesisPlayerSettings.isEffective(player(minecraftServer)),
                ACTION_TIMEOUT_TICKS,
                "/telekinesis disable turns the player's setting off");
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        // The kill comes first and the chest break last, so the closing shot can hold both piles of
        // drops in one frame while the hotbar stays empty.
        ClientGameTestPlayerActions.attackEntity(context, huskId.get());
        context.waitFor(
                client ->
                        client.level.getEntitiesOfClass(Husk.class, siteBox(OFF_X)).stream()
                                .allMatch(Husk::isDeadOrDying),
                ACTION_TIMEOUT_TICKS);
        mine(context, server, chest);
        ClientGameTestPlayerActions.lookLevel(context, new Vec3(OFF_X + 0.5D, STAND_Y, -10.0D));
        context.getInput().holdKeyFor(options -> options.keyDown, BOTH_DROPS_STEP_BACK_TICKS);
        ClientGameTestPlayerActions.lookAt(context, bothDrops);
        context.waitTicks(PICKUP_DELAY_TICKS);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> {
                    final List<ItemEntity> items =
                            minecraftServer
                                    .overworld()
                                    .getEntitiesOfClass(ItemEntity.class, siteBox(OFF_X));
                    return items.stream().anyMatch(item -> item.getItem().is(Items.CHEST))
                            && items.stream().anyMatch(item -> item.getItem().is(Items.EMERALD))
                            && items.stream().anyMatch(item -> item.getItem().is(Items.IRON_SWORD));
                },
                ACTION_TIMEOUT_TICKS,
                "the chest, its emeralds and the husk's sword lie on the ground");
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.CHEST, 0);
                    checkCount(player, Items.EMERALD, 0);
                    checkCount(player, Items.IRON_SWORD, 0);
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
        context.runOnClient(client -> client.player.connection.sendCommand("telekinesis enable"));
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> TelekinesisPlayerSettings.isEffective(player(minecraftServer)),
                ACTION_TIMEOUT_TICKS,
                "/telekinesis enable turns the player's setting back on");
    }

    private static void netherBed(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final BlockPos chest = NETHER_BED_FOOT.north().east(2);
        final Vec3 stand = new Vec3(0.5D, NETHER_FLOOR_Y + 1.0D, BLAST_STAND_Z);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final ServerLevel nether = minecraftServer.getLevel(Level.NETHER);
                    check(nether != null, "The test server must have a Nether");
                    resetPlayer(player);
                    wearBlastArmour(player);
                    player.teleportTo(
                            nether, stand.x, stand.y, stand.z, Set.of(), NORTH, 0.0F, true);
                });
        context.waitFor(
                client ->
                        client.level != null
                                && client.level.dimension() == Level.NETHER
                                && client.gui.screen() == null
                                && client.player.position().distanceTo(stand) < 0.01D,
                LOAD_TIMEOUT_TICKS);
        context.runOnClient(
                client -> {
                    // film-setting: the blast stage zooms in on the block that explodes
                    client.options.fov().set(BLAST_FOV);
                    client.gui.hud.getChat().clearMessages(false);
                });
        ClientGameTestWaits.waitForChunkWindow(context, RENDER_DISTANCE - 2, LOAD_TIMEOUT_TICKS);
        ClientGameTestWaits.waitForRenderSettled(context, SETTLE_TICKS, LOAD_TIMEOUT_TICKS);
        emptyHand(context);
        ClientGameTestPlayerActions.lookAtBlock(context, NETHER_BED_FOOT);
        final String id = "telekinesis.nether_bed";
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestWaits.holdFor(context, BEFORE_MILLIS);
        ClientGameTestPlayerActions.useOnBlock(context, NETHER_BED_FOOT);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer ->
                        minecraftServer.getLevel(Level.NETHER).getBlockState(chest).isAir(),
                ACTION_TIMEOUT_TICKS,
                "the bed's blast destroys the Nether chest");
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.EMERALD, 64);
                    check(
                            player.level()
                                    .getEntitiesOfClass(
                                            ItemEntity.class,
                                            new AABB(NETHER_BED_FOOT).inflate(16.0D))
                                    .isEmpty(),
                            "No drop of the bed's blast may stay in the world");
                });
        ClientGameTestWaits.holdFor(context, AFTER_MILLIS);
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
    }

    /**
     * Places the player at the stage and leaves it looking at the stage's first target, so every
     * stage opens on the block or entity it acts on instead of a level view.
     */
    private static void prepare(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int siteX,
            final double standZ,
            final int fov,
            final Vec3 firstLook,
            final Consumer<ServerPlayer> setUp) {
        final Vec3 stand = new Vec3(siteX + 0.5D, STAND_Y, standZ);
        final ItemStack[] hand = new ItemStack[1];
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    resetPlayer(player);
                    player.level()
                            .getEntitiesOfClass(ItemEntity.class, siteBox(siteX))
                            .forEach(ItemEntity::discard);
                    player.teleportTo(
                            minecraftServer.overworld(),
                            stand.x,
                            stand.y,
                            stand.z,
                            Set.of(),
                            NORTH,
                            0.0F,
                            true);
                    clearFire(player.level());
                    setUp.accept(player);
                    hand[0] = player.getInventory().getItem(0).copy();
                });
        context.waitFor(
                client ->
                        client.level.dimension() == Level.OVERWORLD
                                && client.player.position().distanceTo(stand) < 0.01D
                                && ItemStack.isSameItem(
                                        client.player.getInventory().getItem(0), hand[0])
                                && client.player.totalExperience == 0,
                LOAD_TIMEOUT_TICKS);
        context.runOnClient(
                client -> {
                    // film-setting: the stage picks its own field of view
                    client.options.fov().set(fov);
                    client.gui.hud.getChat().clearMessages(false);
                    // The server does not send the selected slot; the stage's tool is in slot 0.
                    client.player.getInventory().setSelectedSlot(0);
                });
        ClientGameTestWaits.waitForChunkWindow(context, RENDER_DISTANCE - 2, LOAD_TIMEOUT_TICKS);
        ClientGameTestWaits.waitForRenderSettled(context, SETTLE_TICKS, LOAD_TIMEOUT_TICKS);
        ClientGameTestPlayerActions.lookAt(context, firstLook);
    }

    /** Punches the entity under the crosshair until it is gone, one press per attack cooldown. */
    private static void punchUntilGone(
            final ClientGameTestContext context, final Vec3 look, final int entityId) {
        for (int punch = 0; punch < MAX_PUNCHES; punch++) {
            context.waitFor(
                    client -> client.player.getAttackStrengthScale(0.0F) >= 1.0F,
                    ACTION_TIMEOUT_TICKS);
            ClientGameTestPlayerActions.lookAt(context, look);
            ClientGameTestPlayerActions.requireLookingAtEntity(context, entityId);
            context.getInput().pressKey(options -> options.keyAttack);
            context.waitTicks(3);
            if (context.computeOnClient(client -> client.level.getEntity(entityId) == null)) {
                return;
            }
        }
        throw new AssertionError("Entity " + entityId + " survived " + MAX_PUNCHES + " punches");
    }

    /** Spawns the stage's husk where the camera can see it, with its own sword as its loot. */
    private static Husk spawnHusk(
            final ServerLevel level, final Vec3 at, final Item inHand, final float health) {
        final Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        check(husk != null, "The stage needs its husk");
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        husk.setYHeadRot(0.0F);
        husk.setYBodyRot(0.0F);
        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(inHand));
        husk.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        final AttributeInstance maxHealth = husk.getAttribute(Attributes.MAX_HEALTH);
        check(maxHealth != null, "The husk needs its max-health attribute");
        maxHealth.setBaseValue(Math.max(health, 20.0F));
        husk.setHealth(health);
        check(level.addFreshEntity(husk), "The husk must spawn");
        return husk;
    }

    /** The blasts would kill a player without armour, and the armour bar shows why this one lives. */
    private static void wearBlastArmour(final ServerPlayer player) {
        for (final Map.Entry<EquipmentSlot, Item> piece :
                Map.of(
                                EquipmentSlot.HEAD, Items.DIAMOND_HELMET,
                                EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE,
                                EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS,
                                EquipmentSlot.FEET, Items.DIAMOND_BOOTS)
                        .entrySet()) {
            final ItemStack stack = new ItemStack(piece.getValue());
            stack.enchant(
                    enchantment(player.level(), Enchantments.BLAST_PROTECTION),
                    BLAST_PROTECTION_LEVEL);
            player.setItemSlot(piece.getKey(), stack);
        }
    }

    private static void type(final ClientGameTestContext context, final String command) {
        ClientGameTestStages.hold(
                () -> {
                    ClientGameTestCommands.typeCommand(context, command, COMMAND_VISIBLE_TICKS);
                    context.waitTicks(COMMAND_RESULT_TICKS);
                });
    }

    private static void emptyHand(final ClientGameTestContext context) {
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(8));
        context.waitTicks(2);
    }

    private static void clearFire(final ServerLevel level) {
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = STAGE_MIN_X; x <= STAGE_MAX_X; x++) {
            for (int z = STAGE_MIN_Z; z <= STAGE_MAX_Z; z++) {
                for (int y = FLOOR_Y - 4; y <= STAND_Y + 3; y++) {
                    if (level.getBlockState(cursor.set(x, y, z)).is(Blocks.FIRE)) {
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private static void resetPlayer(final ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setSelectedSlot(0);
        player.experienceProgress = 0.0F;
        player.totalExperience = 0;
        player.setExperienceLevels(0);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20.0F);
        player.setDeltaMovement(Vec3.ZERO);
        player.clearFire();
        player.removeAllEffects();
    }

    /**
     * Shows the stage's caption from the recorded text, the same file the sidecar reads, so the
     * film and its metadata cannot describe a stage differently.
     */
    private static void caption(final ClientGameTestContext context, final String id) {
        final String[] text = CAPTIONS.get(id);
        check(text != null, "No caption is recorded for stage " + id);
        ClientGameTestRecorder.showStep(context, id, text[0], text[1]);
        context.waitTicks(CAPTION_LEAD_TICKS);
    }

    private static Map<String, String[]> loadCaptions() {
        final String resource = "/telekinesis-captions.json";
        try (InputStream stream = TelekinesisShowcase.class.getResourceAsStream(resource)) {
            check(stream != null, "The recording captions are missing: " + resource);
            final JsonObject root =
                    JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            final Map<String, String[]> captions = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                final JsonObject text = entry.getValue().getAsJsonObject();
                captions.put(
                        entry.getKey(),
                        new String[] {
                            text.get("title").getAsString(), text.get("subtitle").getAsString()
                        });
            }
            return Map.copyOf(captions);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    /**
     * Mines a block with the player's own attack key and waits for the server to have broken it:
     * the client removes the block before the server confirms, and the drops are only handed out on
     * the server.
     */
    private static void mine(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final BlockPos pos) {
        ClientGameTestPlayerActions.lookAtBlock(context, pos);
        ClientGameTestPlayerActions.mine(context, pos);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> player(minecraftServer).level().getBlockState(pos).isAir(),
                ACTION_TIMEOUT_TICKS,
                "the server breaks the mined block");
    }

    private static void buildStages(final MinecraftServer server) {
        final ServerLevel overworld = server.overworld();
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = STAGE_MIN_X; x <= STAGE_MAX_X; x++) {
            for (int z = STAGE_MIN_Z; z <= STAGE_MAX_Z; z++) {
                for (int y = FLOOR_Y - 3; y <= FLOOR_Y; y++) {
                    overworld.setBlock(
                            cursor.set(x, y, z),
                            Blocks.STONE.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
        final BlockPos sapling = new BlockPos(TREE_X, STAND_Y, 0);
        overworld.setBlock(
                sapling.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        final boolean grown =
                overworld
                        .registryAccess()
                        .lookupOrThrow(Registries.FEATURE)
                        .getOrThrow(TreeFeatures.OAK)
                        .value()
                        .place(
                                overworld,
                                overworld.getChunkSource().getGenerator(),
                                RandomSource.create(4L),
                                sapling);
        check(grown, "The tree stage's oak must grow");

        final ServerLevel nether = server.getLevel(Level.NETHER);
        check(nether != null, "The test server must have a Nether");
        for (int x = -10; x <= 10; x++) {
            for (int z = -14; z <= 9; z++) {
                for (int y = NETHER_FLOOR_Y - 2; y <= NETHER_FLOOR_Y; y++) {
                    nether.setBlock(
                            cursor.set(x, y, z),
                            Blocks.STONE.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
                if (Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0) {
                    nether.setBlock(
                            cursor.set(x, NETHER_FLOOR_Y + 6, z),
                            Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15),
                            Block.UPDATE_ALL);
                }
            }
        }
        final BlockState bed =
                Blocks.BED
                        .red()
                        .defaultBlockState()
                        .setValue(BedBlock.FACING, Direction.NORTH)
                        .setValue(BedBlock.PART, BedPart.FOOT);
        nether.setBlock(NETHER_BED_FOOT, bed, Block.UPDATE_CLIENTS);
        nether.setBlock(
                NETHER_BED_FOOT.north(),
                bed.setValue(BedBlock.PART, BedPart.HEAD),
                Block.UPDATE_CLIENTS);
        emeraldChest(nether, NETHER_BED_FOOT.north().east(2));

        // film-setting: every stage is filmed at noon
        command(server, "gamerule advance_time false");
        // film-setting: every stage is filmed in clear weather
        command(server, "gamerule advance_weather false");
        command(server, "gamerule spawn_mobs false");
        // film-setting: every stage is filmed in clear weather
        command(server, "weather clear");
        // film-setting: every stage is filmed at noon
        command(server, "time set noon");
    }

    private static void command(final MinecraftServer server, final String command) {
        final CommandSourceStack source =
                server.createCommandSourceStack()
                        .withPermission(PermissionSet.ALL_PERMISSIONS)
                        .withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, command);
    }

    private static void emeraldChest(final ServerLevel level, final BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        final ChestBlockEntity entity = (ChestBlockEntity) level.getBlockEntity(pos);
        check(entity != null, "Expected a chest at " + pos);
        entity.setItem(0, new ItemStack(Items.EMERALD, 64));
    }

    private static ItemStack pickaxe(
            final ServerLevel level, final ResourceKey<Enchantment> extra, final int extraLevel) {
        final ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE);
        stack.enchant(enchantment(level, Enchantments.EFFICIENCY), 5);
        if (extra != null) {
            stack.enchant(enchantment(level, extra), extraLevel);
        }
        return stack;
    }

    private static ItemStack axe(final ServerLevel level) {
        final ItemStack stack = new ItemStack(Items.DIAMOND_AXE);
        stack.enchant(enchantment(level, Enchantments.EFFICIENCY), 5);
        return stack;
    }

    private static Holder<Enchantment> enchantment(
            final ServerLevel level, final ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static AABB siteBox(final int siteX) {
        return new AABB(
                siteX - 12,
                FLOOR_Y - 8,
                STAGE_MIN_Z - 4,
                siteX + 12,
                FLOOR_Y + 16,
                STAGE_MAX_Z + 4);
    }

    private static void checkNoItemsAt(final ServerLevel level, final int siteX) {
        final List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, siteBox(siteX));
        check(items.isEmpty(), "No drop may stay in the world at site " + siteX + ": " + items);
    }

    private static int count(final ServerPlayer player, final Item item) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void checkCount(final ServerPlayer player, final Item item, final int expected) {
        final int actual = count(player, item);
        check(
                actual == expected,
                "Expected " + expected + " " + item + " in the inventory, found " + actual);
    }

    private static void checkAtLeast(
            final ServerPlayer player, final Item item, final int minimum) {
        final int actual = count(player, item);
        check(
                actual >= minimum,
                "Expected at least " + minimum + " " + item + " in the inventory, found " + actual);
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}

package io.github.brainage04.telekinesis;

import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.LOAD_TIMEOUT_TICKS;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.count;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.droppedItems;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.enchanted;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.player;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.require;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.requireCount;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.requireNoDrops;
import static io.github.brainage04.minecraftmodconventions.ClientGameTestScenes.runCommand;

import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.FilmCaptions;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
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
 * The film of Telekinesis' showcase: one captioned stage per feature. Each stage checks on the
 * server that the drops went where its caption says.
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

    /** Close enough to the oak's trunk to break it from where the stage starts. */
    private static final double TREE_START_Z = 2.5D;

    private static final double TNT_LIGHT_DISTANCE = 3.0D;

    /** Outside a power-4 blast's damage. */
    private static final double TNT_SAFE_DISTANCE = 7.0D;

    /** The far edge of vanilla reach to the anchor and the Nether bed. */
    private static final double BLAST_STAND_Z = -1.0D;

    private static final int TNT_FUSE_TICKS = 60;
    private static final int NETHER_FLOOR_Y = 200;
    private static final BlockPos NETHER_BED_FOOT = new BlockPos(0, NETHER_FLOOR_Y + 1, -6);

    /** The oak's top log has to be inside vanilla reach. */
    private static final int MAX_TREE_LOGS = 7;

    private static final int MIN_TREE_LOGS = 4;
    private static final int LOG_BROKEN_WHILE_WALKING_IN = 2;
    private static final double TRUNK_STAND_Z = 0.8D;
    private static final int MAX_PUNCHES = 12;
    private static final int WALL_Z = 1;
    private static final float NORTH = 180.0F;
    private static final int RENDER_DISTANCE = 12;
    private static final int NORMAL_FOV = 70;
    private static final int BLAST_FOV = 45;
    private static final int BLAST_RESISTANCE_TICKS = 20 * 60;
    private static final int BLAST_RESISTANCE_AMPLIFIER = 3;
    private static final int LEAF_DECAY_TICK_SPEED = 300;
    private static final int STEP_BACK_TICKS = 7;
    private static final int EMPTY_SLOT = 8;
    private static final int ACTION_TIMEOUT_TICKS = 200;
    private static final int BREAK_TIMEOUT_TICKS = 300;
    private static final long BEFORE_MILLIS = 400L;

    private static final FilmCaptions CAPTIONS =
            FilmCaptions.load(
                    TelekinesisShowcase.class,
                    "/telekinesis-captions.json",
                    new FilmCaptions.Timing(6, BEFORE_MILLIS, 600L, 6));

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;

    private TelekinesisShowcase(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        this.context = context;
        this.server = server;
    }

    public static Properties serverProperties() {
        return ClientGameTestScenes.flatServerProperties(RENDER_DISTANCE);
    }

    /** Builds every stage's scene before the client joins, so none of it is filmed. */
    public static void buildWorld(final TestDedicatedServerContext server) {
        server.runOnServer(TelekinesisShowcase::buildStages);
    }

    public static void film(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        try {
            new TelekinesisShowcase(context, server).film();
        } catch (RuntimeException | Error failure) {
            // The harness stops the recording in a finally, and when that fails too, its exception
            // replaces this one.
            Telekinesis.LOGGER.error("Telekinesis recording step failed", failure);
            throw failure;
        }
    }

    private void film() {
        ClientGameTestStages.allowSettingForTake(
                this.context, "renderDistance", "the stages are filmed out to the horizon");
        ClientGameTestStages.allowSettingForTake(
                this.context, "particles", "fewer particles keep the drops in view");
        ClientGameTestStages.allowSettingForTake(
                this.context, "fov", "the blast stages zoom in on the block that explodes");
        final boolean previousTelekinesis =
                this.server.computeOnServer(
                        minecraftServer -> {
                            final boolean enabled = TelekinesisConfigManager.config().enabled();
                            TelekinesisConfigManager.setEnabled(true);
                            TelekinesisPlayerSettings.setEnabled(player(minecraftServer), true);
                            return enabled;
                        });
        ClientGameTestScenes.drawWholeScene(this.context, RENDER_DISTANCE);
        this.context.runOnClient(
                client -> {
                    client.options.particles().set(ParticleStatus.DECREASED);
                    // film-setting: the stages are seen through the player's eyes
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                });
        try {
            this.mining();
            this.chest();
            this.tree();
            this.mobKill();
            this.creditedKill();
            this.uncreditedKill();
            this.itemFrame();
            this.armourStand();
            this.painting();
            this.cushion();
            this.chestBoat();
            this.chestMinecart();
            this.tnt();
            this.respawnAnchor();
            this.fullInventory();
            this.turnedOff();
            this.netherBed();
        } finally {
            this.server.runOnServer(_ -> TelekinesisConfigManager.setEnabled(previousTelekinesis));
            this.context.runOnClient(client -> client.options.fov().set(NORMAL_FOV));
        }
    }

    private void mining() {
        final BlockPos ore = new BlockPos(MINING_X, STAND_Y, 2);
        this.prepare(
                MINING_X,
                NEAR_Z,
                Vec3.atCenterOf(ore),
                player -> {
                    final ServerLevel level = player.level();
                    level.setBlockAndUpdate(ore, Blocks.DIAMOND_ORE.defaultBlockState());
                    final ItemStack pickaxe = efficient(level, Items.DIAMOND_PICKAXE);
                    ClientGameTestScenes.enchant(level, pickaxe, Enchantments.FORTUNE, 3);
                    player.getInventory().setItem(0, pickaxe);
                });
        this.stage(
                "mining",
                () -> {
                    this.mine(ore);
                    this.check(
                            player -> {
                                require(
                                        count(player, Items.DIAMOND) >= 1,
                                        "The ore's diamonds must go to the miner");
                                requireExperience(player);
                                requireNoDrops(player.level(), siteBox(MINING_X));
                            });
                });
    }

    private void chest() {
        final BlockPos chest = new BlockPos(CHEST_X, STAND_Y, 2);
        final List<ItemStack> contents =
                List.of(
                        new ItemStack(Items.DIAMOND, 3),
                        new ItemStack(Items.EMERALD, 12),
                        new ItemStack(Items.IRON_INGOT, 16),
                        new ItemStack(Items.GOLD_INGOT, 5),
                        new ItemStack(Items.GOLDEN_APPLE, 1));
        this.prepare(
                CHEST_X,
                NEAR_Z,
                Vec3.atCenterOf(chest),
                player -> {
                    final ServerLevel level = player.level();
                    final ChestBlockEntity entity =
                            placeChest(
                                    level,
                                    chest,
                                    Blocks.CHEST
                                            .defaultBlockState()
                                            .setValue(ChestBlock.FACING, Direction.SOUTH));
                    for (int slot = 0; slot < contents.size(); slot++) {
                        entity.setItem(slot * 3, contents.get(slot).copy());
                    }
                    player.getInventory().setItem(0, efficient(level, Items.DIAMOND_AXE));
                });
        this.stage(
                "chest",
                () -> {
                    this.mine(chest);
                    this.check(
                            player -> {
                                requireCount(player, Items.CHEST, 1);
                                for (ItemStack stack : contents) {
                                    requireCount(player, stack.getItem(), stack.getCount());
                                }
                                requireNoDrops(player.level(), siteBox(CHEST_X));
                            });
                });
    }

    private void tree() {
        final List<BlockPos> logs = this.server.computeOnServer(TelekinesisShowcase::oakLogs);
        require(
                logs.size() >= MIN_TREE_LOGS && logs.size() <= MAX_TREE_LOGS,
                "The oak must be tall enough to show and short enough to reach, got " + logs);
        this.prepare(
                TREE_X,
                TREE_START_Z,
                Vec3.atCenterOf(logs.getFirst()),
                player ->
                        player.getInventory()
                                .setItem(0, efficient(player.level(), Items.DIAMOND_AXE)));
        this.stage(
                "tree",
                () -> {
                    this.fellTree(logs);
                    ClientGameTestPlayerActions.lookStraightUp(this.context);
                    this.decayLeaves();
                    this.check(
                            player -> {
                                requireCount(player, Items.OAK_LOG, logs.size());
                                require(
                                        count(player, Items.OAK_SAPLING)
                                                        + count(player, Items.STICK)
                                                        + count(player, Items.APPLE)
                                                > 0,
                                        "The decayed leaves must pay the feller");
                                requireNoDrops(player.level(), siteBox(TREE_X));
                            });
                });
    }

    private static List<BlockPos> oakLogs(final MinecraftServer minecraftServer) {
        final List<BlockPos> logs = new ArrayList<>();
        BlockPos log = new BlockPos(TREE_X, STAND_Y, 0);
        while (minecraftServer.overworld().getBlockState(log).is(Blocks.OAK_LOG)) {
            logs.add(log);
            log = log.above();
        }
        return List.copyOf(logs);
    }

    private void decayLeaves() {
        final AABB canopy = new AABB(TREE_X - 4, STAND_Y, -4, TREE_X + 5, STAND_Y + 10, 5);
        this.server.runOnServer(
                minecraftServer ->
                        runCommand(
                                minecraftServer,
                                "gamerule random_tick_speed " + LEAF_DECAY_TICK_SPEED));
        try {
            this.context.waitFor(
                    client ->
                            client.level
                                    .getBlockStates(canopy)
                                    .noneMatch(state -> state.is(Blocks.OAK_LEAVES)),
                    BREAK_TIMEOUT_TICKS);
        } finally {
            this.server.runOnServer(
                    minecraftServer -> runCommand(minecraftServer, "gamerule random_tick_speed 3"));
        }
    }

    /** Holds the attack key through the whole felling, so the swing never stops between logs. */
    private void fellTree(final List<BlockPos> logs) {
        ClientGameTestPlayerActions.requireLookingAtBlock(this.context, logs.getFirst());
        this.context.getInput().holdKey(options -> options.keyAttack);
        try {
            for (int index = 0; index < logs.size(); index++) {
                final BlockPos log = logs.get(index);
                final boolean walkingIn = index == LOG_BROKEN_WHILE_WALKING_IN;
                if (walkingIn) {
                    this.context.getInput().holdKey(options -> options.keyUp);
                }
                ClientGameTestPlayerActions.lookAtBlock(this.context, log);
                // No crosshair check: the axe can break the log while the view still turns to it.
                // The wait
                // below fails when the log does not break.
                if (walkingIn) {
                    this.context.waitFor(
                            client -> client.player.position().z() <= TRUNK_STAND_Z,
                            ACTION_TIMEOUT_TICKS);
                }
                this.context.waitFor(
                        client -> client.level.getBlockState(log).isAir(), BREAK_TIMEOUT_TICKS);
                if (walkingIn) {
                    this.context.getInput().releaseKey(options -> options.keyUp);
                }
            }
        } finally {
            this.context.getInput().releaseKey(options -> options.keyUp);
            this.context.getInput().releaseKey(options -> options.keyAttack);
        }
    }

    private void mobKill() {
        final Vec3 huskAt = new Vec3(MOB_X + 0.5D, STAND_Y, 2.5D);
        final int[] husk = new int[1];
        this.prepare(
                MOB_X,
                NEAR_Z,
                huskAt.add(0.0D, 1.1D, 0.0D),
                player -> {
                    husk[0] = spawnHusk(player.level(), huskAt, Items.IRON_SWORD, 1.0F);
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                });
        this.waitForEntity(husk[0]);
        this.stage(
                "mob",
                () -> {
                    ClientGameTestPlayerActions.attackEntity(this.context, husk[0]);
                    this.waitForHuskDeath(MOB_X, ACTION_TIMEOUT_TICKS);
                    this.check(
                            player -> {
                                requireCount(player, Items.IRON_SWORD, 1);
                                requireExperience(player);
                                requireNoDrops(player.level(), siteBox(MOB_X));
                            });
                });
    }

    /** The player's hit, then a death from lava: the game still credits the player's hit. */
    private void creditedKill() {
        final BlockPos pool = new BlockPos(CREDITED_X, STAND_Y, 2);
        final Vec3 huskAt = new Vec3(CREDITED_X + 0.5D, STAND_Y, 2.5D);
        final int[] husk = new int[1];
        this.prepare(
                CREDITED_X,
                NEAR_Z,
                huskAt.add(0.0D, 1.1D, 0.0D),
                player -> {
                    final ServerLevel level = player.level();
                    level.setBlockAndUpdate(pool, Blocks.LAVA.defaultBlockState());
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        level.setBlockAndUpdate(
                                pool.relative(side), Blocks.STONE.defaultBlockState());
                    }
                    // The husk's health carries it past the punch, so the lava finishes it.
                    husk[0] = spawnHusk(level, huskAt, Items.DIAMOND_SWORD, 44.0F);
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                });
        this.waitForEntity(husk[0]);
        this.stage(
                "credited_kill",
                () -> {
                    ClientGameTestPlayerActions.attackEntity(this.context, husk[0]);
                    this.waitForHuskDeath(CREDITED_X, BREAK_TIMEOUT_TICKS);
                    this.check(
                            player -> {
                                requireCount(player, Items.DIAMOND_SWORD, 2);
                                requireExperience(player);
                                requireNoDrops(player.level(), siteBox(CREDITED_X));
                            });
                });
    }

    /** The same death, but the game credits the iron golem, so the loot stays in the world. */
    private void uncreditedKill() {
        // The golem comes in from behind the husk, so the kill and the sword stay in view.
        final Vec3 huskAt = new Vec3(GOLEM_X - 1.0D, STAND_Y, 2.0D);
        final Vec3 golemAt = new Vec3(GOLEM_X + 2.0D, STAND_Y, 1.5D);
        final int[] mobs = new int[2];
        this.prepare(
                GOLEM_X,
                FAR_Z,
                huskAt.add(0.0D, 1.0D, 0.0D),
                player -> {
                    final ServerLevel level = player.level();
                    mobs[0] = spawnHusk(level, huskAt, Items.DIAMOND_SWORD, 4.0F);
                    final IronGolem golem = create(level, EntityTypes.IRON_GOLEM, golemAt);
                    // A player-made golem never turns on the player, only on the husk it sees.
                    golem.setPlayerCreated(true);
                    golem.setPersistenceRequired();
                    mobs[1] = spawn(level, golem);
                });
        this.waitForEntity(mobs[0]);
        this.waitForEntity(mobs[1]);
        this.stage(
                "uncredited_kill",
                () -> {
                    this.waitForHuskDeath(GOLEM_X, ACTION_TIMEOUT_TICKS);
                    this.context.waitTicks(PICKUP_DELAY_TICKS);
                    this.waitForDrops(GOLEM_X, Items.DIAMOND_SWORD);
                    this.check(
                            player -> {
                                requireCount(player, Items.DIAMOND_SWORD, 0);
                                require(
                                        player.totalExperience == 0,
                                        "A kill credited to a mob pays the player nothing");
                            });
                });
    }

    private void itemFrame() {
        final BlockPos wall = new BlockPos(FRAME_X, STAND_Y + 1, WALL_Z);
        this.breakEntity(
                "item_frame",
                FRAME_X,
                hangingLook(wall),
                Items.IRON_SWORD,
                level -> {
                    buildWall(level, wall);
                    final ItemFrame frame = new ItemFrame(level, wall.south(), Direction.SOUTH);
                    frame.setItem(new ItemStack(Items.DIAMOND));
                    return frame;
                },
                Map.of(Items.DIAMOND, 1, Items.ITEM_FRAME, 1));
    }

    private void armourStand() {
        final Vec3 standAt = new Vec3(STAND_X + 0.5D, STAND_Y, 2.5D);
        this.breakEntity(
                "armour_stand",
                STAND_X,
                standAt.add(0.0D, 1.0D, 0.0D),
                Items.IRON_SWORD,
                level -> {
                    final ArmorStand stand = new ArmorStand(level, standAt.x, standAt.y, standAt.z);
                    stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                    return stand;
                },
                this::doubleClick,
                Map.of(Items.ARMOR_STAND, 1, Items.IRON_HELMET, 1, Items.DIAMOND_SWORD, 1));
    }

    private void painting() {
        final BlockPos wall = new BlockPos(PAINTING_X, STAND_Y + 1, WALL_Z);
        this.breakEntity(
                "painting",
                PAINTING_X,
                hangingLook(wall),
                Items.IRON_SWORD,
                level -> {
                    buildWall(level, wall);
                    return new Painting(
                            level,
                            wall.south(),
                            Direction.SOUTH,
                            level.registryAccess()
                                    .lookupOrThrow(Registries.PAINTING_VARIANT)
                                    .getOrThrow(PaintingVariants.KEBAB));
                },
                Map.of(Items.PAINTING, 1));
    }

    private void cushion() {
        final Vec3 cushionAt = new Vec3(CUSHION_X + 0.5D, STAND_Y, 2.5D);
        this.breakEntity(
                "cushion",
                CUSHION_X,
                cushionAt.add(0.0D, 0.25D, 0.0D),
                Items.IRON_SWORD,
                level -> {
                    final Cushion cushion = create(level, EntityTypes.CUSHION, cushionAt);
                    cushion.setColor(DyeColor.LIGHT_BLUE);
                    return cushion;
                },
                Map.of(Items.CUSHION.pick(DyeColor.LIGHT_BLUE), 1));
    }

    private void chestBoat() {
        final Vec3 boatAt = new Vec3(BOAT_X + 0.5D, STAND_Y, 2.5D);
        this.breakEntity(
                "chest_boat",
                BOAT_X,
                boatAt.add(0.0D, 0.3D, 0.0D),
                Items.DIAMOND_SWORD,
                level -> {
                    final ChestBoat boat = create(level, EntityTypes.OAK_CHEST_BOAT, boatAt);
                    boat.setItem(0, new ItemStack(Items.EMERALD, 3));
                    return boat;
                },
                Map.of(Items.OAK_CHEST_BOAT, 1, Items.EMERALD, 3));
    }

    private void chestMinecart() {
        final Vec3 cartAt = new Vec3(CART_X + 0.5D, STAND_Y, 2.5D);
        this.breakEntity(
                "chest_cart",
                CART_X,
                cartAt.add(0.0D, 0.35D, 0.0D),
                Items.DIAMOND_SWORD,
                level -> {
                    final MinecartChest cart = create(level, EntityTypes.CHEST_MINECART, cartAt);
                    cart.setItem(0, new ItemStack(Items.EMERALD, 3));
                    return cart;
                },
                Map.of(Items.CHEST_MINECART, 1, Items.EMERALD, 3));
    }

    private void breakEntity(
            final String id,
            final int siteX,
            final Vec3 look,
            final Item weapon,
            final Function<ServerLevel, Entity> build,
            final Map<Item, Integer> drops) {
        this.breakEntity(
                id,
                siteX,
                look,
                weapon,
                build,
                entityId -> this.punchUntilGone(look, entityId),
                drops);
    }

    private void breakEntity(
            final String id,
            final int siteX,
            final Vec3 look,
            final Item weapon,
            final Function<ServerLevel, Entity> build,
            final IntConsumer hit,
            final Map<Item, Integer> drops) {
        final int[] target = new int[1];
        this.prepare(
                siteX,
                NEAR_Z,
                look,
                player -> {
                    target[0] = spawn(player.level(), build.apply(player.level()));
                    player.getInventory().setItem(0, new ItemStack(weapon));
                });
        this.waitForEntity(target[0]);
        this.stage(
                id,
                () -> {
                    hit.accept(target[0]);
                    this.check(
                            player -> {
                                drops.forEach((item, amount) -> requireCount(player, item, amount));
                                requireNoDrops(player.level(), siteBox(siteX));
                            });
                });
    }

    private void tnt() {
        final BlockPos tnt = new BlockPos(TNT_X, STAND_Y, -6);
        final BlockPos chest = tnt.east();
        final Vec3 tntAt = Vec3.atCenterOf(tnt);
        this.prepare(
                TNT_X,
                tnt.getZ() + TNT_LIGHT_DISTANCE,
                BLAST_FOV,
                tntAt,
                player -> {
                    player.level().setBlockAndUpdate(tnt, Blocks.TNT.defaultBlockState());
                    emeraldChest(player.level(), chest);
                    player.getInventory().setItem(0, new ItemStack(Items.FLINT_AND_STEEL));
                });
        this.stage(
                "tnt",
                () -> {
                    ClientGameTestPlayerActions.useOnBlock(this.context, tnt);
                    this.waitForServer(
                            "the player's flint and steel primes the TNT",
                            minecraftServer -> {
                                final List<PrimedTnt> primed = primedTnt(minecraftServer);
                                primed.forEach(
                                        entity ->
                                                entity.setFuse(
                                                        Math.min(
                                                                entity.getFuse(), TNT_FUSE_TICKS)));
                                return !primed.isEmpty();
                            });
                    ClientGameTestPlayerActions.walkAwayFrom(
                            this.context, tntAt, TNT_SAFE_DISTANCE);
                    this.waitForServer(
                            "the blast destroys the chest and no TNT is left",
                            minecraftServer ->
                                    minecraftServer.overworld().getBlockState(chest).isAir()
                                            && primedTnt(minecraftServer).isEmpty());
                    this.check(player -> requireChestDrops(player, siteBox(TNT_X)));
                });
    }

    private static List<PrimedTnt> primedTnt(final MinecraftServer minecraftServer) {
        return minecraftServer.overworld().getEntitiesOfClass(PrimedTnt.class, siteBox(TNT_X));
    }

    private void respawnAnchor() {
        final BlockPos anchor = new BlockPos(ANCHOR_X, STAND_Y, -6);
        final BlockPos chest = anchor.east(2);
        this.prepare(
                ANCHOR_X,
                BLAST_STAND_Z,
                BLAST_FOV,
                Vec3.atCenterOf(anchor),
                player -> {
                    player.level()
                            .setBlockAndUpdate(
                                    anchor,
                                    Blocks.RESPAWN_ANCHOR
                                            .defaultBlockState()
                                            .setValue(RespawnAnchorBlock.CHARGE, 4));
                    emeraldChest(player.level(), chest);
                    resistBlast(player);
                });
        this.emptyHand();
        this.stage(
                "respawn_anchor",
                () -> this.blowUp(Level.OVERWORLD, anchor, chest, siteBox(ANCHOR_X)));
    }

    private void fullInventory() {
        final BlockPos ore = new BlockPos(FULL_X, STAND_Y, 2);
        this.prepare(
                FULL_X,
                NEAR_Z,
                Vec3.atCenterOf(ore),
                player -> {
                    player.level().setBlockAndUpdate(ore, Blocks.DIAMOND_ORE.defaultBlockState());
                    player.getInventory()
                            .setItem(0, efficient(player.level(), Items.DIAMOND_PICKAXE));
                    for (int slot = 1; slot < 36; slot++) {
                        player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                    }
                });
        this.stage(
                "full_inventory",
                () -> {
                    this.mine(ore);
                    this.waitForDrops(FULL_X, Items.DIAMOND);
                    this.check(
                            player -> {
                                final List<ItemEntity> items =
                                        droppedItems(player.level(), siteBox(FULL_X));
                                require(
                                        items.size() == 1
                                                && items.getFirst()
                                                                .position()
                                                                .distanceTo(player.position())
                                                        < 1.0D,
                                        "The diamond that does not fit must lie at the player's"
                                                + " feet: "
                                                + items);
                            });
                    ClientGameTestWaits.holdFor(this.context, BEFORE_MILLIS);
                    this.context.getInput().holdKeyFor(options -> options.keyDown, STEP_BACK_TICKS);
                });
    }

    /** The negative case: with the personal setting off, both drops stay in the world. */
    private void turnedOff() {
        // The chest breaks from the edge of reach, so vanilla does not collect the emeralds.
        final BlockPos chest = new BlockPos(OFF_X + 3, STAND_Y, 2);
        final Vec3 huskAt = new Vec3(OFF_X - 1.5D, STAND_Y, 2.5D);
        final int[] husk = new int[1];
        this.prepare(
                OFF_X,
                NEAR_Z,
                huskAt.add(0.0D, 1.1D, 0.0D),
                player -> {
                    emeraldChest(player.level(), chest);
                    husk[0] = spawnHusk(player.level(), huskAt, Items.IRON_SWORD, 1.0F);
                    player.getInventory().setItem(0, efficient(player.level(), Items.DIAMOND_AXE));
                });
        this.stage(
                "off",
                () -> {
                    this.setTelekinesis(false);
                    ClientGameTestWaits.holdFor(this.context, BEFORE_MILLIS);
                    ClientGameTestPlayerActions.attackEntity(this.context, husk[0]);
                    this.waitForHuskDeath(OFF_X, ACTION_TIMEOUT_TICKS);
                    this.mine(chest);
                    ClientGameTestPlayerActions.lookLevel(
                            this.context, new Vec3(OFF_X + 0.5D, STAND_Y, -10.0D));
                    this.context
                            .getInput()
                            .holdKeyFor(options -> options.keyDown, BOTH_DROPS_STEP_BACK_TICKS);
                    ClientGameTestPlayerActions.lookAt(
                            this.context, new Vec3(OFF_X + 1.0D, STAND_Y + 0.5D, 2.5D));
                    this.context.waitTicks(PICKUP_DELAY_TICKS);
                    this.waitForDrops(OFF_X, Items.CHEST, Items.EMERALD, Items.IRON_SWORD);
                    this.check(
                            player -> {
                                requireCount(player, Items.CHEST, 0);
                                requireCount(player, Items.EMERALD, 0);
                                requireCount(player, Items.IRON_SWORD, 0);
                            });
                });
        this.setTelekinesis(true);
    }

    private void setTelekinesis(final boolean enabled) {
        final String command = "telekinesis " + (enabled ? "enable" : "disable");
        this.context.runOnClient(client -> client.player.connection.sendCommand(command));
        this.waitForServer(
                "/" + command + " changes the player's setting",
                minecraftServer ->
                        TelekinesisPlayerSettings.isEffective(player(minecraftServer)) == enabled);
    }

    private void netherBed() {
        final BlockPos chest = NETHER_BED_FOOT.north().east(2);
        final Vec3 stand = new Vec3(0.5D, NETHER_FLOOR_Y + 1.0D, BLAST_STAND_Z);
        this.check(
                player -> {
                    ClientGameTestScenes.resetPlayer(player);
                    resistBlast(player);
                    ClientGameTestScenes.teleport(
                            player,
                            player.level().getServer().getLevel(Level.NETHER),
                            stand,
                            NORTH,
                            0.0F);
                });
        this.openStage(Level.NETHER, stand, BLAST_FOV);
        this.emptyHand();
        ClientGameTestPlayerActions.lookAtBlock(this.context, NETHER_BED_FOOT);
        this.stage(
                "nether_bed",
                () ->
                        this.blowUp(
                                Level.NETHER,
                                NETHER_BED_FOOT,
                                chest,
                                new AABB(NETHER_BED_FOOT).inflate(16.0D)));
    }

    private void blowUp(
            final ResourceKey<Level> dimension,
            final BlockPos target,
            final BlockPos chest,
            final AABB box) {
        ClientGameTestPlayerActions.useOnBlock(this.context, target);
        this.waitForServer(
                "the blast destroys the chest",
                minecraftServer ->
                        minecraftServer.getLevel(dimension).getBlockState(chest).isAir());
        this.check(player -> requireChestDrops(player, box));
    }

    private void prepare(
            final int siteX,
            final double standZ,
            final Vec3 firstLook,
            final Consumer<ServerPlayer> setUp) {
        this.prepare(siteX, standZ, NORMAL_FOV, firstLook, setUp);
    }

    /** Leaves the player at the stage, already looking at the stage's first target. */
    private void prepare(
            final int siteX,
            final double standZ,
            final int fov,
            final Vec3 firstLook,
            final Consumer<ServerPlayer> setUp) {
        final Vec3 stand = new Vec3(siteX + 0.5D, STAND_Y, standZ);
        final ItemStack hand =
                this.server.computeOnServer(
                        minecraftServer -> {
                            final ServerPlayer player = player(minecraftServer);
                            final ServerLevel level = minecraftServer.overworld();
                            ClientGameTestScenes.resetPlayer(player);
                            droppedItems(level, siteBox(siteX)).forEach(ItemEntity::discard);
                            ClientGameTestScenes.teleport(player, level, stand, NORTH, 0.0F);
                            clearFire(level);
                            setUp.accept(player);
                            return player.getInventory().getItem(0).copy();
                        });
        this.context.waitFor(
                client ->
                        ItemStack.isSameItem(client.player.getInventory().getItem(0), hand)
                                && client.player.totalExperience == 0,
                LOAD_TIMEOUT_TICKS);
        this.openStage(Level.OVERWORLD, stand, fov);
        ClientGameTestPlayerActions.lookAt(this.context, firstLook);
    }

    private void openStage(final ResourceKey<Level> dimension, final Vec3 stand, final int fov) {
        ClientGameTestScenes.waitForArrival(this.context, dimension, stand);
        this.context.runOnClient(
                client -> {
                    client.options.fov().set(fov);
                    client.gui.hud.getChat().clearMessages(false);
                    // The server does not send the selected slot; the stage's tool is in slot 0.
                    client.player.getInventory().setSelectedSlot(0);
                });
        ClientGameTestScenes.waitForTerrain(this.context, RENDER_DISTANCE);
    }

    private void stage(final String name, final Runnable action) {
        CAPTIONS.film(this.context, "telekinesis." + name, action);
    }

    private void check(final Consumer<ServerPlayer> assertions) {
        this.server.runOnServer(minecraftServer -> assertions.accept(player(minecraftServer)));
    }

    private void mine(final BlockPos pos) {
        ClientGameTestScenes.mine(this.context, this.server, pos);
    }

    private void waitForServer(
            final String description, final Predicate<MinecraftServer> condition) {
        ClientGameTestWaits.waitForServer(
                this.context, this.server, condition, ACTION_TIMEOUT_TICKS, description);
    }

    private void waitForDrops(final int siteX, final Item... expected) {
        this.waitForServer(
                List.of(expected) + " lie on the ground",
                minecraftServer -> {
                    final List<ItemEntity> drops =
                            droppedItems(minecraftServer.overworld(), siteBox(siteX));
                    return List.of(expected).stream()
                            .allMatch(
                                    item ->
                                            drops.stream()
                                                    .anyMatch(drop -> drop.getItem().is(item)));
                });
    }

    private void waitForEntity(final int entityId) {
        this.context.waitFor(
                client -> client.level.getEntity(entityId) != null, LOAD_TIMEOUT_TICKS);
    }

    private void waitForHuskDeath(final int siteX, final int timeoutTicks) {
        this.context.waitFor(
                client ->
                        client.level.getEntitiesOfClass(Husk.class, siteBox(siteX)).stream()
                                .allMatch(Husk::isDeadOrDying),
                timeoutTicks);
    }

    /** An armour stand breaks on a second punch within five ticks (ArmorStand.java:330). */
    private void doubleClick(final int entityId) {
        this.punch(entityId);
        this.context.waitTicks(2);
        this.punch(entityId);
        this.context.waitFor(
                client -> client.level.getEntity(entityId) == null, ACTION_TIMEOUT_TICKS);
    }

    private void punchUntilGone(final Vec3 look, final int entityId) {
        for (int punch = 0; punch < MAX_PUNCHES; punch++) {
            this.context.waitFor(
                    client -> client.player.getAttackStrengthScale(0.0F) >= 1.0F,
                    ACTION_TIMEOUT_TICKS);
            ClientGameTestPlayerActions.lookAt(this.context, look);
            this.punch(entityId);
            this.context.waitTicks(3);
            if (this.context.computeOnClient(client -> client.level.getEntity(entityId) == null)) {
                return;
            }
        }
        throw new AssertionError("Entity " + entityId + " survived " + MAX_PUNCHES + " punches");
    }

    private void punch(final int entityId) {
        ClientGameTestPlayerActions.requireLookingAtEntity(this.context, entityId);
        this.context.getInput().pressKey(options -> options.keyAttack);
    }

    private void emptyHand() {
        this.context.runOnClient(
                client -> client.player.getInventory().setSelectedSlot(EMPTY_SLOT));
        this.context.waitTicks(2);
    }

    private static int spawnHusk(
            final ServerLevel level, final Vec3 at, final Item inHand, final float health) {
        final Husk husk = create(level, EntityTypes.HUSK, at);
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.setYHeadRot(0.0F);
        husk.setYBodyRot(0.0F);
        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(inHand));
        husk.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(health, 20.0F));
        husk.setHealth(health);
        return spawn(level, husk);
    }

    private static <T extends Entity> T create(
            final ServerLevel level, final EntityType<T> type, final Vec3 at) {
        final T entity = type.create(level, EntitySpawnReason.COMMAND);
        require(entity != null, "The stage needs its " + type);
        entity.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        return entity;
    }

    private static int spawn(final ServerLevel level, final Entity entity) {
        require(level.addFreshEntity(entity), "The stage's entity must spawn: " + entity);
        return entity.getId();
    }

    private static Vec3 hangingLook(final BlockPos wall) {
        return new Vec3(wall.getX() + 0.5D, wall.getY() + 0.5D, wall.getZ() + 1.03D);
    }

    private static void buildWall(final ServerLevel level, final BlockPos wall) {
        for (int y = -1; y <= 1; y++) {
            level.setBlockAndUpdate(wall.above(y), Blocks.STONE.defaultBlockState());
        }
    }

    private static void clearFire(final ServerLevel level) {
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        STAGE_MIN_X,
                        FLOOR_Y - 4,
                        STAGE_MIN_Z,
                        STAGE_MAX_X,
                        STAND_Y + 3,
                        STAGE_MAX_Z)) {
            if (level.getBlockState(pos).is(Blocks.FIRE)) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void buildStages(final MinecraftServer server) {
        final ServerLevel overworld = server.overworld();
        ClientGameTestScenes.fill(
                overworld,
                new BlockPos(STAGE_MIN_X, FLOOR_Y - 3, STAGE_MIN_Z),
                new BlockPos(STAGE_MAX_X, FLOOR_Y, STAGE_MAX_Z),
                Blocks.STONE.defaultBlockState());
        final BlockPos sapling = new BlockPos(TREE_X, STAND_Y, 0);
        overworld.setBlock(
                sapling.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        require(
                overworld
                        .registryAccess()
                        .lookupOrThrow(Registries.FEATURE)
                        .getOrThrow(TreeFeatures.OAK)
                        .value()
                        .place(
                                overworld,
                                overworld.getChunkSource().getGenerator(),
                                RandomSource.create(4L),
                                sapling),
                "The tree stage's oak must grow");
        buildNetherStage(server.getLevel(Level.NETHER));
        ClientGameTestScenes.holdNoon(server);
    }

    private static void buildNetherStage(final ServerLevel nether) {
        ClientGameTestScenes.fill(
                nether,
                new BlockPos(-10, NETHER_FLOOR_Y - 2, -14),
                new BlockPos(10, NETHER_FLOOR_Y, 9),
                Blocks.STONE.defaultBlockState());
        final BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        for (int x = -8; x <= 8; x += 4) {
            for (int z = -12; z <= 8; z += 4) {
                nether.setBlockAndUpdate(new BlockPos(x, NETHER_FLOOR_Y + 6, z), light);
            }
        }
        final BlockState bed =
                Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        nether.setBlock(
                NETHER_BED_FOOT, bed.setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_CLIENTS);
        nether.setBlock(
                NETHER_BED_FOOT.north(),
                bed.setValue(BedBlock.PART, BedPart.HEAD),
                Block.UPDATE_CLIENTS);
        emeraldChest(nether, NETHER_BED_FOOT.north().east(2));
    }

    private static void resistBlast(final ServerPlayer player) {
        player.addEffect(
                new MobEffectInstance(
                        MobEffects.RESISTANCE,
                        BLAST_RESISTANCE_TICKS,
                        BLAST_RESISTANCE_AMPLIFIER,
                        false,
                        false,
                        false));
    }

    private static ChestBlockEntity placeChest(
            final ServerLevel level, final BlockPos pos, final BlockState state) {
        level.setBlockAndUpdate(pos, state);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            return chest;
        }
        throw new AssertionError("Expected a chest at " + pos);
    }

    private static void emeraldChest(final ServerLevel level, final BlockPos pos) {
        placeChest(level, pos, Blocks.CHEST.defaultBlockState())
                .setItem(0, new ItemStack(Items.EMERALD, 64));
    }

    private static void requireChestDrops(final ServerPlayer player, final AABB box) {
        requireCount(player, Items.EMERALD, 64);
        requireNoDrops(player.level(), box);
    }

    private static void requireExperience(final ServerPlayer player) {
        require(player.totalExperience > 0, "The experience must go to the player");
    }

    private static ItemStack efficient(final ServerLevel level, final Item tool) {
        return enchanted(level, tool, Enchantments.EFFICIENCY, 5);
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
}

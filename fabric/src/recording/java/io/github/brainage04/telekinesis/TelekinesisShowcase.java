package io.github.brainage04.telekinesis;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The showcase film. Each feature is a pair of stages at one site: the same view, tool and input
 * with Telekinesis off, then with it on. The player types the command that switches it, and each
 * stage checks on the server where the drops its caption names ended up.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class TelekinesisShowcase {
    private static final float NORTH = 180.0F;
    private static final double CENTRE_X = 8.5D;

    /** As far back as an item frame can be reached from, so no vanilla drop is picked up. */
    private static final double STAND_Z = 10.9D;

    /** What a container held has no pickup delay (Containers.java:32-46). */
    private static final double CONTAINER_STAND_Z = 11.5D;

    private static final double TNT_STAND_Z = 6.5D;
    private static final double TNT_SAFE_DISTANCE = 7.0D;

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
    private static final long OAK_SEED = 4L;
    private static final double TRUNK_WALK_END_Z = 8.8D;

    /** The gap they leave is high enough to walk into. */
    private static final int LOGS_BROKEN_FROM_OUTSIDE = 3;

    /** The top log of a taller oak is out of reach from under the trunk. */
    private static final int MAX_TREE_LOGS = 7;

    /** Blocks a tick, too slow to see. */
    private static final double STANDING_SPEED = 0.01D;

    private static final int LOOK_DOWN_TICKS = 12;
    private static final int STEP_BACK_TICKS = 7;
    private static final double ARRIVED = 0.01D;
    private static final double AT_YOUR_FEET = 1.0D;
    private static final long STEP_GAP_MILLIS = 400L;
    private static final float LOOK_AROUND_PITCH = 20.0F;
    private static final List<Item> LEAF_DROPS =
            List.of(Items.OAK_SAPLING, Items.STICK, Items.APPLE);
    private static final int EMERALD_STACKS = 9;
    private static final int EMERALDS_A_STACK = 7;

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final int floor;
    private final BlockPos target;
    private final int tickSpeed;
    private Vec3 aim = Vec3.ZERO;
    private int targetId;
    private List<BlockPos> trunk = List.of();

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
                            this.placeOre(player);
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
                        this::mineAndStepBack);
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
                        () -> this.thenStepBack(this::mineTarget),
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
                        () -> this.thenStepBack(this::mineTarget),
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
                        () -> this.thenStepBack(this::mineTarget),
                        this::mineTarget),
                new Pair(
                        "tree",
                        "Felling a tree",
                        "Vanilla behavior (logs and leaf drops fall)",
                        "Logs, then the leaf drops, go straight to you",
                        this::growTree,
                        List.of(),
                        this::fellTreeAndLookAtDrop,
                        this::fellTreeAndOpenInventory),
                new Pair(
                        "mob",
                        "Killing a mob",
                        "Vanilla behavior (its loot drops on the floor)",
                        "Its loot, sword and XP go straight to you",
                        this::spawnHusk,
                        List.of(Drop.exactly(Items.IRON_SWORD, 1)),
                        () -> this.thenStepBack(this::punchTarget),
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
                        () -> this.thenStepBack(this::doubleClick),
                        this::doubleClick),
                new Pair(
                        "painting",
                        "Breaking a painting",
                        "Vanilla behavior (it drops on the floor)",
                        "The painting goes straight to you",
                        this::hangPainting,
                        List.of(Drop.exactly(Items.PAINTING, 1)),
                        () -> this.thenStepBack(this::punchTarget),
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
                        () -> this.thenStepBack(this::doubleClick),
                        this::doubleClick),
                new Pair(
                        "cushion",
                        "Breaking a cushion",
                        "Vanilla behavior (it drops on the floor)",
                        "The cushion goes straight to you",
                        this::placeCushion,
                        List.of(Drop.exactly(Items.CUSHION.pick(DyeColor.LIGHT_BLUE), 1)),
                        () -> this.thenStepBack(this::punchTarget),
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
                        () -> this.thenStepBack(this::punchTarget),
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
                        () -> this.thenStepBack(this::punchTarget),
                        this::punchTarget),
                new Pair(
                        "tnt",
                        "TNT you lit",
                        "Vanilla behavior (the emeralds in the chest scatter)",
                        "The emeralds in the chest go straight to you",
                        this::placeTnt,
                        List.of(
                                Drop.scattered(Items.CHEST, 1),
                                Drop.scattered(Items.EMERALD, EMERALD_STACKS * EMERALDS_A_STACK)),
                        this::lightTnt,
                        this::lightTnt),
                new Pair(
                        "respawn-anchor",
                        "A respawn anchor you set off",
                        "Vanilla behavior (the emeralds in the chest scatter)",
                        "The emeralds in the chest go straight to you",
                        this::placeAnchor,
                        List.of(Drop.scattered(Items.EMERALD, EMERALD_STACKS * EMERALDS_A_STACK)),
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
        ClientGameTestPlayerActions.lookAt(this.context, this.aim);
        ClientGameTestCommands.clearChat(this.context);

        final String id = "telekinesis." + name;
        ClientGameTestStages.markStage(id);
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
        // The fire of a blast goes on burning what it scattered.
        if (!toPlayer && drops.stream().noneMatch(Drop::scattered)) {
            this.server.runOnServer(
                    minecraftServer ->
                            check(
                                    this.reached(player(minecraftServer), drops, false),
                                    id + ": the drops must lie there to the end of the scene"));
        }
        if (this.context.computeOnClient(client -> client.gui.screen() != null)) {
            this.context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        }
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
                                            ? inWorld > 0 && inWorld <= drop.most()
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

    private List<ItemEntity> leafDrops(final ServerPlayer player) {
        return LEAF_DROPS.stream().flatMap(item -> this.dropped(player, item).stream()).toList();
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
        pair.build().accept(player);
        return new Arrival(player.position(), player.getMainHandItem().copy());
    }

    private void placeOre(final ServerPlayer player) {
        player.level().setBlockAndUpdate(this.target, Blocks.DIAMOND_ORE.defaultBlockState());
        hold(player, enchanted(player, Items.DIAMOND_PICKAXE, Enchantments.FORTUNE));
    }

    private void placeChest(final ServerPlayer player) {
        fillChest(
                player.level(),
                this.target,
                new ItemStack(Items.DIAMOND, 3),
                new ItemStack(Items.EMERALD, 12),
                new ItemStack(Items.IRON_INGOT, 16));
        player.teleportTo(CENTRE_X, this.floor, CONTAINER_STAND_Z);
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

    /** Several stacks, so a blast visibly scatters them. */
    private static ItemStack[] emeralds() {
        final ItemStack[] stacks = new ItemStack[EMERALD_STACKS];
        for (int stack = 0; stack < stacks.length; stack++) {
            stacks[stack] = new ItemStack(Items.EMERALD, EMERALDS_A_STACK);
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
        final List<BlockPos> logs = new ArrayList<>();
        for (BlockPos log = this.target;
                level.getBlockState(log).is(Blocks.OAK_LOG);
                log = log.above()) {
            logs.add(log);
        }
        check(
                logs.size() > LOGS_BROKEN_FROM_OUTSIDE && logs.size() <= MAX_TREE_LOGS,
                "The axe must reach every log, and the player walk under the trunk: " + logs);
        this.trunk = List.copyOf(logs);
        hold(player, new ItemStack(Items.DIAMOND_AXE));
    }

    private void spawnHusk(final ServerPlayer player) {
        final Husk husk = this.spawn(player, EntityTypes.HUSK, 1.1D);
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

    /** Builds a wall behind the target and returns the place in front of it at eye level. */
    private BlockPos wall(final ServerLevel level) {
        final BlockPos middle = this.target.north().above();
        for (BlockPos pos :
                BlockPos.betweenClosed(middle.offset(-1, -1, 0), middle.offset(1, 1, 0))) {
            level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        }
        return middle.south();
    }

    private void hang(final ServerPlayer player, final Entity hanging) {
        check(player.level().addFreshEntity(hanging), "The picture must hang");
        this.targetId = hanging.getId();
        this.aim = new Vec3(CENTRE_X, this.floor + 1.5D, this.target.getZ() + 0.03D);
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private void placeArmourStand(final ServerPlayer player) {
        final ArmorStand stand = this.spawn(player, EntityTypes.ARMOR_STAND, 1.0D);
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private void placeCushion(final ServerPlayer player) {
        this.spawn(player, EntityTypes.CUSHION, 0.25D).setColor(DyeColor.LIGHT_BLUE);
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private <T extends Entity & Container> void placeVehicle(
            final ServerPlayer player, final EntityType<T> type) {
        this.spawn(player, type, 0.3D).setItem(0, new ItemStack(Items.EMERALD, 3));
        player.teleportTo(CENTRE_X, this.floor, CONTAINER_STAND_Z);
        hold(player, new ItemStack(Items.DIAMOND_SWORD));
    }

    private <T extends Entity> T spawn(
            final ServerPlayer player, final EntityType<T> type, final double aimHeight) {
        final T entity = type.create(player.level(), EntitySpawnReason.COMMAND);
        check(entity != null, "Could not create " + type);
        final Vec3 at = Vec3.atBottomCenterOf(this.target);
        entity.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        entity.setYHeadRot(0.0F);
        entity.setYBodyRot(0.0F);
        check(player.level().addFreshEntity(entity), "Could not spawn " + type);
        this.targetId = entity.getId();
        this.aim = at.add(0.0D, aimHeight, 0.0D);
        return entity;
    }

    private void placeTnt(final ServerPlayer player) {
        final BlockPos tnt = this.target.north(5);
        player.level().setBlockAndUpdate(tnt, Blocks.TNT.defaultBlockState());
        fillChest(player.level(), tnt.east(), emeralds());
        player.teleportTo(CENTRE_X, this.floor, TNT_STAND_Z);
        this.aim = Vec3.atCenterOf(tnt);
        hold(player, new ItemStack(Items.FLINT_AND_STEEL));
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
        for (BlockPos ground :
                BlockPos.betweenClosed(anchor.offset(-6, -1, -4), anchor.offset(6, -1, 7))) {
            player.level().setBlockAndUpdate(ground, Blocks.OBSIDIAN.defaultBlockState());
        }
        for (int x = -2; x <= 2; x++) {
            player.level()
                    .setBlockAndUpdate(
                            this.target.offset(x, 0, 1), Blocks.ENDER_CHEST.defaultBlockState());
        }
        fillChest(player.level(), anchor.east(2), emeralds());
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

    /** Vanilla drops may roll to the player's feet. */
    private void thenStepBack(final Runnable play) {
        play.run();
        this.context.getInput().holdKeyFor(options -> options.keyDown, STEP_BACK_TICKS);
    }

    private void mineAndLeaveAtTheOre() {
        this.mineTarget();
        final Vec3 ore = Vec3.atCenterOf(this.target);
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

    private void mineAndStepBack() {
        this.mineTarget();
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
        ClientGameTestWaits.holdFor(this.context, STEP_GAP_MILLIS);
        this.context.getInput().holdKeyFor(options -> options.keyDown, STEP_BACK_TICKS);
    }

    private void fellTreeAndLookAtDrop() {
        this.fellTree(
                () ->
                        ClientGameTestWaits.waitForServer(
                                this.context,
                                this.server,
                                minecraftServer ->
                                        !this.dropped(player(minecraftServer), Items.OAK_LOG)
                                                .isEmpty(),
                                ACTION_TIMEOUT_TICKS,
                                "the first log falls to the ground"));
        this.waitForLeaves();
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> {
                    final List<ItemEntity> items = this.leafDrops(player(minecraftServer));
                    return !items.isEmpty() && items.stream().allMatch(Entity::onGround);
                },
                ACTION_TIMEOUT_TICKS,
                "a drop of the leaves lies on the ground");
        final Vec3 nearest =
                this.server.computeOnServer(
                        minecraftServer -> {
                            final ServerPlayer player = player(minecraftServer);
                            return this.leafDrops(player).stream()
                                    .min(Comparator.comparingDouble(player::distanceToSqr))
                                    .orElseThrow()
                                    .position();
                        });
        ClientGameTestPlayerActions.turnTowards(this.context, nearest, LOOK_DOWN_TICKS);
        this.context.getInput().holdKeyFor(options -> options.keyDown, STEP_BACK_TICKS);
        this.server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final int onGround =
                            this.dropped(player, Items.OAK_LOG).stream()
                                    .mapToInt(log -> log.getItem().getCount())
                                    .sum();
                    check(
                            onGround + player.getInventory().countItem(Items.OAK_LOG)
                                    == this.trunk.size(),
                            "Every log falls, and the player picks up only some");
                    check(!this.leafDrops(player).isEmpty(), "A leaf drop still lies there");
                });
    }

    private void fellTreeAndOpenInventory() {
        this.fellTree(() -> {});
        this.waitForLeaves();
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> {
                    final var inventory = player(minecraftServer).getInventory();
                    return inventory.countItem(Items.OAK_LOG) == this.trunk.size()
                            && LEAF_DROPS.stream().mapToInt(inventory::countItem).sum() > 0;
                },
                ACTION_TIMEOUT_TICKS,
                "every log and at least one leaf drop reach the feller");
        this.context.getInput().pressKey(options -> options.keyInventory);
        this.context.waitForScreen(InventoryScreen.class);
    }

    private void fellTree(final Runnable afterFirstLog) {
        fellTrunk(this.context, this.trunk, afterFirstLog);
        ClientGameTestPlayerActions.lookStraightUp(this.context);
        this.type("gamerule random_tick_speed " + LEAF_DECAY_TICK_SPEED);
    }

    private void waitForLeaves() {
        this.context.waitFor(
                client ->
                        client.level
                                .getBlockStates(this.site())
                                .noneMatch(state -> state.is(Blocks.OAK_LEAVES)),
                ACTION_TIMEOUT_TICKS);
    }

    /**
     * Holds the attack key through the whole felling, as a player does: the crosshair moves to each
     * log in turn, and the player walks in under the trunk once the gap is high enough.
     */
    private static void fellTrunk(
            final ClientGameTestContext context,
            final List<BlockPos> logs,
            final Runnable afterFirstLog) {
        ClientGameTestPlayerActions.requireLookingAtBlock(context, logs.getFirst());
        context.getInput().holdKey(options -> options.keyAttack);
        try {
            for (int index = 0; index < logs.size(); index++) {
                if (index == LOGS_BROKEN_FROM_OUTSIDE) {
                    walkUnderTheTrunk(context);
                }
                final BlockPos log = logs.get(index);
                aimAtLog(context, log);
                context.waitFor(
                        client -> client.level.getBlockState(log).isAir(), ACTION_TIMEOUT_TICKS);
                final List<BlockPos> later = logs.subList(index + 1, logs.size());
                check(
                        context.computeOnClient(
                                client ->
                                        later.stream()
                                                .noneMatch(
                                                        next ->
                                                                client.level
                                                                        .getBlockState(next)
                                                                        .isAir())),
                        "The axe broke a log before the crosshair was brought to it");
                if (index == 0) {
                    afterFirstLog.run();
                }
            }
        } finally {
            context.getInput().releaseKey(options -> options.keyAttack);
        }
    }

    /** Ends at rest, because a turn made while walking misses the log overhead. */
    private static void walkUnderTheTrunk(final ClientGameTestContext context) {
        context.getInput().holdKey(options -> options.keyUp);
        try {
            context.waitFor(
                    client -> client.player.position().z() <= TRUNK_WALK_END_Z,
                    ACTION_TIMEOUT_TICKS);
        } finally {
            context.getInput().releaseKey(options -> options.keyUp);
        }
        context.waitFor(
                client -> client.player.getDeltaMovement().horizontalDistance() < STANDING_SPEED,
                ACTION_TIMEOUT_TICKS);
    }

    /**
     * The held axe may break the log before the turn ends. The crosshair was on it then, because
     * nothing else breaks a block (Minecraft.java:1599-1604 in 26.3).
     */
    private static void aimAtLog(final ClientGameTestContext context, final BlockPos log) {
        ClientGameTestPlayerActions.lookAtBlock(context, log);
        if (!context.computeOnClient(client -> client.level.getBlockState(log).isAir())) {
            ClientGameTestPlayerActions.requireLookingAtBlock(context, log);
        }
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
        final BlockPos tnt = this.target.north(5);
        ClientGameTestPlayerActions.useOnBlock(this.context, tnt);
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
        ClientGameTestPlayerActions.walkAwayFrom(
                this.context, Vec3.atCenterOf(tnt), TNT_SAFE_DISTANCE);
        this.waitUntilDestroyed(tnt.east());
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
        this.waitUntilDestroyed(anchor.east(2));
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

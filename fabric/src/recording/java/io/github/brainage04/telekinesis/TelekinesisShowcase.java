package io.github.brainage04.telekinesis;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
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
    private static final int TYPE_VISIBLE_TICKS = 14;
    private static final int COMMAND_SETTLE_TICKS = 4;
    private static final int RESULT_TICKS = 16;
    private static final int PUNCH_TICKS = 3;
    private static final int MAX_PUNCHES = 12;
    // The second punch has to land within five ticks of the first (ArmorStand.java:330).
    private static final int DOUBLE_CLICK_TICKS = 2;
    private static final int TNT_FUSE_TICKS = 50;
    private static final int BLAST_RESISTANCE_TICKS = 1200;
    private static final int BLAST_RESISTANCE_AMPLIFIER = 3;
    private static final int LEAF_DECAY_TICK_SPEED = 300;
    private static final long OAK_SEED = 4L;
    private static final double TRUNK_WALK_END_Z = 8.8D;
    private static final float STRAIGHT_UP_PITCH = -90.0F;
    private static final int LOOK_UP_TICKS = 18;
    private static final float STRAIGHT_DOWN_PITCH = 90.0F;
    private static final int LOOK_DOWN_TICKS = 13;
    private static final int EMERALD_STACKS = 9;
    private static final int LAST_INVENTORY_SLOT = 35;

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final int floor;
    private final BlockPos target;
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
    }

    public static void run(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "Telekinesis recording GameTest",
                server -> {
                    final int floor =
                            server.computeOnServer(
                                    minecraftServer -> {
                                        prepareWorld(minecraftServer);
                                        return minecraftServer
                                                .overworld()
                                                .getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8);
                                    });
                    new TelekinesisShowcase(context, server, floor).film();
                });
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
            this.stage(pair, pair.id() + ".off", pair.off(), "disable", false, pair.drops());
            this.stage(pair, pair.id() + ".on", pair.on(), "enable", true, pair.drops());
        }
        final Pair full =
                new Pair(
                        "full-inventory",
                        "Mining with a full inventory",
                        "Vanilla behavior (the diamond stays at the ore)",
                        "The diamond drops at your feet",
                        player -> {
                            this.placeOre(player);
                            for (int slot = 1; slot <= LAST_INVENTORY_SLOT; slot++) {
                                player.getInventory()
                                        .setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                            }
                        },
                        List.of(Items.DIAMOND),
                        this::mineTarget);
        this.stage(full, full.id() + ".off", full.off(), "disable", false, full.drops());
        final Pair atYourFeet =
                new Pair(
                        full.id(),
                        full.title(),
                        full.off(),
                        full.on(),
                        full.build(),
                        full.drops(),
                        () -> {
                            this.mineTarget();
                            ClientGameTestPlayerActions.turnPitch(
                                    this.context, STRAIGHT_DOWN_PITCH, LOOK_DOWN_TICKS);
                        });
        this.stage(atYourFeet, full.id() + ".on", full.on(), "enable", false, atYourFeet.drops());
        this.server.runOnServer(
                minecraftServer ->
                        check(
                                this.dropped(player(minecraftServer), Items.DIAMOND).stream()
                                        .allMatch(
                                                item ->
                                                        item.distanceTo(player(minecraftServer))
                                                                < 1.5F),
                                "A diamond that does not fit must land at the player's feet"));
        final Pair everyone =
                new Pair(
                        "server",
                        "The switch for the whole server",
                        "Off for everyone: the diamonds drop at the ore",
                        "On for everyone: the diamonds go straight to you",
                        this::placeOre,
                        List.of(Items.DIAMOND),
                        this::mineTarget);
        this.stage(
                everyone,
                "server.off",
                everyone.off(),
                "config enabled disable",
                false,
                everyone.drops());
        this.stage(
                everyone,
                "server.on",
                everyone.on(),
                "config enabled enable",
                true,
                everyone.drops());
    }

    private List<Pair> pairs() {
        return List.of(
                new Pair(
                        "mining",
                        "Mining a block",
                        "Vanilla behavior (the diamonds drop at the ore)",
                        "The diamonds and the XP go straight to you",
                        this::placeOre,
                        List.of(Items.DIAMOND),
                        this::mineTarget),
                new Pair(
                        "chest",
                        "Breaking a chest",
                        "Vanilla behavior (the chest and its stacks drop on the floor)",
                        "The chest and its stacks go straight to you",
                        this::placeChest,
                        List.of(Items.CHEST, Items.DIAMOND, Items.EMERALD, Items.IRON_INGOT),
                        this::mineTarget),
                new Pair(
                        "tree",
                        "Felling a tree",
                        "Vanilla behavior (logs and leaf drops fall around you)",
                        "Logs, then the leaf drops, go straight to you",
                        this::growTree,
                        List.of(),
                        this::fellTree),
                new Pair(
                        "mob",
                        "Killing a mob",
                        "Vanilla behavior (its loot and sword drop on the floor)",
                        "Its loot, sword and XP go straight to you",
                        this::spawnHusk,
                        List.of(Items.IRON_SWORD),
                        this::punchTarget),
                new Pair(
                        "item-frame",
                        "Breaking an item frame",
                        "Vanilla behavior (the diamond and the frame drop on the floor)",
                        "The diamond, then the frame, go straight to you",
                        this::hangFrame,
                        List.of(Items.DIAMOND, Items.ITEM_FRAME),
                        this::punchTarget),
                new Pair(
                        "painting",
                        "Breaking a painting",
                        "Vanilla behavior (the painting drops on the floor)",
                        "The painting goes straight to you",
                        this::hangPainting,
                        List.of(Items.PAINTING),
                        this::punchTarget),
                new Pair(
                        "armour-stand",
                        "Breaking an armour stand",
                        "Vanilla behavior (the stand and its gear drop on the floor)",
                        "The stand and its gear go straight to you",
                        this::placeArmourStand,
                        List.of(Items.ARMOR_STAND, Items.IRON_HELMET, Items.DIAMOND_SWORD),
                        this::breakArmourStand),
                new Pair(
                        "cushion",
                        "Breaking a cushion",
                        "Vanilla behavior (the cushion drops on the floor)",
                        "The cushion goes straight to you",
                        this::placeCushion,
                        List.of(Items.CUSHION.pick(DyeColor.LIGHT_BLUE)),
                        this::punchTarget),
                new Pair(
                        "chest-boat",
                        "Breaking a chest boat",
                        "Vanilla behavior (the boat and its emeralds drop on the floor)",
                        "The boat and its emeralds go straight to you",
                        player -> this.placeVehicle(player, EntityTypes.OAK_CHEST_BOAT),
                        List.of(Items.OAK_CHEST_BOAT, Items.EMERALD),
                        this::punchTarget),
                new Pair(
                        "chest-minecart",
                        "Breaking a chest minecart",
                        "Vanilla behavior (the cart and its emeralds drop on the floor)",
                        "The cart and its emeralds go straight to you",
                        player -> this.placeVehicle(player, EntityTypes.CHEST_MINECART),
                        List.of(Items.CHEST_MINECART, Items.EMERALD),
                        this::punchTarget),
                new Pair(
                        "tnt",
                        "TNT you lit",
                        "Vanilla behavior (the emeralds in the chest scatter)",
                        "The emeralds in the chest go straight to you",
                        this::placeTnt,
                        List.of(Items.EMERALD),
                        this::lightTnt),
                new Pair(
                        "respawn-anchor",
                        "A respawn anchor you set off",
                        "Vanilla behavior (the emeralds in the chest scatter)",
                        "The emeralds in the chest go straight to you",
                        this::placeAnchor,
                        List.of(Items.EMERALD),
                        this::setOffAnchor));
    }

    private void stage(
            final Pair pair,
            final String name,
            final String subtitle,
            final String switched,
            final boolean toPlayer,
            final List<Item> drops) {
        this.server.runOnServer(minecraftServer -> this.arrive(player(minecraftServer), pair));
        this.context.waitTicks(TOOL_NAME_TICKS);
        ClientGameTestWaits.waitForWholeView(this.context, RENDER_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        ClientGameTestPlayerActions.lookAt(this.context, this.aim);
        ClientGameTestCommands.clearChat(this.context);

        final String id = "telekinesis." + name;
        ClientGameTestStages.markStage(id);
        ClientGameTestRecorder.showStep(this.context, id, pair.title(), subtitle);
        final String line = "telekinesis " + switched;
        ClientGameTestStages.hold(
                () -> {
                    ClientGameTestCommands.typeCommand(this.context, line, TYPE_VISIBLE_TICKS);
                    this.context.waitTicks(COMMAND_SETTLE_TICKS);
                });
        final List<String> answers = ClientGameTestCommands.chatLines(this.context);
        final String expected = switched.endsWith("enable") ? "is now enabled" : "is now disabled";
        check(
                answers.stream().anyMatch(answer -> answer.contains(expected)),
                "/" + line + " must succeed, but answered " + answers);

        pair.play().run();
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> this.reached(player(minecraftServer), drops, toPlayer),
                ACTION_TIMEOUT_TICKS,
                id
                        + ": the drops "
                        + drops
                        + (toPlayer ? " reach the player" : " stay in the world"));
        ClientGameTestStages.hold(this.context, RESULT_TICKS);
        ClientGameTestStages.endStage(this.context, id);
    }

    /** Whether every drop is only with the player, or only in the world. */
    private boolean reached(
            final ServerPlayer player, final List<Item> drops, final boolean toPlayer) {
        if (drops.isEmpty()) {
            // Random drops: vanilla may let the player pick all of them up as well.
            return !toPlayer
                    || player.level().getEntitiesOfClass(ItemEntity.class, this.site()).isEmpty();
        }
        return drops.stream()
                .allMatch(
                        item ->
                                (player.getInventory().countItem(item) > 0) == toPlayer
                                        && this.dropped(player, item).isEmpty() == toPlayer);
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
    private void arrive(final ServerPlayer player, final Pair pair) {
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
                    2);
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
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
        player.setHealth(player.getMaxHealth());
        player.removeAllEffects();
        player.clearFire();
        player.teleportTo(level, CENTRE_X, this.floor, STAND_Z, Set.of(), NORTH, 0.0F, true);
        player.setDeltaMovement(Vec3.ZERO);
        this.aim = Vec3.atCenterOf(this.target);
        pair.build().accept(player);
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
            stacks[stack] = new ItemStack(Items.EMERALD, 7);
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
        this.trunk = List.copyOf(logs);
        this.aim = Vec3.atCenterOf(this.target.above());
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
        stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private void placeCushion(final ServerPlayer player) {
        this.spawn(player, EntityTypes.CUSHION, 0.25D).setColor(DyeColor.LIGHT_BLUE);
        hold(player, new ItemStack(Items.IRON_SWORD));
    }

    private <T extends Entity & Container> void placeVehicle(
            final ServerPlayer player, final EntityType<T> type) {
        this.spawn(player, type, 0.3D).setItem(0, new ItemStack(Items.EMERALD, 3));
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
        // Obsidian and ender chests withstand the blast. The chests keep its fire off the player,
        // and no fire settles on them because they are not full blocks.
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
        // Armour would let a player live through the blast; this does it without covering them.
        player.addEffect(
                new MobEffectInstance(
                        MobEffects.RESISTANCE,
                        BLAST_RESISTANCE_TICKS,
                        BLAST_RESISTANCE_AMPLIFIER,
                        false,
                        false,
                        false));
    }

    private void mineTarget() {
        ClientGameTestPlayerActions.mine(this.context, this.target);
    }

    /**
     * Mines the log at eye level, looks down to the one under it, steps into the trunk's place and
     * mines the rest looking straight up, then watches the leaves decay.
     */
    private void fellTree() {
        ClientGameTestPlayerActions.mine(this.context, this.trunk.get(1));
        ClientGameTestPlayerActions.lookAtBlock(this.context, this.trunk.getFirst());
        ClientGameTestPlayerActions.mine(this.context, this.trunk.getFirst());
        ClientGameTestPlayerActions.startPitchTurn(this.context, STRAIGHT_UP_PITCH, LOOK_UP_TICKS);
        this.context.getInput().holdKey(options -> options.keyUp);
        try {
            this.context.waitFor(
                    client -> client.player.getZ() <= TRUNK_WALK_END_Z, ACTION_TIMEOUT_TICKS);
        } finally {
            this.context.getInput().releaseKey(options -> options.keyUp);
        }
        this.context.waitFor(
                client -> client.player.getXRot() == STRAIGHT_UP_PITCH, ACTION_TIMEOUT_TICKS);
        this.context.waitTicks(ClientGameTestPlayerActions.AIM_SETTLE_TICKS);
        final BlockPos top = this.trunk.getLast();
        this.context.getInput().holdKey(options -> options.keyAttack);
        try {
            this.context.waitFor(
                    client -> client.level.getBlockState(top).isAir(), ACTION_TIMEOUT_TICKS);
        } finally {
            this.context.getInput().releaseKey(options -> options.keyAttack);
        }
        this.setTickSpeed(LEAF_DECAY_TICK_SPEED);
        try {
            this.context.waitFor(
                    client ->
                            client.level
                                    .getBlockStates(this.site())
                                    .noneMatch(state -> state.is(Blocks.OAK_LEAVES)),
                    ACTION_TIMEOUT_TICKS);
        } finally {
            this.setTickSpeed(3);
        }
    }

    private void setTickSpeed(final int speed) {
        this.server.runOnServer(
                minecraftServer -> command(minecraftServer, "gamerule random_tick_speed " + speed));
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

    private void breakArmourStand() {
        ClientGameTestPlayerActions.attackEntity(this.context, this.targetId);
        this.context.waitTicks(DOUBLE_CLICK_TICKS);
        ClientGameTestPlayerActions.attackEntity(this.context, this.targetId);
    }

    private void lightTnt() {
        final BlockPos tnt = this.target.north(5);
        ClientGameTestPlayerActions.useOnBlock(this.context, tnt);
        ClientGameTestWaits.waitForServer(
                this.context,
                this.server,
                minecraftServer -> {
                    final List<PrimedTnt> primed =
                            minecraftServer
                                    .overworld()
                                    .getEntitiesOfClass(PrimedTnt.class, this.site());
                    primed.forEach(entity -> entity.setFuse(TNT_FUSE_TICKS));
                    return !primed.isEmpty();
                },
                ACTION_TIMEOUT_TICKS,
                "the flint and steel primes the TNT");
        ClientGameTestPlayerActions.walkAwayFrom(
                this.context, Vec3.atCenterOf(tnt), TNT_SAFE_DISTANCE);
        this.waitUntilDestroyed(tnt.east());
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

    private record Pair(
            String id,
            String title,
            String off,
            String on,
            Consumer<ServerPlayer> build,
            List<Item> drops,
            Runnable play) {}
}

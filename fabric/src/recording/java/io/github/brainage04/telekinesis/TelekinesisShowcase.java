package io.github.brainage04.telekinesis;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.PerformanceOverlayPlacement;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariants;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.player.Inventory;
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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The film of Telekinesis' showcase: every scenario twice, first with Telekinesis off (or, for the
 * kill-credit scenarios, without the game's kill credit), then with it on.
 *
 * <p>Every take plays like a person: the player arrives in the take's bay already looking at the
 * block or entity it acts on, walks with the movement keys, mines and attacks with the held attack
 * key and uses with the use key, within vanilla reach. {@link ClientGameTestPlayerActions} keeps it
 * that way and fails the take when the crosshair is not on the target or the target is out of
 * reach.
 *
 * <p>Each scenario has two identical bays side by side, so the "off" and the "on" take start from
 * the same view. The blocks of every bay are built before the client joins, and so before the
 * recording starts. The take's mobs and decorations are spawned while the player is teleported into
 * its bay, before its caption, which is where the film is cut. Each take checks on the server that
 * the drops went where its caption says, so a take cannot show something its caption does not
 * claim. A take in which the player must get nothing checks once its drops have come to rest, and
 * again after its last filmed tick that nothing reached the inventory.
 */
@SuppressWarnings("UnstableApiUsage")
public final class TelekinesisShowcase {
    private static final int FLOOR_Y = 63;
    private static final int STAND_Y = FLOOR_Y + 1;
    private static final int STAGE_MIN_Z = -16;

    /** The floor runs past where the golem and wolf takes' back-off can carry the player. */
    private static final int STAGE_MAX_Z = 12;

    /** The distance between two bays, wider than a take's drops and blasts reach. */
    private static final int BAY_SPACING = 24;

    private static final int FIRST_BAY_X = -408;

    private static final int MINING = 0;
    private static final int CHEST = 1;
    private static final int TREE = 2;
    private static final int MOB = 3;
    private static final int LAVA = 4;
    private static final int GOLEM = 5;
    private static final int GOLEM_BOTH = 6;
    private static final int SNOW_GOLEM = 7;
    private static final int WOLF = 8;
    private static final int WOLF_BOTH = 9;
    private static final int ITEM_FRAME = 10;
    private static final int ARMOUR_STAND = 11;
    private static final int PAINTING = 12;
    private static final int CUSHION = 13;
    private static final int CHEST_BOAT = 14;
    private static final int CHEST_CART = 15;
    private static final int TNT = 16;
    private static final int ANCHOR = 17;
    private static final int FULL_INVENTORY = 18;
    private static final int OVERWORLD_SCENARIOS = 19;

    private static final int STAGE_MIN_X = bayX(0, false) - 14;
    private static final int STAGE_MAX_X = bayX(OVERWORLD_SCENARIOS - 1, true) + 14;

    /**
     * The gap a drop has to keep from the player's centre along an axis to stay out of its hands:
     * the game hands over a drop whose 0.25 box (EntityTypes.java:576-580) touches the player's box
     * grown by a block (Player.java:459-466) once the drop's pickup delay is over. That delay is
     * ten ticks for most drops (ItemEntity.java:401-402) and none for a container's contents
     * (Containers.java:32-46), so a standoff has to hold wherever the drop comes to rest.
     */
    private static final double PICKUP_REACH = 1.425D;

    /**
     * The farthest a drop slides along one axis when it starts at most 0.625 blocks above the
     * floor: it leaves with under 0.1 blocks a tick sideways (ItemEntity.java:66), and its tick
     * (ItemEntity.java:119-167: gravity 0.04, drag 0.98, stone's friction 0.6 on the ground) stops
     * it within 1.19 blocks. The game has no call that answers how far a drop slides, so the
     * travels here come from stepping that tick by hand and are kept as numbers.
     */
    private static final double FLOOR_DROP_TRAVEL = 1.19D;

    /** The same for a drop that starts up to 1.625 blocks above the floor: a log's or a wall's. */
    private static final double RAISED_DROP_TRAVEL = 1.41D;

    /**
     * The same for a container's contents, which start up to 0.75 above the floor with up to 0.115
     * blocks a tick sideways and up to 0.315 upward, the steepest launch carrying them farthest
     * (Containers.java:32-46).
     */
    private static final double CONTAINER_DROP_TRAVEL = 1.79D;

    /** How far into its block a container's contents start at most (Containers.java:37-39). */
    private static final double CONTAINER_DROP_START = 0.875D;

    /** How far off its block's centre a broken block's drop starts at most (Block.java:412-414). */
    private static final double BLOCK_DROP_SPREAD = 0.25D;

    /**
     * Room left between a take's farthest drop and the player's pickup area. It is small because
     * the hanging decorations' standoff leaves no more under vanilla's entity reach.
     */
    private static final double STANDOFF_SLACK = 0.02D;

    /** The z that keeps a drop which slides as far as {@code farthestLootZ} out of reach. */
    private static double clearOf(final double farthestLootZ) {
        return farthestLootZ + PICKUP_REACH + STANDOFF_SLACK;
    }

    /** The z the player stands at to punch an entity whose loot starts at its feet. */
    private static double standZ(final double targetZ) {
        return clearOf(targetZ + FLOOR_DROP_TRAVEL);
    }

    /** The z the player stands at to break a block on the floor. */
    private static double standZ(final BlockPos block) {
        return clearOf(block.getZ() + 0.5D + BLOCK_DROP_SPREAD + FLOOR_DROP_TRAVEL);
    }

    /**
     * The z the player stands at to break a vehicle whose contents start from the block it stands
     * in (Containers.java:18-19, 32-39).
     */
    private static double containerStandZ(final double vehicleZ) {
        return clearOf(Math.floor(vehicleZ) + CONTAINER_DROP_START + CONTAINER_DROP_TRAVEL);
    }

    /** The shortest gap a painting or a frame needs: a one-block stone wall behind it. */
    private static final int WALL_Z = 1;

    /**
     * Where the player stands to punch a hanging decoration a block up the wall. Its box hangs
     * 0.46875 in front of its block's centre (ItemFrame.java:114-124), and its drops start 0.15
     * further out (HangingEntity.java:120-126). This leaves the box's front face 2.97 blocks from
     * the player's eyes, just inside vanilla's three-block entity reach.
     */
    private static final double HANGING_STAND_Z =
            clearOf(WALL_Z + 1.5D - 0.46875D + 0.15D + RAISED_DROP_TRAVEL);

    /**
     * Where a broken chest stands, and where the player stands to break it: far enough apart that
     * the stacks a chest spills stay outside the player's pickup range.
     */
    private static final int CHEST_Z = 1;

    private static final double CHEST_STAND_Z =
            clearOf(CHEST_Z + CONTAINER_DROP_START + CONTAINER_DROP_TRAVEL);

    /** Where a mob that walks up to the player starts: one and a half blocks in front of it. */
    private static final double ATTACKER_Z = 3.0D;

    /** How far the player backs off from the mob that hit it, out of reach of its drops. */
    private static final double BACK_OFF_DISTANCE = 4.0D;

    /** Vanilla gives a new item 10 ticks before a player may pick it up; wait past that. */
    private static final int PICKUP_DELAY_TICKS = 30;

    /**
     * The pickup delay the game gives most drops (ItemEntity.java:401-402). ItemEntity keeps the
     * delay itself private (ItemEntity.java:51), so a take waits out this default.
     */
    private static final int DROP_PICKUP_DELAY_TICKS = 10;

    /** How close the player stands to the TNT to light it: inside reach, back from the blast. */
    private static final double TNT_LIGHT_DISTANCE = 3.0D;

    /** How far the player steps back from the lit TNT, outside a power-4 blast's damage. */
    private static final double TNT_SAFE_DISTANCE = 7.0D;

    /**
     * Where the player stands to use the anchor and the Nether bed: the far edge of vanilla reach.
     */
    private static final double BLAST_STAND_Z = -1.0D;

    /**
     * How far from the anchor or the bed the player is when the take ends. Using either takes the
     * far edge of vanilla reach, and the fires its blast starts there fill most of the view, so the
     * player backs away from the block, facing it, the way the TNT take's player does.
     */
    private static final double BLAST_WATCH_DISTANCE = 10.0D;

    private static final int BLAST_BLOCK_Z = -6;

    /** The tick a lit TNT is given, so the player can step back before it blows. */
    private static final int TNT_FUSE_TICKS = 60;

    private static final int NETHER_FLOOR_Y = 200;
    private static final int NETHER_OFF_X = -16;
    private static final int NETHER_ON_X = 16;

    /** The longest oak the tree take can fell: its top log has to be inside vanilla reach. */
    private static final int MAX_TREE_LOGS = 7;

    /** Where the player stops walking in, under the trunk, in blocks along z. */
    private static final double TRUNK_STAND_Z = 0.8D;

    /** How far the tree take's player walks forward to stand under the trunk, in blocks. */
    private static final double TREE_WALK_BLOCKS = 1.0D;

    /** Where the tree take starts: right in front of the trunk, one walk from standing under it. */
    private static final double TREE_START_Z = TRUNK_STAND_Z + TREE_WALK_BLOCKS;

    /** The most punches a breakable entity may take before the take fails. */
    private static final int MAX_PUNCHES = 12;

    private static final int RENDER_DISTANCE = 12;

    /** The FOV of every stage. {@link #checkStageView} fails a stage that draws another one. */
    private static final int FILM_FOV = 70;

    /** Ticks the resistance lasts that a real player's armour would have bought. */
    private static final int RESISTANCE_TICKS = 20 * 60;

    private static final int RESISTANCE_AMPLIFIER = 3;

    /**
     * Health that makes each companion take end in one blow: an iron golem's (at least 7.5,
     * IronGolem.java:189-195), a wolf's bite (4, which the husk's 2 armour cuts to 3.936,
     * Zombie.java:148 and CombatRules.java:19-21) and a snowball on a blaze (3, Snowball.java:58).
     * Not vanilla values.
     */
    private static final float GOLEM_VICTIM_HEALTH = 7.0F;

    private static final float GOLEM_VICTIM_AFTER_HIT_HEALTH = 10.0F;
    private static final float WOLF_VICTIM_HEALTH = 3.5F;
    private static final float BLAZE_HEALTH = 3.0F;

    /**
     * The "both" takes' victim: the player hits it and it hits the player, then the companion
     * finishes it. The husk starts on 9 so that the player's diamond sword, 6.888 through the
     * husk's 2 armour (Zombie.java:148, CombatRules.java:19-21), leaves it inside one companion
     * blow: the golem's is 7.38 to 21.16 after the armour (IronGolem.java:192-193) and the wolf's
     * bite 3.936 (Wolf.java:218). Not a vanilla value.
     */
    private static final float BOTH_VICTIM_HEALTH = 9.0F;

    /**
     * A lava victim's health: the "off" husk burns in about a second and a half, the "on" husk
     * outlives the lava until the player's hit and dies soon after it.
     */
    private static final float LAVA_UNHIT_HEALTH = 12.0F;

    private static final float LAVA_HIT_HEALTH = 24.0F;

    /** The loot seeds tried for a blaze that drops its rod. */
    private static final int ROD_SEED_ATTEMPTS = 64;

    private static final int LEAF_DECAY_TICK_SPEED = 300;
    private static final int SETTLE_TICKS = 15;
    private static final int CAPTION_LEAD_TICKS = 6;
    private static final int HOLD_AFTER_END_TICKS = 6;
    private static final int MOB_WINDUP_HOLD_TICKS = 20;

    // Built on the server thread, not in a static field: an ItemStack reads its item's components
    // (ItemStack.java:248-250), which are bound when the server loads its registries
    // (DataComponentInitializers.java:103), and a built-in item holder throws "Components not bound
    // yet" until then (Holder.java:268).
    private static List<ItemStack> chestContents() {
        return List.of(
                new ItemStack(Items.DIAMOND, 3),
                new ItemStack(Items.EMERALD, 12),
                new ItemStack(Items.IRON_INGOT, 16),
                new ItemStack(Items.GOLD_INGOT, 5),
                new ItemStack(Items.GOLDEN_APPLE, 1));
    }

    private static final Map<String, String[]> CAPTIONS = loadCaptions();

    /**
     * How the client draws the world while a take is filmed. Every stage must read the same, or the
     * film's stages look zoomed against each other.
     */
    private record StageView(
            int fov, int guiScale, boolean viewBobbing, CameraType camera, double fovEffectScale) {}

    private static StageView firstStageView;

    /** The oak logs the tree take's first (negative) half mined, or -1 before it ran. */
    private static int firstTreeLogsMined = -1;

    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int ACTION_TIMEOUT_TICKS = 200;

    /** Ticks a block may take to break before the take fails. */
    private static final int BREAK_TIMEOUT_TICKS = 300;

    private static final long BEFORE_MILLIS = 400L;
    private static final long AFTER_MILLIS = 600L;

    /** The pause after the caption before the TNT take's right click: about half a second in. */
    private static final long TNT_USE_DELAY_MILLIS = 400L;

    private TelekinesisShowcase() {}

    public static Properties serverProperties() {
        final Properties serverProperties = ClientGameTestServers.flatServerProperties();
        serverProperties.setProperty("view-distance", Integer.toString(RENDER_DISTANCE));
        return serverProperties;
    }

    /** Builds every bay before the client joins, so none of it is filmed. */
    public static void buildWorld(final TestDedicatedServerContext server) {
        logged(connected -> connected.runOnServer(TelekinesisShowcase::buildStages)).accept(server);
    }

    public static void film(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        logged(connected -> filmScenarios(context, connected)).accept(server);
    }

    private static void filmScenarios(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        firstStageView = null;
        firstTreeLogsMined = -1;
        ClientGameTestStages.allowSettingForTake(
                context,
                "renderDistance",
                "The rehearsal launches at 5 chunks, but the paired bays need 12");
        ClientGameTestRecorder.placePerformanceOverlay(context, PerformanceOverlayPlacement.HIDDEN);
        final boolean previousTelekinesis =
                server.computeOnServer(
                        minecraftServer -> {
                            final boolean enabled = TelekinesisConfigManager.config().enabled();
                            TelekinesisConfigManager.setEnabled(true);
                            TelekinesisPlayerSettings.setEnabled(player(minecraftServer), true);
                            return enabled;
                        });
        context.runOnClient(
                client -> {
                    client.options.renderDistance().set(RENDER_DISTANCE);
                    // The server only sends chunks out to the render distance the client last told
                    // it.
                    client.options.broadcastOptions();
                    // A section that has just been built would fade in over a second; the film
                    // never shows that.
                    client.options.chunkSectionFadeInTime().set(0.0D);
                    // Without occlusion culling every section in range is drawn, so none blinks out
                    // when the player moves.
                    client.smartCull = false;
                    // A new item in the hand shows its name for a while; the shortest setting has
                    // it gone before each take.
                    client.options.notificationDisplayTime().set(0.5D);
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                });
        try {
            for (boolean on : new boolean[] {false, true}) {
                mining(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                chest(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                tree(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                mobKill(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                lavaKill(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                golemKill(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                golemBoth(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                snowGolemKill(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                wolfKill(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                wolfBoth(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                itemFrame(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                armourStand(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                painting(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                cushion(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                chestBoat(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                chestMinecart(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                tnt(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                respawnAnchor(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                fullInventory(context, server, on);
            }
            for (boolean on : new boolean[] {false, true}) {
                netherBed(context, server, on);
            }
        } finally {
            server.runOnServer(
                    minecraftServer -> {
                        TelekinesisConfigManager.setEnabled(previousTelekinesis);
                        TelekinesisPlayerSettings.setEnabled(player(minecraftServer), true);
                    });
            context.runOnClient(
                    client -> {
                        client.options.setCameraType(CameraType.FIRST_PERSON);
                        client.options.fov().set(FILM_FOV);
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

    /**
     * The first "off" take shows the player turning Telekinesis off with its command. Every later
     * take sets the preference while the player is teleported into its bay, and its caption says
     * whether it is on.
     */
    private static void mining(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(MINING, on);
        final BlockPos ore = new BlockPos(siteX, STAND_Y, 2);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(ore),
                        Vec3.atCenterOf(ore),
                        true,
                        player -> player.getInventory().setItem(0, pickaxe(player.level(), true)));
        ClientGameTestPlayerActions.requireLookingAtBlock(context, ore);
        final String id = takeId("mining", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        if (!on) {
            context.runOnClient(
                    client -> client.player.connection.sendCommand("telekinesis disable"));
            ClientGameTestWaits.waitForServer(
                    context,
                    server,
                    minecraftServer ->
                            !TelekinesisPlayerSettings.isEffective(player(minecraftServer)),
                    ACTION_TIMEOUT_TICKS,
                    "/telekinesis disable turns the player's setting off");
            ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        }
        mine(context, server, ore);
        if (on) {
            server.runOnServer(
                    minecraftServer -> {
                        final ServerPlayer player = player(minecraftServer);
                        checkAtLeast(player, Items.DIAMOND, 1);
                        check(
                                player.totalExperience > 0,
                                "The ore's experience must go to the miner");
                        checkNoItemsAt(player.level(), siteX);
                    });
        } else {
            // Counted before the drops rest: the orbs fly to the player within a second
            // (ExperienceOrb.java:155-172).
            server.runOnServer(minecraftServer -> checkOrbsAt(minecraftServer.overworld(), siteX));
            awaitSettledDrops(context, server, siteX);
            server.runOnServer(
                    minecraftServer -> {
                        final ServerPlayer player = player(minecraftServer);
                        checkCount(player, Items.DIAMOND, 0);
                        check(
                                onGround(player.level(), siteX, Items.DIAMOND) > 0,
                                "The diamonds must drop at the ore");
                        checkDropsOutOfPickupRange(player, siteX);
                    });
        }
        endTake(context, server, id, !on, takeStart);
    }

    private static void chest(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(CHEST, on);
        final BlockPos chest = new BlockPos(siteX, STAND_Y, CHEST_Z);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        CHEST_STAND_Z,
                        Vec3.atCenterOf(chest),
                        on,
                        player -> player.getInventory().setItem(0, axe(player.level())));
        ClientGameTestPlayerActions.requireLookingAtBlock(context, chest);
        final String id = takeId("chest", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        mine(context, server, chest);
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final List<ItemStack> expected = new ArrayList<>(chestContents());
                    expected.add(new ItemStack(Items.CHEST));
                    checkDelivered(player, siteX, on, expected);
                });
        endTake(context, server, id, !on, takeStart);
    }

    private static void tree(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(TREE, on);
        final List<BlockPos> logs =
                server.computeOnServer(
                        minecraftServer -> {
                            final ServerLevel level = minecraftServer.overworld();
                            final List<BlockPos> found = new ArrayList<>();
                            final BlockPos.MutableBlockPos cursor =
                                    new BlockPos.MutableBlockPos(siteX, STAND_Y, 0);
                            while (level.getBlockState(cursor).is(Blocks.OAK_LOG)) {
                                found.add(cursor.immutable());
                                cursor.move(Direction.UP);
                            }
                            return List.copyOf(found);
                        });
        check(logs.size() >= 4, "The tree take needs an oak of at least four logs, got " + logs);
        check(
                logs.size() <= MAX_TREE_LOGS,
                "The tree take's oak must be at most "
                        + MAX_TREE_LOGS
                        + " logs tall so its top log is inside vanilla reach, got "
                        + logs.size()
                        + ": "
                        + logs);
        final Vec3 straightAhead =
                new Vec3(siteX + 0.5D, STAND_Y + Avatar.DEFAULT_EYE_HEIGHT, 0.0D);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        TREE_START_Z,
                        straightAhead,
                        on,
                        player -> player.getInventory().setItem(0, axe(player.level())));
        ClientGameTestPlayerActions.requireLookingAtBlock(context, logs.get(1));
        final String id = takeId("tree", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        fellTree(context, siteX, logs);
        server.runOnServer(
                minecraftServer ->
                        command(
                                minecraftServer,
                                "gamerule random_tick_speed " + LEAF_DECAY_TICK_SPEED));
        final AABB canopy = new AABB(siteX - 4, STAND_Y, -4, siteX + 5, STAND_Y + 10, 5);
        try {
            context.waitFor(
                    client ->
                            client.level
                                    .getBlockStates(canopy)
                                    .noneMatch(state -> state.is(Blocks.OAK_LEAVES)),
                    BREAK_TIMEOUT_TICKS);
        } finally {
            server.runOnServer(
                    minecraftServer -> command(minecraftServer, "gamerule random_tick_speed 3"));
        }
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkWholeTreeMined(player, siteX, logs, id, on);
                    if (on) {
                        checkCount(player, Items.OAK_LOG, logs.size());
                        check(
                                leafDropsHeld(player) > 0,
                                "The decayed leaves must pay the feller at least one sapling,"
                                        + " stick or apple");
                        checkNoItemsAt(player.level(), siteX);
                    } else {
                        // The player stands under the tree, so the game hands over the drops that
                        // come to rest inside its pickup area, whether the mod is on or not
                        // (Player.java:452-470, ItemEntity.java:342-357). Every leaf drop of a run
                        // can land in that area (4 of 4 did in a dry run), so the take checks only
                        // that the leaves dropped something, wherever it went.
                        final int leafDrops =
                                leafDropsHeld(player) + leafDropsOnGround(player.level(), siteX);
                        check(
                                leafDrops > 0,
                                "The decayed leaves must drop at least one sapling, stick or apple");
                    }
                });
        endTake(context, server, id, false, takeStart);
    }

    private static final float LOOK_UP_PITCH = -90.0F;
    private static final float LOOK_DOWN_PITCH = 90.0F;

    /**
     * The pace of the film's turns of the view: 160 degrees a second on average, a quick flick of a
     * mouse. Each turn is eased in and out over as many ticks as its angle takes at this pace.
     */
    private static final float LOOK_DEGREES_PER_TICK = 8.0F;

    /**
     * Where the tree take aims at the lowest log, from the log's centre: the lower half of its
     * front face, so the crosshair's ray enters the log well below its top edge.
     */
    private static final Vec3 LOWER_LOG_AIM = new Vec3(0.0D, -0.1D, 0.4D);

    /**
     * The ticks between a double click's two presses, so the key is up for this long between them.
     * An armour stand breaks only when the second punch lands within five ticks of the first
     * (ArmorStand.java:330-339), and a press itself takes a tick (TestInputImpl.java:211-218): with
     * this gap the second press comes four ticks after the first.
     */
    private static final int DOUBLE_CLICK_GAP_TICKS = 3;

    private static void fellTree(
            final ClientGameTestContext context, final int siteX, final List<BlockPos> logs) {
        ClientGameTestPlayerActions.mine(context, logs.get(1));
        final Vec3 eye = new Vec3(siteX + 0.5D, STAND_Y + Avatar.DEFAULT_EYE_HEIGHT, TREE_START_Z);
        easePitchTo(
                context, pitchTowards(eye, Vec3.atCenterOf(logs.getFirst()).add(LOWER_LOG_AIM)));
        ClientGameTestPlayerActions.mine(context, logs.getFirst());
        walkUnderTheTrunk(context);
        easePitchTo(context, LOOK_UP_PITCH);
        context.getInput().holdKey(options -> options.keyAttack);
        try {
            for (BlockPos log : logs.subList(2, logs.size())) {
                ClientGameTestPlayerActions.requireLookingAtBlock(context, log);
                context.waitFor(
                        client -> client.level.getBlockState(log).isAir(), BREAK_TIMEOUT_TICKS);
            }
        } finally {
            context.getInput().releaseKey(options -> options.keyAttack);
        }
    }

    private static void walkUnderTheTrunk(final ClientGameTestContext context) {
        context.getInput().holdKey(options -> options.keyUp);
        try {
            context.waitFor(
                    client -> client.player.position().z() <= TRUNK_STAND_Z, ACTION_TIMEOUT_TICKS);
        } finally {
            context.getInput().releaseKey(options -> options.keyUp);
        }
    }

    private static void easePitchTo(final ClientGameTestContext context, final float pitch) {
        final float from = context.computeOnClient(client -> client.player.getXRot());
        final int ticks = Math.max(1, Mth.ceil(Math.abs(pitch - from) / LOOK_DEGREES_PER_TICK));
        for (int tick = 1; tick <= ticks; tick++) {
            final float eased = Mth.lerp(Mth.smoothstep((float) tick / ticks), from, pitch);
            context.runOnClient(client -> client.player.setXRot(eased));
            context.waitTicks(1);
        }
        context.waitTicks(ClientGameTestPlayerActions.AIM_SETTLE_TICKS);
    }

    private static void mobKill(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(MOB, on);
        final Vec3 huskAt = new Vec3(siteX + 0.5D, STAND_Y, 2.0D);
        final AtomicInteger huskId = new AtomicInteger();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(huskAt.z),
                        huskAt.add(0.0D, 1.1D, 0.0D),
                        on,
                        player -> {
                            huskId.set(spawnHusk(player.level(), huskAt, 1.0F).getId());
                            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                        });
        waitForClientEntity(context, huskId.get());
        ClientGameTestPlayerActions.requireLookingAtEntity(context, huskId.get());
        final String id = takeId("mob", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        ClientGameTestPlayerActions.attackEntity(context, huskId.get());
        waitForDeath(context, server, huskId.get());
        server.runOnServer(minecraftServer -> checkExperience(player(minecraftServer), siteX, on));
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(new ItemStack(Items.IRON_SWORD))));
        endTake(context, server, id, !on, takeStart);
    }

    /**
     * Lava kills a husk in its basin. Without the player's hit the game credits nobody, so the loot
     * stays where it fell, and the game drops no experience (LivingEntity.java:1529-1536). With the
     * player's hit inside the game's 100 ticks the game credits the player
     * (LivingEntity.java:1984-1987), so the loot is the player's. Telekinesis is on in both takes.
     * The husk holds a netherite sword because a fire-resistant item takes no damage in lava
     * (Items.java:1684, ItemEntity.java:296), so the "off" take's sword stays visible in the basin.
     */
    private static void lavaKill(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean hit) {
        final int siteX = bayX(LAVA, hit);
        final Vec3 huskAt = new Vec3(siteX + 0.5D, STAND_Y, 2.5D);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(huskAt.z),
                        huskAt.add(0.0D, 1.1D, 0.0D),
                        true,
                        player ->
                                player.getInventory()
                                        .setItem(0, new ItemStack(Items.DIAMOND_SWORD)));
        // The lava burns the husk from the spawn, and the off take's husk dies in about 1.5 s
        // of it, so the husk is fire-immune until the take starts: a slow host's client then
        // never shows the take a husk the lava has already killed.
        final AtomicReference<Husk> husk = new AtomicReference<>();
        server.runOnServer(
                minecraftServer -> {
                    final Husk spawned =
                            spawnHusk(
                                    minecraftServer.overworld(),
                                    huskAt,
                                    Items.NETHERITE_SWORD,
                                    hit ? LAVA_HIT_HEALTH : LAVA_UNHIT_HEALTH);
                    spawned.addEffect(
                            new MobEffectInstance(
                                    MobEffects.FIRE_RESISTANCE,
                                    LOAD_TIMEOUT_TICKS,
                                    0,
                                    false,
                                    false));
                    husk.set(spawned);
                });
        final int huskId = server.computeOnServer(minecraftServer -> husk.get().getId());
        waitForClientEntity(context, huskId);
        // No crosshair guard here: the client's hit result lags its entity list, so it can still be
        // the wall behind the husk. The hit take's attackEntity guards the crosshair once the hold
        // has let the client catch up, and the off take never attacks.
        final String id = takeId("lava", hit);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        // The burn begins with the take, so every host films the same one.
        server.runOnServer(minecraftServer -> husk.get().removeEffect(MobEffects.FIRE_RESISTANCE));
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        if (hit) {
            ClientGameTestPlayerActions.attackEntity(context, huskId);
            awaitPlayerHit(context, server, husk.get());
        }
        waitForDeath(context, server, huskId);
        if (!hit) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    if (hit) {
                        check(
                                husk.get().getKillCredit() == player,
                                "The game must credit the player's hit");
                        checkCount(player, Items.NETHERITE_SWORD, 1);
                        check(
                                player.totalExperience > 0,
                                "A kill the game credits after the player's hit pays its"
                                        + " experience");
                        checkNoItemsAt(player.level(), siteX);
                    } else {
                        check(
                                husk.get().getKillCredit() == null,
                                "The game must credit nobody with the lava's kill");
                        checkCount(player, Items.NETHERITE_SWORD, 0);
                        check(
                                onGround(player.level(), siteX, Items.NETHERITE_SWORD) == 1,
                                "The husk's sword must stay where it fell");
                        check(
                                orbsAt(player.level(), siteX) == 0,
                                "A kill nobody is credited with drops no experience");
                    }
                });
        endTake(context, server, id, !hit, takeStart);
    }

    /**
     * An iron golem's blow kills the husk. Without the player's hit the game credits the golem, as
     * when the husk hit the player first (a mob's hit on a player gives the player no credit,
     * Mob.java:1395), so the loot stays and no experience drops. With the player's hit first the
     * game credits the player, and the loot and experience are the player's.
     */
    private static void golemKill(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean hit) {
        final int siteX = bayX(GOLEM, hit);
        final Vec3 huskAt = new Vec3(siteX + 0.5D, STAND_Y, hit ? 2.5D : ATTACKER_Z);
        final Vec3 golemAt =
                hit ? new Vec3(siteX + 2.5D, STAND_Y, 1.5D) : new Vec3(siteX + 2.0D, STAND_Y, 3.0D);
        final AtomicReference<Husk> husk = new AtomicReference<>();
        final AtomicReference<IronGolem> golem = new AtomicReference<>();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(huskAt.z),
                        huskAt.add(0.0D, 1.1D, 0.0D),
                        true,
                        player -> {
                            final ServerLevel level = player.level();
                            husk.set(
                                    spawnHusk(
                                            level,
                                            huskAt,
                                            hit
                                                    ? GOLEM_VICTIM_AFTER_HIT_HEALTH
                                                    : GOLEM_VICTIM_HEALTH));
                            husk.get().setTarget(player);
                            golem.set(spawnGolem(level, golemAt));
                            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                            giveResistance(player);
                        });
        final int huskId = server.computeOnServer(minecraftServer -> husk.get().getId());
        waitForClientEntity(context, huskId);
        waitForClientEntity(
                context, server.computeOnServer(minecraftServer -> golem.get().getId()));
        ClientGameTestPlayerActions.requireLookingAtEntity(context, huskId);
        final String id = takeId("golem", hit);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        if (hit) {
            ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
            ClientGameTestPlayerActions.attackEntity(context, huskId);
            awaitPlayerHit(context, server, husk.get());
            wake(server, golem.get());
        } else {
            wake(server, husk.get());
            awaitHitThenBackOff(context, server, husk, golem.get());
        }
        waitForDeath(context, server, huskId);
        if (!hit) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    if (hit) {
                        check(
                                husk.get().getKillCredit() == player,
                                "The game must credit the player's hit, not the golem's blow");
                        checkCount(player, Items.IRON_SWORD, 1);
                        check(
                                player.totalExperience > 0,
                                "The golem's kill after the player's hit pays its experience");
                        checkNoItemsAt(player.level(), siteX);
                    } else {
                        check(
                                husk.get().getKillCredit() == golem.get(),
                                "The game must credit the golem");
                        checkCount(player, Items.IRON_SWORD, 0);
                        check(
                                onGround(player.level(), siteX, Items.IRON_SWORD) == 1,
                                "The husk's sword must stay where it fell");
                        checkDropsOutOfPickupRange(player, siteX);
                        check(
                                orbsAt(player.level(), siteX) == 0,
                                "A kill the game credits to the golem drops no experience");
                    }
                });
        endTake(context, server, id, !hit, takeStart);
    }

    /**
     * A snow golem's snowball finishes a blaze. A snowball damages only a blaze (Snowball.java:58),
     * so a blaze is the one mob a snow golem can kill. Without the player's punch the game credits
     * the snow golem, and the blaze's only loot pool is gated on killed_by_player
     * (VanillaEntityLoot.java:58-68), so nothing drops and no experience is paid. With the punch
     * first the game credits the player, and the rod and the experience come to them. The "off"
     * take therefore shows the game's own answer: a kill the game credits to a snow golem leaves
     * nothing behind.
     */
    private static void snowGolemKill(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean hit) {
        final int siteX = bayX(SNOW_GOLEM, hit);
        final Vec3 blazeAt = new Vec3(siteX + 0.5D, STAND_Y, 2.5D);
        // Beside the blaze, not behind it: the snow golem stays out of the crosshair's ray to the
        // blaze and inside the 102-degree frame at FOV 70 (Projection.java:71). Its first snowball
        // comes after its 20-tick wind-up (SnowGolem.java:56), well inside the player's 100-tick
        // record (LivingEntity.java:1368, :484-487).
        final Vec3 snowGolemAt = new Vec3(siteX + 2.5D, STAND_Y, 2.5D);
        final AtomicReference<Blaze> blaze = new AtomicReference<>();
        final AtomicReference<SnowGolem> snowGolem = new AtomicReference<>();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(blazeAt.z),
                        blazeAt.add(0.0D, 0.9D, 0.0D),
                        true,
                        player -> {
                            final ServerLevel level = player.level();
                            final SnowGolem thrower =
                                    EntityTypes.SNOW_GOLEM.create(level, EntitySpawnReason.COMMAND);
                            check(thrower != null, "The snow golem take needs its snow golem");
                            thrower.setNoAi(true);
                            thrower.setPersistenceRequired();
                            thrower.snapTo(
                                    snowGolemAt.x, snowGolemAt.y, snowGolemAt.z, 90.0F, 0.0F);
                            check(level.addFreshEntity(thrower), "The snow golem must spawn");
                            snowGolem.set(thrower);
                            blaze.set(spawnBlaze(level, player, thrower, blazeAt, hit));
                        });
        final int blazeId = server.computeOnServer(minecraftServer -> blaze.get().getId());
        waitForClientEntity(context, blazeId);
        emptyHand(context);
        ClientGameTestPlayerActions.requireLookingAtEntity(context, blazeId);
        final String id = takeId("snow_golem", hit);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        if (hit) {
            ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
            ClientGameTestPlayerActions.attackEntity(context, blazeId);
            awaitPlayerHit(context, server, blaze.get());
        }
        wake(server, snowGolem.get());
        waitForDeath(context, server, blazeId);
        context.waitTicks(PICKUP_DELAY_TICKS);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    if (hit) {
                        check(
                                blaze.get().getKillCredit() == player,
                                "The game must credit the player's punch");
                        checkCount(player, Items.BLAZE_ROD, 1);
                        check(
                                player.totalExperience > 0,
                                "The blaze's experience must go to the player");
                        checkNoItemsAt(player.level(), siteX);
                    } else {
                        check(
                                blaze.get().getKillCredit() == snowGolem.get(),
                                "The game must credit the snow golem");
                        checkNoItemsAt(player.level(), siteX);
                        check(
                                orbsAt(player.level(), siteX) == 0,
                                "A kill the game credits to the snow golem drops no experience");
                        check(player.totalExperience == 0, "The player gets no experience");
                    }
                });
        endTake(context, server, id, !hit, takeStart);
    }

    /**
     * The husk hits the player, and the player's tamed wolf, which takes on whatever last hurt its
     * owner (OwnerHurtByTargetGoal.java:23-35), kills it. The game credits a tamed wolf's kill to
     * its owner (LivingEntity.java:1369-1371), so Telekinesis decides where the loot goes.
     */
    private static void wolfKill(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(WOLF, on);
        final Vec3 huskAt = new Vec3(siteX + 0.5D, STAND_Y, ATTACKER_Z);
        final Vec3 wolfAt = new Vec3(siteX + 1.8D, STAND_Y, 4.0D);
        final AtomicReference<Husk> husk = new AtomicReference<>();
        final AtomicReference<Wolf> wolf = new AtomicReference<>();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(huskAt.z),
                        huskAt.add(0.0D, 1.1D, 0.0D),
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            husk.set(spawnHusk(level, huskAt, WOLF_VICTIM_HEALTH));
                            husk.get().setTarget(player);
                            final Wolf pet =
                                    EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
                            check(pet != null, "The wolf take needs its wolf");
                            pet.tame(player);
                            // OwnerHurtByTargetGoal.java:24: a sitting wolf does not defend its
                            // owner.
                            pet.setOrderedToSit(false);
                            pet.setInSittingPose(false);
                            pet.setNoAi(true);
                            pet.setPersistenceRequired();
                            pet.snapTo(wolfAt.x, wolfAt.y, wolfAt.z, 180.0F, 0.0F);
                            check(level.addFreshEntity(pet), "The wolf must spawn");
                            wolf.set(pet);
                            giveResistance(player);
                        });
        final int huskId = server.computeOnServer(minecraftServer -> husk.get().getId());
        waitForClientEntity(context, huskId);
        waitForClientEntity(context, server.computeOnServer(minecraftServer -> wolf.get().getId()));
        ClientGameTestPlayerActions.requireLookingAtEntity(context, huskId);
        final String id = takeId("wolf", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        wake(server, husk.get());
        awaitHitThenBackOff(context, server, husk, wolf.get());
        waitForDeath(context, server, huskId);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    check(
                            husk.get().getKillCredit() == player,
                            "The game must credit the wolf's kill to its owner");
                    checkExperience(player, siteX, on);
                });
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(new ItemStack(Items.IRON_SWORD))));
        endTake(context, server, id, !on, takeStart);
    }

    /**
     * The "both" case: the player hits the husk, the husk hits the player, and the golem finishes
     * it. Only a player's blow or a tame wolf's sets the player's kill credit
     * (LivingEntity.java:1365-1379), so nothing the husk does to the player touches it, and the
     * husk takes no other blow before the golem's: the record runs only by time
     * (LivingEntity.java:484-487). The game credits the player in both takes and only Telekinesis
     * decides where the loot goes.
     */
    private static void golemBoth(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(GOLEM_BOTH, on);
        final Vec3 huskAt = new Vec3(siteX + 0.5D, STAND_Y, ATTACKER_Z);
        // Beside the husk, not behind it: the golem stays out of the crosshair's ray to the husk
        // and inside the 102-degree frame at FOV 70 (Projection.java:71), and its melee reach
        // still lands (Mob.java:117, :1358-1377).
        final Vec3 golemAt = new Vec3(siteX + 2.0D, STAND_Y, 3.0D);
        final AtomicReference<Husk> husk = new AtomicReference<>();
        final AtomicReference<IronGolem> golem = new AtomicReference<>();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(huskAt.z),
                        huskAt.add(0.0D, 1.1D, 0.0D),
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            husk.set(spawnHusk(level, huskAt, BOTH_VICTIM_HEALTH));
                            husk.get().setTarget(player);
                            golem.set(spawnGolem(level, golemAt));
                            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                            giveResistance(player);
                        });
        final int huskId = server.computeOnServer(minecraftServer -> husk.get().getId());
        waitForClientEntity(context, huskId);
        waitForClientEntity(
                context, server.computeOnServer(minecraftServer -> golem.get().getId()));
        ClientGameTestPlayerActions.requireLookingAtEntity(context, huskId);
        final String id = takeId("golem_both", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        ClientGameTestPlayerActions.attackEntity(context, huskId);
        awaitPlayerHit(context, server, husk.get());
        wake(server, husk.get());
        awaitMobHit(context, server, husk.get());
        server.runOnServer(
                minecraftServer -> {
                    husk.get().setNoAi(true);
                    husk.get().getNavigation().stop();
                });
        final Vec3 hitFrom = server.computeOnServer(minecraftServer -> husk.get().position());
        backOffFrom(context, hitFrom, BACK_OFF_DISTANCE);
        awaitLiveCredit(server, husk.get());
        aimFinisherAt(server, golem.get(), husk.get());
        wake(server, golem.get());
        waitForDeath(context, server, huskId);
        // Counted before the drops rest: the orbs fly to the player within a second
        // (ExperienceOrb.java:155-172).
        server.runOnServer(minecraftServer -> checkExperience(player(minecraftServer), siteX, on));
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    check(
                            husk.get().getKillCredit() == player,
                            "The husk's own hit must not take the kill from the player");
                    checkDelivered(player, siteX, on, List.of(new ItemStack(Items.IRON_SWORD)));
                });
        endTake(context, server, id, !on, takeStart);
    }

    /**
     * The "both" case for the wolf: the player hits the husk, the husk hits the player, and the
     * player's wolf finishes it. The wolf's own blow is what makes the kill its owner's
     * (LivingEntity.java:1369-1371), so the game credits the player in both takes whatever the
     * player's earlier hit did.
     */
    private static void wolfBoth(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(WOLF_BOTH, on);
        final Vec3 huskAt = new Vec3(siteX + 0.5D, STAND_Y, ATTACKER_Z);
        // Beside the husk, not behind it: the wolf stays out of the crosshair's ray to the husk
        // and inside the 102-degree frame at FOV 70 (Projection.java:71). It spawns just outside
        // its bite's reach (Mob.java:117, :1358-1377) and walks in before it bites.
        final Vec3 wolfAt = new Vec3(siteX + 1.8D, STAND_Y, 4.0D);
        final AtomicReference<Husk> husk = new AtomicReference<>();
        final AtomicReference<Wolf> wolf = new AtomicReference<>();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(huskAt.z),
                        huskAt.add(0.0D, 1.1D, 0.0D),
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            husk.set(spawnHusk(level, huskAt, BOTH_VICTIM_HEALTH));
                            husk.get().setTarget(player);
                            final Wolf pet =
                                    EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
                            check(pet != null, "The wolf take needs its wolf");
                            pet.tame(player);
                            pet.setOrderedToSit(false);
                            pet.setInSittingPose(false);
                            pet.setNoAi(true);
                            pet.setPersistenceRequired();
                            pet.snapTo(wolfAt.x, wolfAt.y, wolfAt.z, 180.0F, 0.0F);
                            check(level.addFreshEntity(pet), "The wolf must spawn");
                            wolf.set(pet);
                            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                            giveResistance(player);
                        });
        final int huskId = server.computeOnServer(minecraftServer -> husk.get().getId());
        waitForClientEntity(context, huskId);
        waitForClientEntity(context, server.computeOnServer(minecraftServer -> wolf.get().getId()));
        ClientGameTestPlayerActions.requireLookingAtEntity(context, huskId);
        final String id = takeId("wolf_both", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        ClientGameTestPlayerActions.attackEntity(context, huskId);
        awaitPlayerHit(context, server, husk.get());
        wake(server, husk.get());
        awaitMobHit(context, server, husk.get());
        server.runOnServer(
                minecraftServer -> {
                    husk.get().setNoAi(true);
                    husk.get().getNavigation().stop();
                });
        final Vec3 hitFrom = server.computeOnServer(minecraftServer -> husk.get().position());
        backOffFrom(context, hitFrom, BACK_OFF_DISTANCE);
        aimFinisherAt(server, wolf.get(), husk.get());
        wake(server, wolf.get());
        waitForDeath(context, server, huskId);
        // Counted before the drops rest: the orbs fly to the player within a second
        // (ExperienceOrb.java:155-172).
        server.runOnServer(minecraftServer -> checkExperience(player(minecraftServer), siteX, on));
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkDelivered(player, siteX, on, List.of(new ItemStack(Items.IRON_SWORD)));
                });
        endTake(context, server, id, !on, takeStart);
    }

    /**
     * Waits for the husk's hit to land on the player, backs the player off as a player would, and
     * only then frees {@code finishers}. The husk stops chasing once its hit is in, and the mob
     * that finishes it stays asleep until the player is out of reach of the husk's loot: one blow
     * kills the husk, so a finisher freed earlier kills it at the player's feet.
     *
     * <p>The player already faces the husk, so the back key carries it away from the husk and the
     * crosshair stays on it: the camera does not move during the take.
     */
    private static void awaitHitThenBackOff(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final AtomicReference<Husk> husk,
            final Mob... finishers) {
        awaitMobHit(context, server, husk.get());
        server.runOnServer(
                minecraftServer -> {
                    husk.get().setNoAi(true);
                    husk.get().getNavigation().stop();
                });
        final Vec3 hitFrom = server.computeOnServer(minecraftServer -> husk.get().position());
        backOffFrom(context, hitFrom, BACK_OFF_DISTANCE);
        wake(server, finishers);
    }

    /**
     * Waits for {@code mob}'s blow to land on the player. Only a player's blow or a tame wolf's
     * sets the player's kill credit (LivingEntity.java:1365-1379), so a hit the player took does
     * not take the kill away from the player's own earlier hit.
     */
    private static void awaitMobHit(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Mob mob) {
        ClientGameTestStages.hold(context, MOB_WINDUP_HOLD_TICKS);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> {
                    check(!mob.isDeadOrDying(), "The mob died before its hit landed on the player");
                    return player(minecraftServer).getLastHurtByMob() == mob;
                },
                ACTION_TIMEOUT_TICKS,
                "the mob's hit lands on the player");
    }

    /**
     * Points {@code finisher} at {@code victim} before it wakes, so its first blow comes within a
     * few ticks. Left to pick its own target it spends the game's 100-tick player record on target
     * selection and pathing, and the take then films the companion's kill instead of the player's.
     */
    private static void aimFinisherAt(
            final TestDedicatedServerContext server,
            final Mob finisher,
            final LivingEntity victim) {
        server.runOnServer(minecraftServer -> finisher.setTarget(victim));
    }

    /**
     * Checks the game's player record on {@code victim} is still live before the companion is
     * freed: it lasts 100 ticks from the player's hit (LivingEntity.java:1368, :484-487). The
     * take's own {@code getKillCredit} check is what catches a record that expires during the
     * companion's approach.
     */
    private static void awaitLiveCredit(
            final TestDedicatedServerContext server, final LivingEntity victim) {
        server.runOnServer(
                minecraftServer ->
                        check(
                                victim.getLastHurtByPlayerMemoryTime() > 0,
                                "The player's kill credit expired before the companion's blow"));
    }

    /**
     * Steps back from {@code point} with the back key until the player is {@code distance} blocks
     * away, without turning the camera: the player already faces the point, so the back key moves
     * it away from there.
     */
    private static void backOffFrom(
            final ClientGameTestContext context, final Vec3 point, final double distance) {
        context.getInput().holdKey(options -> options.keyDown);
        try {
            context.waitFor(
                    client -> horizontalDistance(client.player.position(), point) > distance,
                    ACTION_TIMEOUT_TICKS);
        } finally {
            context.getInput().releaseKey(options -> options.keyDown);
        }
    }

    private static double horizontalDistance(final Vec3 from, final Vec3 to) {
        final double dx = to.x - from.x;
        final double dz = to.z - from.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void itemFrame(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(ITEM_FRAME, on);
        final BlockPos frameAt = new BlockPos(siteX, STAND_Y + 1, WALL_Z).south();
        final Vec3 frameLook = new Vec3(siteX + 0.5D, STAND_Y + 1.5D, frameAt.getZ() + 0.03D);
        final AtomicInteger frameId = new AtomicInteger();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        HANGING_STAND_Z,
                        frameLook,
                        on,
                        player -> {
                            final ItemFrame frame =
                                    new ItemFrame(player.level(), frameAt, Direction.SOUTH);
                            frame.setItem(new ItemStack(Items.DIAMOND));
                            check(
                                    player.level().addFreshEntity(frame),
                                    "The frame take needs its item frame");
                            frameId.set(frame.getId());
                            player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                        });
        waitForClientEntity(context, frameId.get());
        ClientGameTestPlayerActions.requireLookingAtEntity(context, frameId.get());
        final String id = takeId("item_frame", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        punchUntilGone(context, frameId.get());
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(
                                        new ItemStack(Items.DIAMOND),
                                        new ItemStack(Items.ITEM_FRAME))));
        endTake(context, server, id, !on, takeStart);
    }

    private static void armourStand(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(ARMOUR_STAND, on);
        // Three quarters into its block: its drops start from the block's centre
        // (ArmorStand.java:401, 412), and its box comes a quarter block nearer the player.
        final Vec3 standAt = new Vec3(siteX + 0.5D, STAND_Y, 2.75D);
        final AtomicInteger standId = new AtomicInteger();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        // The helmet and the sword fall from the block above (ArmorStand.java:412).
                        clearOf(
                                Math.floor(standAt.z)
                                        + 0.5D
                                        + BLOCK_DROP_SPREAD
                                        + RAISED_DROP_TRAVEL),
                        standAt.add(0.0D, 1.0D, 0.0D),
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            final ArmorStand stand =
                                    new ArmorStand(level, standAt.x, standAt.y, standAt.z);
                            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                            stand.setItemSlot(
                                    EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                            check(
                                    level.addFreshEntity(stand),
                                    "The stand take needs its armour stand");
                            standId.set(stand.getId());
                            player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                        });
        waitForClientEntity(context, standId.get());
        ClientGameTestPlayerActions.requireLookingAtEntity(context, standId.get());
        final String id = takeId("armour_stand", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        // An armour stand breaks on the second punch, which has to land within five ticks of the
        // first (ArmorStand.java:330), so a player double-clicks it.
        ClientGameTestPlayerActions.attackEntity(context, standId.get());
        context.waitTicks(DOUBLE_CLICK_GAP_TICKS);
        ClientGameTestPlayerActions.attackEntity(context, standId.get());
        context.waitFor(
                client -> client.level.getEntity(standId.get()) == null, ACTION_TIMEOUT_TICKS);
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(
                                        new ItemStack(Items.ARMOR_STAND),
                                        new ItemStack(Items.IRON_HELMET),
                                        new ItemStack(Items.DIAMOND_SWORD))));
        endTake(context, server, id, !on, takeStart);
    }

    private static void painting(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(PAINTING, on);
        final BlockPos paintingAt = new BlockPos(siteX, STAND_Y + 1, WALL_Z).south();
        final Vec3 paintingLook = new Vec3(siteX + 0.5D, STAND_Y + 1.5D, paintingAt.getZ() + 0.03D);
        final AtomicInteger paintingId = new AtomicInteger();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        HANGING_STAND_Z,
                        paintingLook,
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            final Painting picture =
                                    new Painting(
                                            level,
                                            paintingAt,
                                            Direction.SOUTH,
                                            level.registryAccess()
                                                    .lookupOrThrow(Registries.PAINTING_VARIANT)
                                                    .getOrThrow(PaintingVariants.KEBAB));
                            check(
                                    level.addFreshEntity(picture),
                                    "The painting take needs its painting");
                            paintingId.set(picture.getId());
                            player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                        });
        waitForClientEntity(context, paintingId.get());
        ClientGameTestPlayerActions.requireLookingAtEntity(context, paintingId.get());
        final String id = takeId("painting", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        punchUntilGone(context, paintingId.get());
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(new ItemStack(Items.PAINTING))));
        endTake(context, server, id, !on, takeStart);
    }

    private static void cushion(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(CUSHION, on);
        final Vec3 cushionAt = new Vec3(siteX + 0.5D, STAND_Y, 2.5D);
        final AtomicInteger cushionId = new AtomicInteger();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(cushionAt.z),
                        // The middle of the cushion's 0.25-high box: its top edge is out of the
                        // three-block aim from the take's standoff.
                        cushionAt.add(0.0D, 0.125D, 0.0D),
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            final Cushion cushion =
                                    EntityTypes.CUSHION.create(level, EntitySpawnReason.COMMAND);
                            check(cushion != null, "The cushion take needs its cushion");
                            cushion.setColor(DyeColor.LIGHT_BLUE);
                            cushion.snapTo(cushionAt.x, cushionAt.y, cushionAt.z, 0.0F, 0.0F);
                            check(level.addFreshEntity(cushion), "The cushion must spawn");
                            cushionId.set(cushion.getId());
                            player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                        });
        waitForClientEntity(context, cushionId.get());
        ClientGameTestPlayerActions.requireLookingAtEntity(context, cushionId.get());
        final String id = takeId("cushion", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        punchUntilGone(context, cushionId.get());
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(new ItemStack(Items.CUSHION.pick(DyeColor.LIGHT_BLUE)))));
        endTake(context, server, id, !on, takeStart);
    }

    private static void chestBoat(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(CHEST_BOAT, on);
        // Near the front of its block, so its box is in reach from where its contents are not.
        final Vec3 boatAt = new Vec3(siteX + 0.5D, STAND_Y, 2.95D);
        final AtomicInteger boatId = new AtomicInteger();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        containerStandZ(boatAt.z),
                        boatAt.add(0.0D, 0.3D, 0.0D),
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            final ChestBoat boat =
                                    EntityTypes.OAK_CHEST_BOAT.create(
                                            level, EntitySpawnReason.COMMAND);
                            check(boat != null, "The boat take needs its chest boat");
                            boat.snapTo(boatAt.x, boatAt.y, boatAt.z, 0.0F, 0.0F);
                            boat.setItem(0, new ItemStack(Items.EMERALD, 3));
                            check(level.addFreshEntity(boat), "The chest boat must spawn");
                            boatId.set(boat.getId());
                            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                        });
        waitForClientEntity(context, boatId.get());
        ClientGameTestPlayerActions.requireLookingAtEntity(context, boatId.get());
        final String id = takeId("chest_boat", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        punchUntilGone(context, boatId.get());
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(
                                        new ItemStack(Items.OAK_CHEST_BOAT),
                                        new ItemStack(Items.EMERALD, 3))));
        endTake(context, server, id, !on, takeStart);
    }

    private static void chestMinecart(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(CHEST_CART, on);
        // Near the front of its block, so its box is in reach from where its contents are not.
        final Vec3 cartAt = new Vec3(siteX + 0.5D, STAND_Y, 2.95D);
        final AtomicInteger cartId = new AtomicInteger();
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        containerStandZ(cartAt.z),
                        cartAt.add(0.0D, 0.35D, 0.0D),
                        on,
                        player -> {
                            final ServerLevel level = player.level();
                            final MinecartChest cart =
                                    EntityTypes.CHEST_MINECART.create(
                                            level, EntitySpawnReason.COMMAND);
                            check(cart != null, "The cart take needs its chest minecart");
                            cart.snapTo(cartAt.x, cartAt.y, cartAt.z, 0.0F, 0.0F);
                            cart.setItem(0, new ItemStack(Items.EMERALD, 3));
                            check(level.addFreshEntity(cart), "The chest minecart must spawn");
                            cartId.set(cart.getId());
                            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                        });
        waitForClientEntity(context, cartId.get());
        ClientGameTestPlayerActions.requireLookingAtEntity(context, cartId.get());
        final String id = takeId("chest_cart", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        punchUntilGone(context, cartId.get());
        if (!on) {
            awaitSettledDrops(context, server, siteX);
        }
        server.runOnServer(
                minecraftServer ->
                        checkDelivered(
                                player(minecraftServer),
                                siteX,
                                on,
                                List.of(
                                        new ItemStack(Items.CHEST_MINECART),
                                        new ItemStack(Items.EMERALD, 3))));
        endTake(context, server, id, !on, takeStart);
    }

    private static void tnt(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(TNT, on);
        final BlockPos tnt = new BlockPos(siteX, STAND_Y, BLAST_BLOCK_Z);
        final BlockPos chest = tnt.east();
        final Vec3 tntAt = Vec3.atCenterOf(tnt);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        tnt.getZ() + TNT_LIGHT_DISTANCE,
                        tntAt,
                        on,
                        player ->
                                player.getInventory()
                                        .setItem(0, new ItemStack(Items.FLINT_AND_STEEL)));
        ClientGameTestPlayerActions.requireLookingAtBlock(context, tnt);
        final String id = takeId("tnt", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.allowSetting(
                context, "particles", "Keep explosion particles from obscuring the dropped items");
        context.runOnClient(client -> client.options.particles().set(ParticleStatus.DECREASED));
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, TNT_USE_DELAY_MILLIS));
        ClientGameTestPlayerActions.useOnBlock(context, tnt);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> {
                    final List<PrimedTnt> primed =
                            minecraftServer
                                    .overworld()
                                    .getEntitiesOfClass(PrimedTnt.class, siteBox(siteX));
                    primed.forEach(
                            entity -> entity.setFuse(Math.min(entity.getFuse(), TNT_FUSE_TICKS)));
                    return !primed.isEmpty();
                },
                ACTION_TIMEOUT_TICKS,
                "the player's flint and steel primes the TNT");
        // Back away from the blast while the fuse burns down, facing it.
        backOffFrom(context, tntAt, TNT_SAFE_DISTANCE);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer ->
                        minecraftServer.overworld().getBlockState(chest).isAir()
                                && minecraftServer
                                        .overworld()
                                        .getEntitiesOfClass(PrimedTnt.class, siteBox(siteX))
                                        .isEmpty(),
                ACTION_TIMEOUT_TICKS,
                "the blast destroys the chest and no TNT is left");
        server.runOnServer(minecraftServer -> checkBlastDrops(player(minecraftServer), siteX, on));
        if (!on) {
            checkBlastDropsAtRest(context, server, siteX);
        }
        endTake(context, server, id, !on, takeStart);
    }

    private static void respawnAnchor(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(ANCHOR, on);
        final BlockPos anchor = new BlockPos(siteX, STAND_Y, BLAST_BLOCK_Z);
        final BlockPos chest = anchor.east(2);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        BLAST_STAND_Z,
                        Vec3.atCenterOf(anchor),
                        on,
                        TelekinesisShowcase::giveResistance);
        emptyHand(context);
        ClientGameTestPlayerActions.requireLookingAtBlock(context, anchor);
        final String id = takeId("respawn_anchor", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.allowSetting(
                context, "particles", "Keep explosion particles from obscuring the dropped items");
        context.runOnClient(client -> client.options.particles().set(ParticleStatus.DECREASED));
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        ClientGameTestPlayerActions.useOnBlock(context, anchor);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> minecraftServer.overworld().getBlockState(chest).isAir(),
                ACTION_TIMEOUT_TICKS,
                "the anchor's blast destroys the chest");
        server.runOnServer(minecraftServer -> checkBlastDrops(player(minecraftServer), siteX, on));
        backOffFrom(context, Vec3.atCenterOf(anchor), BLAST_WATCH_DISTANCE);
        if (!on) {
            checkBlastDropsAtRest(context, server, siteX);
        }
        endTake(context, server, id, !on, takeStart);
    }

    /**
     * A full inventory and a mined ore. With Telekinesis on, the diamond that does not fit is moved
     * to the player's feet (BrainageLib's {@code DropCapture.capture}), under the camera while the
     * player looks at the ore, so the player stays where it stands and looks straight down: the
     * film has to show the diamond on the ground beside the full hotbar, not just say so.
     */
    private static void fullInventory(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = bayX(FULL_INVENTORY, on);
        final BlockPos ore = new BlockPos(siteX, STAND_Y, 2);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        siteX,
                        standZ(ore),
                        Vec3.atCenterOf(ore),
                        on,
                        player -> {
                            player.getInventory().setItem(0, pickaxe(player.level(), false));
                            for (int slot = 1; slot < 36; slot++) {
                                player.getInventory()
                                        .setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                            }
                        });
        ClientGameTestPlayerActions.requireLookingAtBlock(context, ore);
        final String id = takeId("full_inventory", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        mine(context, server, ore);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> onGround(minecraftServer.overworld(), siteX, Items.DIAMOND) > 0,
                ACTION_TIMEOUT_TICKS,
                "the diamond that does not fit lands on the ground");
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final List<ItemEntity> items =
                            player.level().getEntitiesOfClass(ItemEntity.class, siteBox(siteX));
                    final Vec3 dropsAt = on ? player.position() : Vec3.atCenterOf(ore);
                    check(
                            items.size() == 1
                                    && items.getFirst().getItem().is(Items.DIAMOND)
                                    && items.getFirst().position().distanceTo(dropsAt) < 1.0D,
                            (on
                                            ? "The diamond that does not fit must lie at the"
                                                    + " player's feet: "
                                            : "The diamond must drop at the ore: ")
                                    + items);
                });
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        if (on) {
            easePitchTo(context, LOOK_DOWN_PITCH);
            ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        }
        endTake(context, server, id, !on, takeStart);
    }

    private static void netherBed(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean on) {
        final int siteX = on ? NETHER_ON_X : NETHER_OFF_X;
        final BlockPos bedFoot = netherBedFoot(siteX);
        final BlockPos chest = bedFoot.north().east(2);
        final List<ItemStack> takeStart =
                prepare(
                        context,
                        server,
                        Level.NETHER,
                        new Vec3(siteX + 0.5D, NETHER_FLOOR_Y + 1.0D, BLAST_STAND_Z),
                        Vec3.atCenterOf(bedFoot),
                        on,
                        TelekinesisShowcase::giveResistance);
        emptyHand(context);
        ClientGameTestPlayerActions.requireLookingAtBlock(context, bedFoot);
        final String id = takeId("nether_bed", on);
        caption(context, id);
        ClientGameTestStages.markStage(id);
        ClientGameTestStages.allowSetting(
                context, "particles", "Keep explosion particles from obscuring the dropped items");
        context.runOnClient(client -> client.options.particles().set(ParticleStatus.DECREASED));
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, BEFORE_MILLIS));
        ClientGameTestPlayerActions.useOnBlock(context, bedFoot);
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
                    final List<ItemEntity> items =
                            player.level().getEntitiesOfClass(ItemEntity.class, siteBox(siteX));
                    if (on) {
                        checkCount(player, Items.EMERALD, 64);
                        check(items.isEmpty(), "No drop of the bed's blast may stay in the world");
                    } else {
                        checkCount(player, Items.EMERALD, 0);
                        check(
                                items.stream().anyMatch(item -> item.getItem().is(Items.EMERALD)),
                                "The chest's emeralds must scatter in the world");
                    }
                });
        backOffFrom(context, Vec3.atCenterOf(bedFoot), BLAST_WATCH_DISTANCE);
        if (!on) {
            checkBlastDropsAtRest(context, server, siteX);
        }
        endTake(context, server, id, !on, takeStart);
    }

    private static List<ItemStack> prepare(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int siteX,
            final double standZ,
            final Vec3 firstLook,
            final boolean telekinesis,
            final Consumer<ServerPlayer> setUp) {
        return prepare(
                context,
                server,
                Level.OVERWORLD,
                new Vec3(siteX + 0.5D, STAND_Y, standZ),
                firstLook,
                telekinesis,
                setUp);
    }

    /**
     * Places the player in the take's bay already looking at the take's first target, so the take
     * opens on it and no camera turn follows the teleport. A player who already faces that way from
     * the previous take keeps its rotation. The preference is set and the take's entities are
     * spawned here, before the caption, which is where the film is cut.
     *
     * @return the inventory the take starts with, slot by slot
     */
    private static List<ItemStack> prepare(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final ResourceKey<Level> dimension,
            final Vec3 stand,
            final Vec3 firstLook,
            final boolean telekinesis,
            final Consumer<ServerPlayer> setUp) {
        final ItemStack[] hand = new ItemStack[1];
        final List<ItemStack> takeStart = new ArrayList<>();
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    final ServerLevel level = minecraftServer.getLevel(dimension);
                    check(level != null, "The test server must have " + dimension);
                    resetPlayer(player);
                    final AABB site = siteBox(Mth.floor(stand.x));
                    level.getEntitiesOfClass(ItemEntity.class, site).forEach(Entity::discard);
                    level.getEntitiesOfClass(ExperienceOrb.class, site).forEach(Entity::discard);
                    // A companion left from an earlier take would wander into this one.
                    level.getEntitiesOfClass(Mob.class, stripBox(level)).forEach(Entity::discard);
                    clearFire(level, Mth.floor(stand.x));
                    TelekinesisPlayerSettings.setEnabled(player, telekinesis);
                    final Vec3 eye = stand.add(0.0D, player.getEyeHeight(), 0.0D);
                    player.teleportTo(
                            level,
                            stand.x,
                            stand.y,
                            stand.z,
                            Set.of(),
                            yawTowards(eye, firstLook),
                            pitchTowards(eye, firstLook),
                            true);
                    setUp.accept(player);
                    hand[0] = player.getInventory().getItem(0).copy();
                    final Inventory inventory = player.getInventory();
                    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                        takeStart.add(inventory.getItem(slot).copy());
                    }
                });
        context.waitFor(
                client ->
                        client.level != null
                                && client.level.dimension() == dimension
                                && client.gui.screen() == null
                                && client.player.position().distanceTo(stand) < 0.01D
                                && ItemStack.isSameItem(
                                        client.player.getInventory().getItem(0), hand[0])
                                && client.player.totalExperience == 0,
                LOAD_TIMEOUT_TICKS);
        context.runOnClient(
                client -> {
                    client.options.fov().set(FILM_FOV);
                    client.gui.hud.getChat().clearMessages(false);
                    // The server does not send the selected slot; the take's tool is in slot 0.
                    client.player.getInventory().setSelectedSlot(0);
                });
        ClientGameTestWaits.waitForChunkWindow(context, RENDER_DISTANCE - 2, LOAD_TIMEOUT_TICKS);
        ClientGameTestWaits.waitForRenderSettled(context, SETTLE_TICKS, LOAD_TIMEOUT_TICKS);
        return List.copyOf(takeStart);
    }

    /**
     * The yaw and pitch {@code Entity.lookAt} gives a player whose eyes are at {@code eye}
     * (Entity.java:3769-3776), worked out before the teleport so that the teleport itself carries
     * them: {@code ServerPlayer.lookAt} sends a second packet the client could draw a frame before.
     */
    private static float yawTowards(final Vec3 eye, final Vec3 target) {
        final double dx = target.x - eye.x;
        final double dz = target.z - eye.z;
        return Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F);
    }

    private static float pitchTowards(final Vec3 eye, final Vec3 target) {
        final double dx = target.x - eye.x;
        final double dy = target.y - eye.y;
        final double dz = target.z - eye.z;
        return Mth.wrapDegrees(
                (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG));
    }

    /**
     * Punches the entity under the crosshair until it is gone. The player is already aimed, so it
     * clicks again as soon as its attack strength is full, which takes the held item's attack delay
     * (Player.java:1799-1801) counted from the click's press.
     */
    private static void punchUntilGone(final ClientGameTestContext context, final int entityId) {
        final int attackDelayTicks =
                context.computeOnClient(
                        client -> Mth.ceil(client.player.getCurrentItemAttackStrengthDelay()));
        context.waitFor(
                client -> client.player.getAttackStrengthScale(0.0F) >= 1.0F, ACTION_TIMEOUT_TICKS);
        for (int punch = 0; punch < MAX_PUNCHES; punch++) {
            ClientGameTestPlayerActions.attackEntity(context, entityId);
            context.waitTicks(attackDelayTicks - 1);
            if (context.computeOnClient(client -> client.level.getEntity(entityId) == null)) {
                return;
            }
        }
        throw new AssertionError("Entity " + entityId + " survived " + MAX_PUNCHES + " punches");
    }

    private static Husk spawnHusk(final ServerLevel level, final Vec3 at, final float health) {
        return spawnHusk(level, at, Items.IRON_SWORD, health);
    }

    /**
     * Spawns a take's husk where the camera can see it, holding the sword that is its loot. It has
     * no AI until {@link #wake} gives it its AI, so it stands still until the take starts.
     */
    private static Husk spawnHusk(
            final ServerLevel level, final Vec3 at, final Item sword, final float health) {
        final Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        check(husk != null, "The take needs its husk");
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        husk.setYHeadRot(0.0F);
        husk.setYBodyRot(0.0F);
        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(sword));
        husk.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        final AttributeInstance maxHealth = husk.getAttribute(Attributes.MAX_HEALTH);
        check(maxHealth != null, "The husk needs its max-health attribute");
        maxHealth.setBaseValue(Math.max(health, 20.0F));
        husk.setHealth(health);
        check(level.addFreshEntity(husk), "The husk must spawn");
        return husk;
    }

    /** A player-built golem, which never turns on the player (IronGolem.java:137-139). */
    private static IronGolem spawnGolem(final ServerLevel level, final Vec3 at) {
        final IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        check(golem != null, "The golem take needs its golem");
        golem.setPlayerCreated(true);
        golem.setNoAi(true);
        golem.setPersistenceRequired();
        golem.snapTo(at.x, at.y, at.z, 90.0F, 0.0F);
        check(level.addFreshEntity(golem), "The golem must spawn");
        return golem;
    }

    /**
     * A blaze without AI and with three health. For the take where the game credits the player, its
     * death loot gets a seed that rolls a rod: the rod's count is a 0 to 1 roll
     * (VanillaEntityLoot.java:58-68), and the film shows one.
     */
    private static Blaze spawnBlaze(
            final ServerLevel level,
            final ServerPlayer player,
            final SnowGolem thrower,
            final Vec3 at,
            final boolean hit) {
        final String seed =
                hit ? ",DeathLootTableSeed:" + rodSeed(level, player, thrower) + "L" : "";
        command(
                level.getServer(),
                "summon minecraft:blaze "
                        + at.x
                        + " "
                        + at.y
                        + " "
                        + at.z
                        + " {NoAI:1b,PersistenceRequired:1b,Health:"
                        + BLAZE_HEALTH
                        + "f"
                        + seed
                        + "}");
        final List<Blaze> blazes =
                level.getEntitiesOfClass(Blaze.class, new AABB(BlockPos.containing(at)));
        check(blazes.size() == 1, "The snow golem take needs one blaze, found " + blazes);
        return blazes.getFirst();
    }

    /**
     * The first loot seed whose roll gives the blaze a rod, read from the blaze's own loot table
     * with the parameters {@code LivingEntity.dropFromLootTable} passes for a kill the game credits
     * to a player, with the snow golem as the attacker (LivingEntity.java:1572-1583).
     */
    private static long rodSeed(
            final ServerLevel level, final ServerPlayer player, final SnowGolem thrower) {
        final Blaze probe = EntityTypes.BLAZE.create(level, EntitySpawnReason.COMMAND);
        check(probe != null, "The rod seed needs a blaze to roll for");
        final LootTable table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(probe.getLootTable().orElseThrow());
        final LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.THIS_ENTITY, probe)
                        .withParameter(LootContextParams.ORIGIN, probe.position())
                        .withParameter(
                                LootContextParams.DAMAGE_SOURCE,
                                level.damageSources().mobAttack(thrower))
                        .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, thrower)
                        .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, thrower)
                        .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                        .withLuck(player.getLuck())
                        .create(LootContextParamSets.ENTITY);
        for (long seed = 1L; seed <= ROD_SEED_ATTEMPTS; seed++) {
            if (table.getRandomItems(params, seed).stream()
                    .anyMatch(stack -> stack.is(Items.BLAZE_ROD))) {
                return seed;
            }
        }
        throw new AssertionError("No loot seed up to " + ROD_SEED_ATTEMPTS + " rolls a blaze rod");
    }

    /**
     * Waits for the server to take the player's hit on {@code victim}, which credits the player
     * with its kill, before anything else may hurt it.
     */
    private static void awaitPlayerHit(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final LivingEntity victim) {
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> victim.getLastHurtByPlayer() != null,
                ACTION_TIMEOUT_TICKS,
                "the player's hit lands on the take's mob");
    }

    private static void wake(final TestDedicatedServerContext server, final Mob... mobs) {
        server.runOnServer(
                minecraftServer -> {
                    for (Mob mob : mobs) {
                        mob.setNoAi(false);
                    }
                });
    }

    /**
     * The resistance a real player's armour would have bought: the blasts at arm's length and an
     * armed husk's hit stay on camera without plating the player.
     */
    private static void giveResistance(final ServerPlayer player) {
        player.addEffect(
                new MobEffectInstance(
                        MobEffects.RESISTANCE,
                        RESISTANCE_TICKS,
                        RESISTANCE_AMPLIFIER,
                        false,
                        false,
                        false));
    }

    private static void waitForClientEntity(
            final ClientGameTestContext context, final int entityId) {
        context.waitFor(client -> client.level.getEntity(entityId) != null, LOAD_TIMEOUT_TICKS);
    }

    private static void waitForDeath(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int entityId) {
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer -> {
                    final Entity entity = player(minecraftServer).level().getEntity(entityId);
                    return entity == null
                            || (entity instanceof LivingEntity living && living.isDeadOrDying());
                },
                BREAK_TIMEOUT_TICKS,
                "the take's mob dies");
    }

    private static void emptyHand(final ClientGameTestContext context) {
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(8));
        context.waitTicks(2);
    }

    private static void clearFire(final ServerLevel level, final int siteX) {
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = siteX - 12; x <= siteX + 12; x++) {
            for (int z = STAGE_MIN_Z; z <= STAGE_MAX_Z; z++) {
                for (int y = FLOOR_Y - 4; y <= STAND_Y + 3; y++) {
                    if (level.getBlockState(cursor.set(x, y, z)).is(Blocks.FIRE)) {
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        for (int x = siteX - 12; x <= siteX + 12; x++) {
            for (int z = STAGE_MIN_Z; z <= STAGE_MAX_Z; z++) {
                for (int y = NETHER_FLOOR_Y - 2; y <= NETHER_FLOOR_Y + 4; y++) {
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

    private static String takeId(final String scenario, final boolean on) {
        return "telekinesis." + scenario + (on ? ".on" : ".off");
    }

    /**
     * Shows the take's caption from the recorded text, the same file the sidecar reads, so the film
     * and its metadata cannot describe a take differently.
     */
    private static void caption(final ClientGameTestContext context, final String id) {
        final String[] text = CAPTIONS.get(id);
        check(text != null, "No caption is recorded for take " + id);
        ClientGameTestRecorder.showStep(context, id, text[0], text[1]);
        checkStageView(context, id);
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
        for (boolean on : new boolean[] {false, true}) {
            buildBays(overworld, on);
        }

        final ServerLevel nether = server.getLevel(Level.NETHER);
        check(nether != null, "The test server must have a Nether");
        for (int x = -30; x <= 30; x++) {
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
        for (int siteX : new int[] {NETHER_OFF_X, NETHER_ON_X}) {
            final BlockPos bedFoot = netherBedFoot(siteX);
            final BlockState bed =
                    Blocks.BED
                            .red()
                            .defaultBlockState()
                            .setValue(BedBlock.FACING, Direction.NORTH)
                            .setValue(BedBlock.PART, BedPart.FOOT);
            nether.setBlock(bedFoot, bed, Block.UPDATE_CLIENTS);
            nether.setBlock(
                    bedFoot.north(),
                    bed.setValue(BedBlock.PART, BedPart.HEAD),
                    Block.UPDATE_CLIENTS);
            emeraldChest(nether, bedFoot.north().east(2));
        }

        command(server, "gamerule advance_time false");
        command(server, "gamerule advance_weather false");
        command(server, "gamerule spawn_mobs false");
        command(server, "weather clear");
        command(server, "time set noon");
    }

    /** The blocks of one half of every overworld scenario: both halves are built the same. */
    private static void buildBays(final ServerLevel level, final boolean on) {
        level.setBlockAndUpdate(
                new BlockPos(bayX(MINING, on), STAND_Y, 2), Blocks.DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(
                new BlockPos(bayX(FULL_INVENTORY, on), STAND_Y, 2),
                Blocks.DIAMOND_ORE.defaultBlockState());

        final BlockPos chest = new BlockPos(bayX(CHEST, on), STAND_Y, CHEST_Z);
        level.setBlockAndUpdate(
                chest,
                Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        final ChestBlockEntity chestEntity = (ChestBlockEntity) level.getBlockEntity(chest);
        check(chestEntity != null, "The chest scenario needs its chest");
        final List<ItemStack> contents = chestContents();
        for (int slot = 0; slot < contents.size(); slot++) {
            chestEntity.setItem(slot * 3, contents.get(slot).copy());
        }

        final BlockPos sapling = new BlockPos(bayX(TREE, on), STAND_Y, 0);
        level.setBlock(
                sapling.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        final boolean grown =
                level.registryAccess()
                        .lookupOrThrow(Registries.FEATURE)
                        .getOrThrow(TreeFeatures.OAK)
                        .value()
                        .place(
                                level,
                                level.getChunkSource().getGenerator(),
                                RandomSource.create(4L),
                                sapling);
        check(grown, "The tree scenario's oak must grow");

        // A one-block lava basin the husk stands in, walled in stone so the lava stays put.
        final BlockPos pool = new BlockPos(bayX(LAVA, on), STAND_Y, 2);
        level.setBlockAndUpdate(pool, Blocks.LAVA.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(pool.relative(side), Blocks.STONE.defaultBlockState());
        }

        for (int scenario : new int[] {ITEM_FRAME, PAINTING}) {
            final BlockPos wall = new BlockPos(bayX(scenario, on), STAND_Y + 1, WALL_Z);
            for (int y = -1; y <= 1; y++) {
                level.setBlockAndUpdate(wall.offset(0, y, 0), Blocks.STONE.defaultBlockState());
            }
        }

        final BlockPos tnt = new BlockPos(bayX(TNT, on), STAND_Y, BLAST_BLOCK_Z);
        level.setBlockAndUpdate(tnt, Blocks.TNT.defaultBlockState());
        emeraldChest(level, tnt.east());

        final BlockPos anchor = new BlockPos(bayX(ANCHOR, on), STAND_Y, BLAST_BLOCK_Z);
        level.setBlockAndUpdate(
                anchor,
                Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE, 4));
        emeraldChest(level, anchor.east(2));
    }

    private static int bayX(final int scenario, final boolean on) {
        return FIRST_BAY_X + (2 * scenario + (on ? 1 : 0)) * BAY_SPACING;
    }

    private static BlockPos netherBedFoot(final int siteX) {
        return new BlockPos(siteX, NETHER_FLOOR_Y + 1, BLAST_BLOCK_Z);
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

    private static ItemStack pickaxe(final ServerLevel level, final boolean fortune) {
        final ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE);
        stack.enchant(enchantment(level, Enchantments.EFFICIENCY), 5);
        if (fortune) {
            stack.enchant(enchantment(level, Enchantments.FORTUNE), 3);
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
                NETHER_FLOOR_Y + 16,
                STAGE_MAX_Z + 4);
    }

    private static AABB stripBox(final ServerLevel level) {
        return new AABB(
                STAGE_MIN_X,
                level.getMinY(),
                STAGE_MIN_Z - 8,
                STAGE_MAX_X,
                level.getMaxY(),
                STAGE_MAX_Z + 8);
    }

    /**
     * With Telekinesis on, every expected stack is in the inventory and nothing is left at the
     * site. With it off, the inventory holds none of them and they lie in the world out of the
     * player's reach; call it for an "off" take once its drops have come to rest.
     */
    private static void checkDelivered(
            final ServerPlayer player,
            final int siteX,
            final boolean on,
            final List<ItemStack> expected) {
        for (ItemStack stack : expected) {
            if (on) {
                checkCount(player, stack.getItem(), stack.getCount());
            } else {
                checkCount(player, stack.getItem(), 0);
                check(
                        onGround(player.level(), siteX, stack.getItem()) == stack.getCount(),
                        "Expected "
                                + stack
                                + " in the world at site "
                                + siteX
                                + ", found "
                                + onGround(player.level(), siteX, stack.getItem()));
            }
        }
        if (on) {
            checkNoItemsAt(player.level(), siteX);
        } else {
            checkDropsOutOfPickupRange(player, siteX);
        }
    }

    /**
     * Fails when a drop lies in the player's pickup area: the player's own box grown by a block
     * ({@code Player.touch}, Player.java:459-466) against a dropped item's 0.25 box
     * (EntityTypes.java:576-580). Run it once the drops have come to rest ({@link
     * #awaitSettledDrops}), since a drop that is still sliding can reach the area later.
     */
    private static void checkDropsOutOfPickupRange(final ServerPlayer player, final int siteX) {
        final AABB pickupArea = player.getBoundingBox().inflate(1.0D, 0.5D, 1.0D);
        for (ItemEntity drop :
                player.level().getEntitiesOfClass(ItemEntity.class, siteBox(siteX))) {
            final AABB dropBox = drop.getBoundingBox();
            check(
                    !pickupArea.intersects(dropBox),
                    "The "
                            + drop.getItem()
                            + " at "
                            + drop.position()
                            + " lies in the player's pickup area "
                            + pickupArea
                            + ", so the game would hand it over once its pickup delay is over");
        }
    }

    /**
     * Waits until every drop at the site has come to rest: past the pickup delay of a new drop, and
     * on the ground slower than the speed at which the game stops moving it (ItemEntity.java:149),
     * or held in the lava basin. A drop that came to rest in the player's pickup area has been
     * handed over by then.
     */
    private static void awaitSettledDrops(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int siteX) {
        ClientGameTestWaits.waitForServer(
                context,
                server,
                minecraftServer ->
                        player(minecraftServer)
                                .level()
                                .getEntitiesOfClass(ItemEntity.class, siteBox(siteX))
                                .stream()
                                .allMatch(TelekinesisShowcase::atRest),
                ACTION_TIMEOUT_TICKS,
                "the take's drops come to rest");
    }

    private static boolean atRest(final ItemEntity drop) {
        return drop.tickCount > DROP_PICKUP_DELAY_TICKS
                && (drop.isInLava()
                        || (drop.onGround()
                                && drop.getDeltaMovement().horizontalDistanceSqr() <= 1.0E-5F));
    }

    /**
     * Ends a take. In a take where the player must get nothing, it then fails if anything reached
     * the inventory while the take was filmed; the next take's {@link #prepare} clears it.
     */
    private static void endTake(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String id,
            final boolean takesNothing,
            final List<ItemStack> takeStart) {
        ClientGameTestStages.hold(() -> ClientGameTestWaits.holdFor(context, AFTER_MILLIS));
        ClientGameTestStages.endStage(context, id, HOLD_AFTER_END_TICKS);
        if (!takesNothing) {
            return;
        }
        server.runOnServer(
                minecraftServer -> {
                    final Inventory inventory = player(minecraftServer).getInventory();
                    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                        final ItemStack now = inventory.getItem(slot);
                        final ItemStack before = takeStart.get(slot);
                        check(
                                ItemStack.isSameItem(now, before)
                                        && now.getCount() == before.getCount(),
                                "Take "
                                        + id
                                        + " must hand the player nothing, but slot "
                                        + slot
                                        + " went from "
                                        + before
                                        + " to "
                                        + now);
                    }
                });
    }

    private static void checkExperience(
            final ServerPlayer player, final int siteX, final boolean on) {
        if (on) {
            check(player.totalExperience > 0, "The experience must go to the player");
        } else {
            checkOrbsAt(player.level(), siteX);
        }
    }

    /** A blast's emeralds: all 64 in the inventory, or scattered in the world. */
    private static void checkBlastDrops(
            final ServerPlayer player, final int siteX, final boolean on) {
        if (on) {
            checkCount(player, Items.EMERALD, 64);
            checkNoItemsAt(player.level(), siteX);
        } else {
            checkCount(player, Items.EMERALD, 0);
            check(
                    onGround(player.level(), siteX, Items.EMERALD) > 0,
                    "The chest's emeralds must scatter in the world");
        }
    }

    /**
     * The checks of a blast's "off" take once its drops have come to rest. The emeralds are counted
     * in the world first, by {@link #checkBlastDrops}: the anchor's and the bed's blasts start
     * fires (RespawnAnchorBlock.java:167, BedBlock.java:55) that can burn them before they rest.
     */
    private static void checkBlastDropsAtRest(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int siteX) {
        awaitSettledDrops(context, server, siteX);
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player = player(minecraftServer);
                    checkCount(player, Items.EMERALD, 0);
                    checkDropsOutOfPickupRange(player, siteX);
                });
    }

    private static void checkOrbsAt(final ServerLevel level, final int siteX) {
        check(orbsAt(level, siteX) > 0, "The experience must drop as orbs at site " + siteX);
    }

    private static int orbsAt(final ServerLevel level, final int siteX) {
        return level.getEntitiesOfClass(ExperienceOrb.class, siteBox(siteX)).size();
    }

    private static int onGround(final ServerLevel level, final int siteX, final Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, siteBox(siteX)).stream()
                .filter(entity -> entity.getItem().is(item))
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }

    private static void checkNoItemsAt(final ServerLevel level, final int siteX) {
        final List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, siteBox(siteX));
        check(items.isEmpty(), "No drop may stay in the world at site " + siteX + ": " + items);
    }

    /**
     * Fails when a stage draws the world differently from the first stage: another FOV, GUI scale,
     * view bobbing, camera or FOV effect scale. The view is read from the client's options when the
     * stage's caption appears.
     */
    private static void checkStageView(final ClientGameTestContext context, final String id) {
        final StageView view =
                context.computeOnClient(
                        client ->
                                new StageView(
                                        client.options.fov().get(),
                                        client.options.guiScale().get(),
                                        client.options.bobView().get(),
                                        client.options.getCameraType(),
                                        client.options.fovEffectScale().get()));
        Telekinesis.LOGGER.info("STAGE_VIEW {} {}", id, view);
        if (firstStageView == null) {
            firstStageView = view;
        }
        check(
                view.equals(firstStageView),
                "Stage "
                        + id
                        + " draws the world with "
                        + view
                        + ", the first stage with "
                        + firstStageView);
    }

    /**
     * Counts the felled logs from the world and where the take's items went, and fails unless the
     * whole tree came down, every log is in the inventory or on the ground, and both halves of the
     * tree take felled the same number of logs.
     */
    private static void checkWholeTreeMined(
            final ServerPlayer player,
            final int siteX,
            final List<BlockPos> logs,
            final String id,
            final boolean on) {
        final ServerLevel level = player.level();
        final int mined =
                (int)
                        logs.stream()
                                .filter(log -> !level.getBlockState(log).is(Blocks.OAK_LOG))
                                .count();
        final int logsHeld = count(player, Items.OAK_LOG);
        final int logsOnGround = onGround(level, siteX, Items.OAK_LOG);
        Telekinesis.LOGGER.info(
                "TREE_TAKE {}: mined {} of {} logs, logs {} in the inventory and {} on the ground,"
                        + " leaf drops {} in the inventory and {} on the ground",
                id,
                mined,
                logs.size(),
                logsHeld,
                logsOnGround,
                leafDropsHeld(player),
                leafDropsOnGround(level, siteX));
        check(
                mined == logs.size(),
                "Take " + id + " mined " + mined + " of the tree's " + logs.size() + " logs");
        check(
                logsHeld + logsOnGround == logs.size(),
                "Take "
                        + id
                        + " must leave every log in the inventory or on the ground, but "
                        + logsHeld
                        + " and "
                        + logsOnGround
                        + " of "
                        + logs.size()
                        + " are");
        if (on) {
            check(
                    mined == firstTreeLogsMined,
                    "The tree take's two halves must mine the same number of logs, the negative one "
                            + firstTreeLogsMined
                            + " and the positive one "
                            + mined);
        } else {
            firstTreeLogsMined = mined;
        }
    }

    /** The saplings, sticks and apples a decayed oak leaf drops, in the inventory. */
    private static int leafDropsHeld(final ServerPlayer player) {
        return count(player, Items.OAK_SAPLING)
                + count(player, Items.STICK)
                + count(player, Items.APPLE);
    }

    private static int leafDropsOnGround(final ServerLevel level, final int siteX) {
        return onGround(level, siteX, Items.OAK_SAPLING)
                + onGround(level, siteX, Items.STICK)
                + onGround(level, siteX, Items.APPLE);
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

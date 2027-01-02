package io.github.brainage04.telekinesis;

import io.github.brainage04.brainagelib.drops.DropCapture;
import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.gametest.ServerGameTest;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/// Which drops reach a Telekinesis player. BrainageLib captures the drops, and its own GameTests
/// cover decorations, vehicles, beds, support blocks and indirect kill credit.
public final class TelekinesisDropGameTests {
    private static final BlockPos PLAYER_POS = new BlockPos(1, 1, 1);
    private static final BlockPos TARGET_POS = new BlockPos(4, 1, 3);

    /// Outside the 8-block reach of a power-4 explosion's damage.
    private static final BlockPos FAR_POS = new BlockPos(3, 1, 13);

    /// Rolls of a decaying oak leaf's loot table. It pays out on only about 7% of leaves (a sapling
    /// 5%, sticks 2%, an apple 0.5%; `data/minecraft/loot_table/blocks/oak_leaves.json`), so 300
    /// rolls all empty has probability about 1e-10.
    private static final int LEAF_ROLLS = 300;

    private TelekinesisDropGameTests() {}

    @ServerGameTest
    public static void blockDropsAndExperienceGoToTheBreaker(final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkMiner", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            breakBlock(helper, player, Blocks.DIAMOND_ORE);
            checkCount(player, Items.DIAMOND, 1);
            final int experience = player.totalExperience;
            check(experience > 0, "The ore's experience must go to the breaker");

            final ItemStack pickaxe = player.getMainHandItem();
            pickaxe.enchant(
                    helper.getLevel()
                            .registryAccess()
                            .lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(Enchantments.MENDING),
                    1);
            pickaxe.setDamageValue(100);
            breakBlock(helper, player, Blocks.DIAMOND_ORE);
            check(pickaxe.getDamageValue() < 100, "Experience must repair the Mending tool");
            check(
                    player.totalExperience == experience,
                    "Experience spent on repairs must not also be awarded");
            checkNothingDropped(helper);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void overflowLandsAtTheBreakersFeet(final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkOverflow", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }
            player.getInventory().setItem(1, new ItemStack(Items.EMERALD, 60));
            placeEmeraldChest(helper);
            check(
                    player.gameMode.destroyBlock(helper.absolutePos(TARGET_POS)),
                    "The chest must break");
            checkCount(player, Items.EMERALD, 64);
            int overflow = 0;
            for (ItemEntity item :
                    helper.getLevel()
                            .getEntitiesOfClass(
                                    ItemEntity.class, player.getBoundingBox().inflate(1.0D))) {
                check(
                        item.position().distanceToSqr(player.position()) < 0.01D,
                        "Overflow must lie at the player's feet");
                check(item.getDeltaMovement().equals(Vec3.ZERO), "Overflow must not fly away");
                overflow += item.getItem().is(Items.EMERALD) ? item.getItem().getCount() : 0;
            }
            check(overflow == 60, "Expected 60 emeralds at the player's feet, found " + overflow);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void enchantedToolsKeepVanillaLootAndExperience(final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkEnchant", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            final var enchantments =
                    helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            final ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE);
            silk.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, silk);
            breakBlock(helper, player, Blocks.DIAMOND_ORE);
            checkCount(player, Items.DIAMOND_ORE, 1);
            checkCount(player, Items.DIAMOND, 0);
            check(player.totalExperience == 0, "Silk Touch must not credit ore experience");

            // Fortune III guarantees flint, independent of the loot random source.
            final ItemStack fortune = new ItemStack(Items.DIAMOND_SHOVEL);
            fortune.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, fortune);
            breakBlock(helper, player, Blocks.GRAVEL);
            checkCount(player, Items.FLINT, 1);
            checkCount(player, Items.GRAVEL, 0);
            checkNothingDropped(helper);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void creativePlayerReceivesStacksThatFit(final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkCreativeFit", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            fixture.gameMode(GameType.CREATIVE);
            player.getInventory().clearContent();
            player.getInventory().setItem(1, new ItemStack(Items.EMERALD, 60));
            helper.setBlock(TARGET_POS, Blocks.CHEST);
            final ChestBlockEntity chest =
                    helper.getBlockEntity(TARGET_POS, ChestBlockEntity.class);
            chest.setItem(0, new ItemStack(Items.EMERALD, 4));
            chest.setItem(1, new ItemStack(Items.DIAMOND, 1));
            check(
                    player.gameMode.destroyBlock(helper.absolutePos(TARGET_POS)),
                    "The chest must break");
            checkCount(player, Items.EMERALD, 64);
            checkCount(player, Items.DIAMOND, 1);
            checkNothingDropped(helper);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void arrowKillSendsLootToShooter(final GameTestHelper helper) {
        try (GameTestPlayer shooter = enabledPlayer(helper, "TkShooter", PLAYER_POS)) {
            final ServerPlayer player = shooter.player();
            final ServerLevel level = helper.getLevel();
            final Cow cow = dyingCow(helper);
            final Arrow arrow =
                    new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            check(
                    cow.hurtServer(level, level.damageSources().arrow(arrow, player), 100.0F),
                    "The arrow must hurt the cow");
            check(cow.isDeadOrDying(), "The arrow must kill the cow");
            check(
                    player.getInventory().countItem(Items.BEEF) > 0,
                    "The cow's beef must go to the shooter");
            check(player.totalExperience > 0, "The cow's experience must go to the shooter");
            checkNothingDropped(helper);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void eitherSettingOffLeavesDropsInTheWorld(final GameTestHelper helper) {
        for (boolean serverWide : new boolean[] {true, false}) {
            try (GameTestPlayer fixture = enabledPlayer(helper, "TkOff", PLAYER_POS)) {
                final ServerPlayer player = fixture.player();
                if (serverWide) {
                    TelekinesisConfigManager.setEnabled(false);
                } else {
                    TelekinesisPlayerSettings.setEnabled(player, false);
                }
                breakBlock(helper, player, Blocks.DIAMOND_ORE);
                checkCount(player, Items.DIAMOND, 0);
                check(player.totalExperience == 0, "The ore's experience must stay in the world");
                checkDropped(helper, Items.DIAMOND, 1);
            } finally {
                TelekinesisConfigManager.setEnabled(true);
            }
            discardDrops(helper);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void killLootAndExperienceGoToTheKiller(final GameTestHelper helper) {
        try (GameTestPlayer killer = enabledPlayer(helper, "TkKiller", PLAYER_POS);
                GameTestPlayer nearer = enabledPlayer(helper, "TkNearer", TARGET_POS.east())) {
            attack(killer.player(), dyingCow(helper));

            check(
                    killer.player().getInventory().countItem(Items.BEEF) > 0,
                    "The cow's beef must go to the killer");
            check(killer.player().totalExperience > 0, "Its experience must go to the killer");
            checkCount(nearer.player(), Items.BEEF, 0);
            checkNothingDropped(helper);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void nestedDropsAndLaterDropsAreKeptApart(final GameTestHelper helper) {
        try (GameTestPlayer outer = enabledPlayer(helper, "TkOuter", PLAYER_POS);
                GameTestPlayer inner = enabledPlayer(helper, "TkInner", PLAYER_POS.south());
                GameTestPlayer victim = enabledPlayer(helper, "TkVictim", TARGET_POS)) {
            victim.player().getInventory().setItem(9, new ItemStack(Items.EMERALD, 5));
            DropCapture.begin(outer.player());
            try {
                victim.player().kill(helper.getLevel());
                DropCapture.begin(inner.player());
                try {
                    spawnItem(helper, Items.GOLD_INGOT);
                } finally {
                    DropCapture.end();
                }
                spawnItem(helper, Items.DIAMOND);
            } finally {
                DropCapture.end();
            }
            spawnItem(helper, Items.IRON_INGOT);

            checkDropped(helper, Items.EMERALD, 5);
            checkCount(inner.player(), Items.GOLD_INGOT, 1);
            checkCount(outer.player(), Items.DIAMOND, 1);
            checkDropped(helper, Items.IRON_INGOT, 1);
        }
        helper.succeed();
    }

    private enum EnumTntOwner {
        PLAYER,
        NOBODY,
        DEAD_PLAYER,
        SPECTATOR
    }

    /// A dead player still resolves as the TNT's owner until they respawn, and the corpse's
    /// inventory is discarded at respawn, so the chest's contents must stay in the world.
    @ServerGameTest(padding = 16)
    public static void tntPaysOnlyALivingOwner(final GameTestHelper helper) {
        for (EnumTntOwner owner : EnumTntOwner.values()) {
            try (GameTestPlayer fixture = enabledPlayer(helper, "TkTnt", FAR_POS)) {
                final ServerPlayer player = fixture.player();
                placeEmeraldChest(helper);
                if (owner == EnumTntOwner.DEAD_PLAYER) {
                    player.kill(helper.getLevel());
                } else if (owner == EnumTntOwner.SPECTATOR) {
                    fixture.gameMode(GameType.SPECTATOR);
                }
                final Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(TARGET_POS.west()));
                final PrimedTnt tnt =
                        new PrimedTnt(
                                helper.getLevel(),
                                at.x(),
                                at.y(),
                                at.z(),
                                owner == EnumTntOwner.NOBODY ? null : player);
                tnt.setFuse(1);
                tnt.tick();

                check(helper.getBlockState(TARGET_POS).isAir(), "The TNT must destroy the chest");
                final boolean paid = owner == EnumTntOwner.PLAYER;
                checkCount(player, Items.EMERALD, paid ? 64 : 0);
                checkDropped(helper, Items.EMERALD, paid ? 0 : 64);
            }
            discardDrops(helper);
        }
        helper.succeed();
    }

    /// The game names no cause for this explosion, so the nearer player must not be taken for it.
    @ServerGameTest(padding = 16)
    public static void anchorBlastPaysThePlayerWhoUsedIt(final GameTestHelper helper) {
        try (GameTestPlayer user = enabledPlayer(helper, "TkAnchorUser", PLAYER_POS);
                GameTestPlayer nearer =
                        enabledPlayer(helper, "TkAnchorNearer", TARGET_POS.south(2))) {
            // The explosion hurts entities before it breaks blocks, so both must be immune to it.
            user.gameMode(GameType.CREATIVE);
            nearer.gameMode(GameType.CREATIVE);
            final BlockPos anchor = TARGET_POS.south();
            helper.setBlock(
                    anchor,
                    Blocks.RESPAWN_ANCHOR
                            .defaultBlockState()
                            .setValue(RespawnAnchorBlock.CHARGE, 4));
            placeEmeraldChest(helper);

            final BlockPos at = helper.absolutePos(anchor);
            helper.getBlockState(anchor)
                    .useWithoutItem(
                            helper.getLevel(),
                            user.player(),
                            new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));

            checkCount(user.player(), Items.EMERALD, 64);
            checkCount(nearer.player(), Items.EMERALD, 0);
            checkDropped(helper, Items.EMERALD, 0);
        }
        helper.succeed();
    }

    /// The dragon releases 500 experience (no previous dragon fight) between death ticks 155 and
    /// 200, after the 100-tick kill credit has expired.
    @ServerGameTest(maxTicks = 300, padding = 16)
    public static void dragonExperienceGoesToTheKiller(final GameTestHelper helper) {
        final GameTestPlayer fixture = enabledPlayer(helper, "TkDragon", FAR_POS);
        final EnderDragon dragon = helper.spawn(EntityTypes.ENDER_DRAGON, TARGET_POS);
        dragon.setNoAi(true);
        dragon.setLastHurtByPlayer(fixture.player(), 100);
        dragon.setHealth(0.0F);
        helper.startSequence()
                .thenWaitUntil(
                        () -> helper.assertTrue(dragon.isRemoved(), "The dragon must finish dying"))
                .thenExecute(
                        () -> {
                            try (fixture) {
                                final int gained = fixture.player().totalExperience;
                                check(gained == 500, "Expected 500 experience, found " + gained);
                            }
                        })
                .thenSucceed();
    }

    @ServerGameTest
    public static void leavesPayTheLastPlayerToCutTheTree(final GameTestHelper helper) {
        for (boolean lastEnabled : new boolean[] {true, false}) {
            try (GameTestPlayer first = enabledPlayer(helper, "TkFirstCut", PLAYER_POS);
                    GameTestPlayer last = enabledPlayer(helper, "TkLastCut", PLAYER_POS.east())) {
                TelekinesisPlayerSettings.setEnabled(last.player(), lastEnabled);
                final BlockPos lower = TARGET_POS;
                final BlockPos upper = lower.above();
                final BlockPos top = upper.above();
                helper.setBlock(lower, Blocks.OAK_LOG);
                helper.setBlock(upper, Blocks.OAK_LOG);
                for (BlockPos leaf : new BlockPos[] {lower.east(), upper.east(), top.east(), top}) {
                    helper.setBlock(leaf, Blocks.OAK_LEAVES);
                }
                first.player().gameMode.destroyBlock(helper.absolutePos(lower));
                last.player().gameMode.destroyBlock(helper.absolutePos(upper));
                if (!lastEnabled) {
                    discardDrops(helper);
                }

                final BlockState leaf = helper.getBlockState(top);
                check(leaf.is(Blocks.OAK_LEAVES), "The top leaf must still stand");
                helper.setBlock(top, Blocks.AIR);
                for (int roll = 0; roll < LEAF_ROLLS; roll++) {
                    Block.dropResources(leaf, helper.getLevel(), helper.absolutePos(top));
                }
                check(leafDrops(first.player()) == 0, "The first cutter must not be paid");
                check(
                        leafDrops(last.player()) > 0 == lastEnabled,
                        "The last cutter must be paid only with Telekinesis on");
                if (lastEnabled) {
                    checkNothingDropped(helper);
                } else {
                    check(
                            !helper.getLevel()
                                    .getEntitiesOfClass(ItemEntity.class, dropArea(helper))
                                    .isEmpty(),
                            "The leaf's drops must stay in the world");
                }
            }
            discardDrops(helper);
        }
        helper.succeed();
    }

    public static GameTestPlayer enabledPlayer(
            final GameTestHelper helper, final String name, final BlockPos position) {
        final GameTestPlayer fixture =
                GameTestPlayer.join(helper, name)
                        .markLoaded()
                        .gameMode(GameType.SURVIVAL)
                        .moveTo(helper, position);
        TelekinesisConfigManager.setEnabled(true);
        TelekinesisPlayerSettings.setEnabled(fixture.player(), true);
        fixture.player().getInventory().clearContent();
        return fixture;
    }

    /// Any hit kills it: a player who just joined attacks with no charge.
    public static Cow dyingCow(final GameTestHelper helper) {
        final Cow cow = helper.spawn(EntityTypes.COW, TARGET_POS);
        cow.setNoAi(true);
        cow.setHealth(0.1F);
        return cow;
    }

    public static void attack(final ServerPlayer player, final Cow cow) {
        player.attack(cow);
        check(cow.isDeadOrDying(), "The hit must kill the cow");
    }

    public static void checkCount(final ServerPlayer player, final Item item, final int expected) {
        final int actual = player.getInventory().countItem(item);
        check(
                actual == expected,
                player.getScoreboardName()
                        + " must hold "
                        + expected
                        + " "
                        + item
                        + ", found "
                        + actual);
    }

    public static void checkNothingDropped(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        check(
                level.getEntitiesOfClass(ItemEntity.class, dropArea(helper)).isEmpty()
                        && level.getEntitiesOfClass(ExperienceOrb.class, dropArea(helper))
                                .isEmpty(),
                "No item or experience may stay in the world");
    }

    public static void check(final boolean value, final String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static void breakBlock(
            final GameTestHelper helper, final ServerPlayer player, final Block block) {
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        }
        helper.setBlock(TARGET_POS, block);
        check(
                player.gameMode.destroyBlock(helper.absolutePos(TARGET_POS)),
                "The " + block + " must break");
    }

    /// Container contents always drop, unlike block loot, which explosions destroy at random.
    private static void placeEmeraldChest(final GameTestHelper helper) {
        helper.setBlock(TARGET_POS, Blocks.CHEST);
        helper.getBlockEntity(TARGET_POS, ChestBlockEntity.class)
                .setItem(0, new ItemStack(Items.EMERALD, 64));
    }

    private static void spawnItem(final GameTestHelper helper, final Item item) {
        final Vec3 at = Vec3.atCenterOf(helper.absolutePos(TARGET_POS));
        helper.getLevel()
                .addFreshEntity(
                        new ItemEntity(
                                helper.getLevel(), at.x(), at.y(), at.z(), new ItemStack(item)));
    }

    private static int leafDrops(final ServerPlayer player) {
        return player.getInventory().countItem(Items.OAK_SAPLING)
                + player.getInventory().countItem(Items.STICK)
                + player.getInventory().countItem(Items.APPLE);
    }

    private static void checkDropped(
            final GameTestHelper helper, final Item item, final int expected) {
        final int actual =
                helper.getLevel().getEntitiesOfClass(ItemEntity.class, dropArea(helper)).stream()
                        .map(ItemEntity::getItem)
                        .filter(stack -> stack.is(item))
                        .mapToInt(ItemStack::getCount)
                        .sum();
        check(
                actual == expected,
                "Expected " + expected + " " + item + " in the world, found " + actual);
    }

    private static void discardDrops(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        level.getEntitiesOfClass(ItemEntity.class, dropArea(helper)).forEach(ItemEntity::discard);
        level.getEntitiesOfClass(ExperienceOrb.class, dropArea(helper))
                .forEach(ExperienceOrb::discard);
    }

    private static AABB dropArea(final GameTestHelper helper) {
        return new AABB(helper.absolutePos(TARGET_POS)).inflate(3.0D).intersect(helper.getBounds());
    }
}

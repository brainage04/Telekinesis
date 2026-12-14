package io.github.brainage04.telekinesis;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.drops.DropCapture;
import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.platform.ITelekinesisPlatform;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class TelekinesisBehaviorGameTests {
    private static final BlockPos DROP_POS = new BlockPos(1, 1, 1);

    private TelekinesisBehaviorGameTests() {}

    public static void personalCommandsAndOperatorPermissions(final GameTestHelper helper) {
        final GameTestPlayer fixture =
                GameTestPlayer.join(helper, "TkCommands").gameMode(GameType.SURVIVAL);
        final ServerPlayer player = fixture.player();
        final boolean previousGlobal = TelekinesisConfigManager.config().enabled();
        final boolean previousPersonal = TelekinesisPlayerSettings.isEnabled(player);
        final CommandSourceStack source = player.createCommandSourceStack();
        try {
            TelekinesisConfigManager.setEnabled(true);
            fixture.clearMessages();
            run(helper, source, "telekinesis disable");
            check(
                    !TelekinesisPlayerSettings.isEffective(player),
                    "Disable must affect the player's drops");
            check(
                    fixture.received(
                            "["
                                    + Telekinesis.MOD_NAME
                                    + "] Your Telekinesis preference is now disabled."),
                    "The player must be told about the change, got " + fixture.messageTexts());
            run(helper, source, "telekinesis toggle");
            check(
                    TelekinesisPlayerSettings.isEffective(player),
                    "Toggle must restore the personal setting");
            run(helper, source, "telekinesis enable");
            run(helper, source, "telekinesis status");
            run(helper, source, "telekinesis help");
            try {
                helper.getLevel()
                        .getServer()
                        .getCommands()
                        .getDispatcher()
                        .execute("telekinesis config enabled disable", source);
                throw new AssertionError("A non-operator must not change the server setting");
            } catch (CommandSyntaxException expected) {
                check(
                        TelekinesisConfigManager.config().enabled(),
                        "Rejected config command must not mutate state");
            }
        } finally {
            TelekinesisPlayerSettings.setEnabled(player, previousPersonal);
            TelekinesisConfigManager.setEnabled(previousGlobal);
            fixture.close();
        }
        helper.succeed();
    }

    public static void operatorCommandsSaveAndReload(final GameTestHelper helper) {
        final boolean previous = TelekinesisConfigManager.config().enabled();
        final GameTestPlayer fixture = GameTestPlayer.join(helper, "TkOperator");
        final CommandSourceStack source =
                fixture.player()
                        .createCommandSourceStack()
                        .withPermission(PermissionSet.ALL_PERMISSIONS);
        final CommandSourceStack console =
                helper.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();
        try {
            run(helper, console, "telekinesis config enabled disable");
            check(
                    !TelekinesisConfigManager.config().enabled(),
                    "Console disable must change the global setting");
            run(helper, console, "telekinesis config reload");
            check(
                    !TelekinesisConfigManager.config().enabled(),
                    "Console reload must preserve the saved disabled setting");
            run(helper, console, "telekinesis config enabled toggle");
            check(
                    TelekinesisConfigManager.config().enabled(),
                    "Console toggle must enable the mod");
            run(helper, console, "telekinesis config enabled enable");
            run(helper, console, "telekinesis config status");
            run(helper, console, "telekinesis config enabled status");
            run(helper, console, "telekinesis config enabled");
            run(helper, source, "telekinesis config enabled disable");
            check(
                    !TelekinesisConfigManager.config().enabled(),
                    "Operator disable must change the global setting");
            run(helper, source, "telekinesis config reload");
            check(
                    !TelekinesisConfigManager.config().enabled(),
                    "Reload must preserve the saved disabled setting");
            run(helper, source, "telekinesis config enabled toggle");
            check(
                    TelekinesisConfigManager.config().enabled(),
                    "Operator toggle must enable the mod");
            run(helper, source, "telekinesis config enabled enable");
            fixture.clearMessages();
            run(helper, source, "telekinesis config status");
            expectServerWideMessage(fixture, "enabled");
            fixture.clearMessages();
            run(helper, source, "telekinesis config enabled status");
            expectServerWideMessage(fixture, "enabled");
            fixture.clearMessages();
            run(helper, source, "telekinesis config enabled");
            expectServerWideMessage(fixture, "enabled");
            TelekinesisConfigManager.setEnabled(false);
            fixture.clearMessages();
            run(helper, source, "telekinesis config enabled status");
            expectServerWideMessage(fixture, "disabled");
            check(
                    !TelekinesisConfigManager.config().enabled(),
                    "Querying the setting must not change it");
            TelekinesisConfigManager.setEnabled(true);
            try {
                helper.getLevel()
                        .getServer()
                        .getCommands()
                        .getDispatcher()
                        .execute("telekinesis disable", console);
                throw new AssertionError("The console must not have a personal preference");
            } catch (CommandSyntaxException expected) {
                check(
                        TelekinesisConfigManager.config().enabled(),
                        "Console personal command must not disable the server");
            }
        } finally {
            TelekinesisConfigManager.setEnabled(previous);
            fixture.close();
        }
        helper.succeed();
    }

    private static void expectServerWideMessage(final GameTestPlayer fixture, final String state) {
        final String expected =
                "[" + Telekinesis.MOD_NAME + "] Server-wide Telekinesis is " + state + ".";
        check(
                fixture.received(expected),
                "Expected \"" + expected + "\" but got " + fixture.messageTexts());
    }

    public static void partialInventoryConservesOverflow(final GameTestHelper helper) {
        final ServerPlayer player = enabledPlayer(helper);
        for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 62));
        final Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 1)));
        player.setPos(feet);
        helper.setBlock(DROP_POS, Blocks.CHEST);
        helper.getBlockEntity(DROP_POS, ChestBlockEntity.class)
                .setItem(0, new ItemStack(Items.DIAMOND, 6));
        destroy(helper, player);
        check(
                player.getInventory().getItem(1).getCount() == 64,
                "Available stack space must receive exactly two diamonds");
        int remaining = 0;
        for (ItemEntity entity :
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, new AABB(feet, feet).inflate(1))) {
            if (entity.getItem().is(Items.DIAMOND)) {
                remaining += entity.getItem().getCount();
                check(
                        entity.position().distanceToSqr(feet) < 0.01,
                        "Overflow must be at the player's feet");
                check(entity.getDeltaMovement().equals(Vec3.ZERO), "Overflow must not fly away");
            }
        }
        check(remaining == 4, "Exactly four overflow diamonds must remain in the world");
        helper.succeed();
    }

    public static void silkTouchPreservesLootAndSuppressesExperience(final GameTestHelper helper) {
        final ServerPlayer player = enabledPlayer(helper);
        final ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SILK_TOUCH),
                1);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        helper.setBlock(DROP_POS, Blocks.DIAMOND_ORE);
        final int before = player.totalExperience;
        destroy(helper, player);
        check(
                player.getInventory().countItem(Items.DIAMOND_ORE) == 1,
                "Silk Touch must collect the ore, not diamonds");
        check(
                player.getInventory().countItem(Items.DIAMOND) == 0,
                "Silk Touch must not add normal loot too");
        check(player.totalExperience == before, "Silk Touch must not award ore experience");
        helper.succeed();
    }

    public static void experienceRepairsMendingBeforeAwardingPoints(final GameTestHelper helper) {
        final ServerPlayer player = enabledPlayer(helper);
        final ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.MENDING),
                1);
        pickaxe.setDamageValue(100);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        helper.setBlock(DROP_POS, Blocks.DIAMOND_ORE);
        final int before = player.totalExperience;
        destroy(helper, player);
        check(
                pickaxe.getDamageValue() < 100,
                "Ore experience must repair the equipped Mending tool");
        check(
                player.totalExperience == before,
                "Experience consumed by Mending must not be awarded twice");
        helper.succeed();
    }

    public static void unrelatedSpawnsRemainInWorldAfterBreak(final GameTestHelper helper) {
        final ServerPlayer player = enabledPlayer(helper);
        helper.setBlock(DROP_POS, Blocks.CHEST);
        destroy(helper, player);
        final Vec3 position = Vec3.atCenterOf(helper.absolutePos(DROP_POS));
        final ItemEntity item =
                new ItemEntity(
                        helper.getLevel(),
                        position.x,
                        position.y,
                        position.z,
                        new ItemStack(Items.EMERALD));
        check(
                helper.getLevel().addFreshEntity(item),
                "Unrelated items must not be captured after a block break");
        final ExperienceOrb orb = new ExperienceOrb(helper.getLevel(), position, Vec3.ZERO, 5);
        check(
                helper.getLevel().addFreshEntity(orb),
                "Unrelated experience must not be captured after a block break");
        check(
                player.getInventory().countItem(Items.EMERALD) == 0,
                "Unrelated emerald must not enter the player's inventory");
        helper.succeed();
    }

    public static void nestedBreaksRestoreOuterPlayer(final GameTestHelper helper) {
        final ServerPlayer outer = enabledPlayer(helper);
        final ServerPlayer inner = enabledPlayer(helper);
        final Vec3 position = Vec3.atCenterOf(helper.absolutePos(DROP_POS));
        DropCapture.begin(outer);
        try {
            DropCapture.begin(inner);
            try {
                helper.getLevel()
                        .addFreshEntity(
                                new ItemEntity(
                                        helper.getLevel(),
                                        position.x,
                                        position.y,
                                        position.z,
                                        new ItemStack(Items.EMERALD)));
            } finally {
                DropCapture.end();
            }
            helper.getLevel()
                    .addFreshEntity(
                            new ItemEntity(
                                    helper.getLevel(),
                                    position.x,
                                    position.y,
                                    position.z,
                                    new ItemStack(Items.DIAMOND)));
        } finally {
            DropCapture.end();
        }
        check(
                inner.getInventory().countItem(Items.EMERALD) == 1,
                "Nested drop must belong to the inner breaker");
        check(
                inner.getInventory().countItem(Items.DIAMOND) == 0,
                "Nested breaker must not retain the outer scope");
        check(
                outer.getInventory().countItem(Items.DIAMOND) == 1,
                "Outer breaker must be restored after nested break");
        helper.succeed();
    }

    public static void preferencesSurviveServerLifecycle(final GameTestHelper helper) {
        final ServerPlayer player = player(helper);
        final LifecycleCallbacks callbacks = new LifecycleCallbacks();
        TelekinesisPlayerSettings.initialize(callbacks);
        final MinecraftServer server = helper.getLevel().getServer();
        callbacks.started.accept(server);
        try {
            check(TelekinesisPlayerSettings.setEnabled(player, false), "Preference must be saved");
            callbacks.stopping.accept(server);
            check(
                    TelekinesisPlayerSettings.isEnabled(player),
                    "Stopping must clear the loaded preferences");
            callbacks.started.accept(server);
            check(
                    !TelekinesisPlayerSettings.isEnabled(player),
                    "Restart must reload the disabled preference from disk");
            final Path file = callbacks.directory.resolve("telekinesis-players.json");
            final String saved = Files.readString(file);
            final String edited = saved.replace("\"enabled\": false", "\"enabled\": true");
            check(!edited.equals(saved), "The saved file must hold the disabled preference");
            Files.writeString(file, edited);
            check(TelekinesisPlayerSettings.reload(), "A valid hand edit must reload");
            check(
                    TelekinesisPlayerSettings.isEnabled(player),
                    "Reload must apply the hand-edited preference");
            Files.writeString(file, "{broken");
            check(!TelekinesisPlayerSettings.reload(), "A broken hand edit must fail to reload");
            check(
                    !TelekinesisPlayerSettings.setEnabled(player, false),
                    "A change after a failed reload must report not saved");
            check(
                    !TelekinesisPlayerSettings.isEnabled(player),
                    "The change must still apply this session");
            callbacks.stopping.accept(server);
            check(
                    Files.readString(file).equals("{broken"),
                    "Neither the change nor shutdown may overwrite the unreadable file");
        } catch (IOException exception) {
            throw new AssertionError("Could not edit the preference file", exception);
        } finally {
            callbacks.close(server);
        }
        helper.succeed();
    }

    public static void unreadablePreferencesAreNotOverwritten(final GameTestHelper helper) {
        final LifecycleCallbacks callbacks = new LifecycleCallbacks();
        TelekinesisPlayerSettings.initialize(callbacks);
        final MinecraftServer server = helper.getLevel().getServer();
        final Path file = callbacks.directory.resolve("telekinesis-players.json");
        callbacks.started.accept(server);
        final ServerPlayer player = player(helper);
        try {
            final byte[] original = Files.readAllBytes(file);
            try {
                for (String document :
                        new String[] {"{broken", "{\"schemaVersion\":2,\"players\":{}}"}) {
                    Files.writeString(file, document);
                    callbacks.started.accept(server);
                    check(
                            !TelekinesisPlayerSettings.setEnabled(player, false),
                            "Unreadable state must not be replaced by a preference command");
                    check(
                            !TelekinesisPlayerSettings.isEnabled(player),
                            "The unsaved preference must still apply this session");
                    check(
                            !TelekinesisPlayerSettings.reload(),
                            "Reloading an unreadable file must fail");
                    check(
                            !TelekinesisPlayerSettings.isEnabled(player),
                            "A failed reload must keep the in-memory preference");
                    callbacks.stopping.accept(server);
                    check(
                            Files.readString(file).equals(document),
                            "Shutdown must preserve unreadable or newer-schema state");
                }
            } finally {
                Files.write(file, original);
                callbacks.started.accept(server);
            }
        } catch (IOException exception) {
            throw new AssertionError("Could not exercise preference file recovery", exception);
        } finally {
            callbacks.close(server);
        }
        helper.succeed();
    }

    public static void preferencesFromPreviousVersionLoad(final GameTestHelper helper) {
        final LifecycleCallbacks callbacks = new LifecycleCallbacks();
        TelekinesisPlayerSettings.initialize(callbacks);
        final MinecraftServer server = helper.getLevel().getServer();
        final Path file = callbacks.directory.resolve("telekinesis-players.json");
        callbacks.started.accept(server);
        final ServerPlayer player = player(helper);
        try {
            final byte[] original = Files.readAllBytes(file);
            try {
                final String previous =
                        "{\n  \"schemaVersion\": 1,\n  \"players\": {\n    \""
                                + player.getUUID()
                                + "\": {\n      \"lastKnownName\": \"Legacy\",\n      \"enabled\": false\n    }\n  }\n}";
                Files.writeString(file, previous);
                callbacks.started.accept(server);
                check(
                        !TelekinesisPlayerSettings.isEnabled(player),
                        "The previous version's preference must load");
                callbacks.stopping.accept(server);
                check(
                        Files.readString(file).equals(previous),
                        "Saving unchanged preferences must keep the file's format");
            } finally {
                Files.write(file, original);
                callbacks.started.accept(server);
            }
        } catch (IOException exception) {
            throw new AssertionError("Could not exercise the preference file", exception);
        } finally {
            callbacks.close(server);
        }
        helper.succeed();
    }

    private static ServerPlayer player(final GameTestHelper helper) {
        return (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
    }

    private static ServerPlayer enabledPlayer(final GameTestHelper helper) {
        TelekinesisConfigManager.setEnabled(true);
        final ServerPlayer player = player(helper);
        TelekinesisPlayerSettings.setEnabled(player, true);
        player.getInventory().clearContent();
        return player;
    }

    private static void destroy(final GameTestHelper helper, final ServerPlayer player) {
        check(
                player.gameMode.destroyBlock(helper.absolutePos(DROP_POS)),
                "Expected the test block to break");
    }

    private static void run(
            final GameTestHelper helper, final CommandSourceStack source, final String command) {
        try {
            check(
                    helper.getLevel()
                                    .getServer()
                                    .getCommands()
                                    .getDispatcher()
                                    .execute(command, source)
                            > 0,
                    "Command failed: " + command);
        } catch (CommandSyntaxException exception) {
            throw new AssertionError("Command failed: " + command, exception);
        }
    }

    private static void check(final boolean value, final String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static final class LifecycleCallbacks implements ITelekinesisPlatform {
        private static final Path DIRECTORY = createDirectory();
        private Consumer<MinecraftServer> started;
        private Consumer<MinecraftServer> stopping;
        private final Path directory = DIRECTORY;

        private static Path createDirectory() {
            try {
                final Path created = Files.createTempDirectory("telekinesis-gametest");
                Runtime.getRuntime().addShutdownHook(new Thread(() -> deleteTree(created)));
                return created;
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }

        private static void deleteTree(final Path root) {
            try (Stream<Path> paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }

        private void close(final MinecraftServer server) {
            this.stopping.accept(server);
            try {
                Files.deleteIfExists(this.directory.resolve("telekinesis-players.json"));
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
            this.started.accept(server);
        }

        @Override
        public Path configDirectory() {
            return this.directory;
        }

        @Override
        public void registerCommands(
                final Consumer<CommandDispatcher<CommandSourceStack>> callback) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void registerServerStarted(final Consumer<MinecraftServer> callback) {
            this.started = callback;
        }

        @Override
        public void registerServerStopping(final Consumer<MinecraftServer> callback) {
            this.stopping = callback;
        }
    }
}

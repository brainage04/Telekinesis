package io.github.brainage04.telekinesis;

import static io.github.brainage04.telekinesis.TelekinesisDropGameTests.check;
import static io.github.brainage04.telekinesis.TelekinesisDropGameTests.enabledPlayer;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.gametest.CommandAnswers;
import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.brainagelib.platform.IServerPlatform;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.gametest.ServerGameTest;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.FunctionCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class TelekinesisSettingsGameTests {
    private static final List<String> PLAYER_USAGES =
            List.of("/telekinesis status", "/telekinesis <enable|disable|toggle>");
    private static final List<String> OPERATOR_USAGES =
            List.of(
                    "/telekinesis config",
                    "/telekinesis config enabled <enable|disable>",
                    "/telekinesis config reload");
    private static final BlockPos PLAYER_POS = new BlockPos(1, 1, 1);

    private TelekinesisSettingsGameTests() {}

    @ServerGameTest
    public static void personalCommandsChangeOnlyThePlayersPreference(final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkCommands", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            final CommandSourceStack source = player.createCommandSourceStack();
            final String preference = "Your Telekinesis preference is now ";
            expect(fixture, source, "disable", preference + "Off.");
            check(!TelekinesisPlayerSettings.isEnabled(player), "Disable must be stored");
            expect(fixture, source, "toggle", preference + "On.");
            check(TelekinesisPlayerSettings.isEnabled(player), "Toggle must be stored");
            expect(fixture, source, "toggle", preference + "Off.");

            TelekinesisConfigManager.setEnabled(false);
            expect(fixture, source, "enable", preference + "On. It is turned off on this server.");
            for (String status : new String[] {"", "status"}) {
                expect(fixture, source, status, "Telekinesis: Off (turned off on this server)");
                expectHint(fixture, "Your own setting is On");
            }
            expect(fixture, source, "disable", preference + "Off.");
            expect(fixture, source, "", "Telekinesis: Off (turned off on this server)");
            expectHint(fixture, "Your own setting is Off");
            expect(fixture, source, "enable", preference + "On. It is turned off on this server.");
            expect(fixture, source, "help", "Player commands:");
            checkNamesTheModOnce(fixture);
            checkUsages(fixture, PLAYER_USAGES);
            check(
                    fixture.messageTexts().stream().noneMatch(line -> line.contains("config")),
                    "A player must not see operator commands, got " + fixture.messageTexts());
            expectRejected(source, "config enabled enable");
            check(
                    !TelekinesisConfigManager.config().enabled(),
                    "A non-operator must not change the server setting");
        } finally {
            TelekinesisConfigManager.setEnabled(true);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void operatorCommandsChangeAndReloadTheServerSetting(
            final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkOperator", PLAYER_POS)) {
            final CommandSourceStack source =
                    fixture.player()
                            .createCommandSourceStack()
                            .withPermission(PermissionSet.ALL_PERMISSIONS);
            final String now = "Server-wide Telekinesis is now ";
            expect(fixture, source, "config enabled disable", now + "Off.");
            expect(
                    fixture,
                    source,
                    "config reload",
                    "Reloaded telekinesis.json and telekinesis-players.json."
                            + " Server-wide Telekinesis is Off.");
            for (String query :
                    new String[] {
                        "config", "config status", "config enabled", "config enabled status"
                    }) {
                expect(fixture, source, query, "Server-wide Telekinesis: Off");
                check(
                        !TelekinesisConfigManager.config().enabled(),
                        "Querying the setting must not change it");
            }
            expect(fixture, source, "config enabled toggle", now + "On.");
            expect(fixture, source, "config enabled toggle", now + "Off.");
            expect(fixture, source, "config enabled enable", now + "On.");
            expect(fixture, source, "config status", "Server-wide Telekinesis: On");
            expect(fixture, source, "help", "Player commands:");
            checkNamesTheModOnce(fixture);
            checkUsages(fixture, PLAYER_USAGES);
            checkUsages(fixture, OPERATOR_USAGES);
            check(
                    fixture.received("/telekinesis config reload - re-read the settings files"),
                    "The reload line must say what it does, got " + fixture.messageTexts());

            expectAFailedServerWideSave(fixture, source);

            final CommandSourceStack console =
                    helper.getLevel().getServer().createCommandSourceStack();
            expectRejected(console, "disable");
            check(
                    TelekinesisConfigManager.config().enabled(),
                    "A personal command from the console must not disable the server");
            check(execute(console, "config enabled disable") == 1, "The console may disable it");
            check(!TelekinesisConfigManager.config().enabled(), "The console may disable the mod");
        } finally {
            TelekinesisConfigManager.setEnabled(true);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void everyCommandAnswersInTheSharedStyle(final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkStyle", PLAYER_POS)) {
            CommandAnswers.check(
                    fixture,
                    Set.of("telekinesis"),
                    List.of(
                            "telekinesis",
                            "telekinesis status",
                            "telekinesis help",
                            "telekinesis disable",
                            "telekinesis enable",
                            "telekinesis toggle",
                            "telekinesis config",
                            "telekinesis config status",
                            "telekinesis config enabled",
                            "telekinesis config enabled status",
                            "telekinesis config enabled disable",
                            "telekinesis config enabled enable",
                            "telekinesis config enabled toggle",
                            "telekinesis config reload"));
        } finally {
            TelekinesisConfigManager.setEnabled(true);
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void operatorsAndTheConsoleMayConfigureTheServer(final GameTestHelper helper) {
        final BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, Blocks.COMMAND_BLOCK);
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkLevels", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            final CommandSourceStack operator =
                    player.createCommandSourceStack()
                            .withPermission(LevelBasedPermissionSet.GAMEMASTER);
            final CommandSourceStack block =
                    helper.getBlockEntity(pos, CommandBlockEntity.class)
                            .getCommandBlock()
                            .createCommandSourceStack(helper.getLevel(), CommandSource.NULL);
            final MinecraftServer server = helper.getLevel().getServer();
            final String command = "config status";
            check(execute(operator, command) == 1, "A level 2 player may configure");
            check(
                    execute(server.createCommandSourceStack(), command) == 1,
                    "The console may configure");
            expectRejected(operator.withPermission(LevelBasedPermissionSet.MODERATOR), command);
            expectRejected(block, command);
            expectRejected(block.withEntity(player), command);
            expectRejected(FunctionCommand.modifySenderForExecution(operator), command);
            expectRejected(server.getFunctions().getGameLoopSender(), command);
            final CommandSourceStack compilation =
                    new CommandSourceStack(
                            CommandSource.NULL,
                            Vec3.ZERO,
                            Vec2.ZERO,
                            null,
                            LevelBasedPermissionSet.OWNER,
                            Component.empty(),
                            null);
            boolean compilationRejected = false;
            try {
                server.getCommands()
                        .parseBox()
                        .parse(
                                "telekinesis " + command,
                                ParseContext.of(server.createCommandSourceStack()))
                        .unpack()
                        .executeAll(compilation, (context, success, result) -> {});
            } catch (CommandSyntaxException expected) {
                compilationRejected = true;
            }
            check(
                    compilationRejected,
                    "A function must not run the command at level 4 without a server either");
        }
        helper.succeed();
    }

    /// The first document is the format of the released versions, so their players keep their
    /// preferences.
    @ServerGameTest
    public static void preferencesSurviveRestartsAndUnreadableEdits(final GameTestHelper helper) {
        try {
            restartAndEditPreferences(helper);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        helper.succeed();
    }

    private static void restartAndEditPreferences(final GameTestHelper helper) throws IOException {
        final Path directory = Path.of("telekinesis-gametest");
        final Path file = directory.resolve("telekinesis-players.json");
        Files.createDirectories(file.getParent());
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkSaved", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            final CommandSourceStack source =
                    player.createCommandSourceStack().withPermission(PermissionSet.ALL_PERMISSIONS);
            final String disabled =
                    """
                    {
                      "schemaVersion": 1,
                      "players": {
                        "%s": {
                          "lastKnownName": "TkSaved",
                          "enabled": false
                        }
                      }
                    }"""
                            .formatted(player.getUUID());
            final String enabled = disabled.replace("false", "true");
            Files.writeString(file, disabled);
            TelekinesisPlayerSettings.start(directory);
            expectPreference(player, false);

            check(TelekinesisPlayerSettings.setEnabled(player, true), "The change must be saved");
            check(Files.readString(file).equals(enabled), "The file's format must not change");
            Files.writeString(file, disabled);
            check(TelekinesisPlayerSettings.reload(), "A valid edit must reload");
            expectPreference(player, false);

            Files.writeString(file, "{broken");
            expectFailure(
                    fixture,
                    source,
                    "config reload",
                    "Could not reload telekinesis-players.json; the current values were preserved."
                            + " telekinesis.json was reloaded.");
            expectPreference(player, false);
            expectFailure(
                    fixture,
                    source,
                    "enable",
                    "Your preference is On for this session, but it could not be saved.");
            expectPreference(player, true);
            TelekinesisPlayerSettings.stop();
            check(
                    Files.readString(file).equals("{broken"),
                    "Neither a change nor shutdown may overwrite the unreadable file");

            for (String unreadable :
                    new String[] {"{broken", "{\"schemaVersion\":2,\"players\":{}}"}) {
                Files.writeString(file, unreadable);
                TelekinesisPlayerSettings.start(directory);
                check(
                        !TelekinesisPlayerSettings.setEnabled(player, false),
                        "A change after an unreadable start must report not saved");
                expectPreference(player, false);
                TelekinesisPlayerSettings.stop();
                check(
                        Files.readString(file).equals(unreadable),
                        "A file unreadable at startup must not be overwritten");
            }

            Files.writeString(file, disabled);
            TelekinesisPlayerSettings.start(directory);
            expectPreference(player, false);
            check(TelekinesisPlayerSettings.setEnabled(player, true), "A restart must save again");
            Files.writeString(file, "{broken");
            check(!TelekinesisPlayerSettings.reload(), "A broken edit must fail to reload");
            Files.writeString(file, enabled);
            check(TelekinesisPlayerSettings.reload(), "A repaired file must reload");
            check(
                    TelekinesisPlayerSettings.setEnabled(player, false),
                    "A repaired file must be saved to again");
            TelekinesisPlayerSettings.stop();
            expectPreference(player, true);
        } finally {
            Files.deleteIfExists(file);
            TelekinesisPlayerSettings.start(IServerPlatform.get().configDirectory());
        }
    }

    private static void expectAFailedServerWideSave(
            final GameTestPlayer fixture, final CommandSourceStack source) {
        final Path file = IServerPlatform.get().configDirectory().resolve("telekinesis.json");
        try {
            final String saved = Files.readString(file);
            try {
                Files.writeString(file, "{broken");
                check(!TelekinesisConfigManager.reload(), "A broken edit must fail to reload");
                expectFailure(
                        fixture,
                        source,
                        "config enabled disable",
                        "Server-wide Telekinesis is Off for this session,"
                                + " but the configuration could not be saved.");
                check(!TelekinesisConfigManager.config().enabled(), "It applies for the session");
                check(
                        Files.readString(file).equals("{broken"),
                        "A change may not overwrite the unreadable file");
            } finally {
                Files.writeString(file, saved);
                check(TelekinesisConfigManager.reload(), "The restored file must load");
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void expectPreference(final ServerPlayer player, final boolean enabled) {
        check(
                TelekinesisPlayerSettings.isEnabled(player) == enabled,
                "The player's preference must be " + (enabled ? "enabled" : "disabled"));
    }

    private static void expectHint(final GameTestPlayer fixture, final String hint) {
        final AtomicBoolean found = new AtomicBoolean();
        for (final Component message : fixture.messages()) {
            message.visitWithoutResult(
                    (style, segment) -> {
                        if (style.getHoverEvent() instanceof HoverEvent.ShowText shown
                                && shown.value().getString().contains(hint)) {
                            found.set(true);
                        }
                        return Optional.empty();
                    },
                    Style.EMPTY);
        }
        check(found.get(), "Expected the hint \"" + hint + "\" on " + fixture.messageTexts());
    }

    private static void checkUsages(final GameTestPlayer fixture, final List<String> usages) {
        for (final String usage : usages) {
            final long lines =
                    fixture.messageTexts().stream()
                            .filter(line -> line.startsWith(usage + " - "))
                            .count();
            check(lines == 1, usage + " needs one line, got " + fixture.messageTexts());
        }
    }

    private static void checkNamesTheModOnce(final GameTestPlayer fixture) {
        final List<String> lines = fixture.messageTexts();
        check(
                lines.getFirst().startsWith("[Telekinesis] ")
                        && lines.stream().filter(line -> line.contains("[Telekinesis]")).count()
                                == 1,
                "Help must name the mod once, got " + lines);
    }

    private static void expect(
            final GameTestPlayer fixture,
            final CommandSourceStack source,
            final String command,
            final String message) {
        expectAnswer(fixture, source, command, 1, message);
    }

    private static void expectFailure(
            final GameTestPlayer fixture,
            final CommandSourceStack source,
            final String command,
            final String message) {
        expectAnswer(fixture, source, command, 0, message);
    }

    private static void expectAnswer(
            final GameTestPlayer fixture,
            final CommandSourceStack source,
            final String command,
            final int result,
            final String message) {
        fixture.clearMessages();
        check(
                execute(source, command) == result,
                "/telekinesis " + command + " must return " + result);
        check(
                fixture.received("[" + Telekinesis.MOD_NAME + "] " + message),
                "/telekinesis "
                        + command
                        + " must answer \""
                        + message
                        + "\", got "
                        + fixture.messageTexts());
    }

    private static void expectRejected(final CommandSourceStack source, final String command) {
        try {
            dispatch(source, command);
        } catch (CommandSyntaxException expected) {
            return;
        }
        throw new AssertionError("/telekinesis " + command + " must be rejected");
    }

    private static int execute(final CommandSourceStack source, final String command) {
        try {
            return dispatch(source, command);
        } catch (CommandSyntaxException exception) {
            throw new AssertionError("/telekinesis " + command + " failed", exception);
        }
    }

    private static int dispatch(final CommandSourceStack source, final String command)
            throws CommandSyntaxException {
        return CommandAnswers.execute(source, ("telekinesis " + command).trim());
    }
}

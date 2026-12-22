package io.github.brainage04.telekinesis;

import static io.github.brainage04.telekinesis.TelekinesisDropGameTests.check;
import static io.github.brainage04.telekinesis.TelekinesisDropGameTests.enabledPlayer;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.platform.ITelekinesisPlatform;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;

public final class TelekinesisSettingsGameTests {
    private static final BlockPos PLAYER_POS = new BlockPos(1, 1, 1);

    private TelekinesisSettingsGameTests() {}

    public static void personalCommandsChangeOnlyThePlayersPreference(final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkCommands", PLAYER_POS)) {
            final ServerPlayer player = fixture.player();
            final CommandSourceStack source = player.createCommandSourceStack();
            final String preference = "Your Telekinesis preference is now ";
            expect(fixture, source, "disable", preference + "disabled.");
            check(!TelekinesisPlayerSettings.isEnabled(player), "Disable must be stored");
            expect(fixture, source, "toggle", preference + "enabled.");
            check(TelekinesisPlayerSettings.isEnabled(player), "Toggle must be stored");
            expect(fixture, source, "toggle", preference + "disabled.");

            TelekinesisConfigManager.setEnabled(false);
            expect(
                    fixture,
                    source,
                    "enable",
                    preference + "enabled (the server-wide setting is disabled).");
            for (String status : new String[] {"", "status"}) {
                expect(
                        fixture,
                        source,
                        status,
                        "Server: disabled. Personal preference: enabled. Effective state: disabled.");
            }
            expect(fixture, source, "help", "Player commands:");
            expectRejected(source, "config enabled enable");
            check(
                    !TelekinesisConfigManager.config().enabled(),
                    "A non-operator must not change the server setting");
        } finally {
            TelekinesisConfigManager.setEnabled(true);
        }
        helper.succeed();
    }

    public static void operatorCommandsChangeAndReloadTheServerSetting(
            final GameTestHelper helper) {
        try (GameTestPlayer fixture = enabledPlayer(helper, "TkOperator", PLAYER_POS)) {
            final CommandSourceStack source =
                    fixture.player()
                            .createCommandSourceStack()
                            .withPermission(PermissionSet.ALL_PERMISSIONS);
            final String now = "Server-wide Telekinesis is now ";
            expect(fixture, source, "config enabled disable", now + "disabled.");
            expect(
                    fixture,
                    source,
                    "config reload",
                    "Reloaded telekinesis.json and telekinesis-players.json."
                            + " Server-wide Telekinesis is disabled.");
            for (String query :
                    new String[] {
                        "config", "config status", "config enabled", "config enabled status"
                    }) {
                expect(fixture, source, query, "Server-wide Telekinesis is disabled.");
                check(
                        !TelekinesisConfigManager.config().enabled(),
                        "Querying the setting must not change it");
            }
            expect(fixture, source, "config enabled toggle", now + "enabled.");
            expect(fixture, source, "config enabled toggle", now + "disabled.");
            expect(fixture, source, "config enabled enable", now + "enabled.");
            expect(fixture, source, "config status", "Server-wide Telekinesis is enabled.");

            final CommandSourceStack console =
                    helper.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();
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

    /// The first document is the format of the released versions, so their players keep their
    /// preferences.
    public static void preferencesSurviveRestartsAndUnreadableEdits(final GameTestHelper helper) {
        try {
            restartAndEditPreferences(helper);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        helper.succeed();
    }

    private static void restartAndEditPreferences(final GameTestHelper helper) throws IOException {
        final MinecraftServer server = helper.getLevel().getServer();
        final SettingsLifecycle lifecycle = new SettingsLifecycle();
        final Path file = lifecycle.configDirectory().resolve("telekinesis-players.json");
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
            TelekinesisPlayerSettings.initialize(lifecycle);
            lifecycle.started.accept(server);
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
                    "Your preference is enabled for this session, but it could not be saved.");
            expectPreference(player, true);
            lifecycle.stopping.accept(server);
            check(
                    Files.readString(file).equals("{broken"),
                    "Neither a change nor shutdown may overwrite the unreadable file");

            for (String unreadable :
                    new String[] {"{broken", "{\"schemaVersion\":2,\"players\":{}}"}) {
                Files.writeString(file, unreadable);
                lifecycle.started.accept(server);
                check(
                        !TelekinesisPlayerSettings.setEnabled(player, false),
                        "A change after an unreadable start must report not saved");
                expectPreference(player, false);
                lifecycle.stopping.accept(server);
                check(
                        Files.readString(file).equals(unreadable),
                        "A file unreadable at startup must not be overwritten");
            }

            Files.writeString(file, disabled);
            lifecycle.started.accept(server);
            expectPreference(player, false);
            check(TelekinesisPlayerSettings.setEnabled(player, true), "A restart must save again");
            Files.writeString(file, "{broken");
            check(!TelekinesisPlayerSettings.reload(), "A broken edit must fail to reload");
            Files.writeString(file, enabled);
            check(TelekinesisPlayerSettings.reload(), "A repaired file must reload");
            check(
                    TelekinesisPlayerSettings.setEnabled(player, false),
                    "A repaired file must be saved to again");
            lifecycle.stopping.accept(server);
            expectPreference(player, true);
        } finally {
            Files.deleteIfExists(file);
            lifecycle.started.accept(server);
        }
    }

    private static void expectPreference(final ServerPlayer player, final boolean enabled) {
        check(
                TelekinesisPlayerSettings.isEnabled(player) == enabled,
                "The player's preference must be " + (enabled ? "enabled" : "disabled"));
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
        return source.getServer()
                .getCommands()
                .getDispatcher()
                .execute(("telekinesis " + command).trim(), source);
    }

    private static final class SettingsLifecycle implements ITelekinesisPlatform {
        private Consumer<MinecraftServer> started;
        private Consumer<MinecraftServer> stopping;

        @Override
        public Path configDirectory() {
            return Path.of("telekinesis-gametest");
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

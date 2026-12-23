package io.github.brainage04.telekinesis.command;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.feedback.ModFeedback;
import io.github.brainage04.telekinesis.Telekinesis;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class TelekinesisCommand {
    public static final String COMMAND_NAME = "telekinesis";
    private static final String STATUS = "status";
    private static final String ENABLED = "enabled";
    private static final ModFeedback FEEDBACK = ModFeedback.create(Telekinesis.MOD_NAME);

    private TelekinesisCommand() {}

    public static void initialize(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal(COMMAND_NAME)
                        .executes(context -> showStatus(context.getSource()))
                        .then(literal(STATUS).executes(context -> showStatus(context.getSource())))
                        .then(literal("help").executes(context -> showHelp(context.getSource())))
                        .then(
                                literal("enable")
                                        .executes(
                                                context -> setPersonal(context.getSource(), true)))
                        .then(
                                literal("disable")
                                        .executes(
                                                context -> setPersonal(context.getSource(), false)))
                        .then(
                                literal("toggle")
                                        .executes(context -> togglePersonal(context.getSource())))
                        .then(
                                literal("config")
                                        .requires(TelekinesisCommand::mayConfigure)
                                        .executes(context -> showGlobalStatus(context.getSource()))
                                        .then(
                                                literal(STATUS)
                                                        .executes(
                                                                context ->
                                                                        showGlobalStatus(
                                                                                context
                                                                                        .getSource())))
                                        .then(enabledNode())
                                        .then(
                                                literal("reload")
                                                        .executes(
                                                                context ->
                                                                        reload(
                                                                                context
                                                                                        .getSource())))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> enabledNode() {
        return literal(ENABLED)
                .executes(context -> showGlobalStatus(context.getSource()))
                .then(literal(STATUS).executes(context -> showGlobalStatus(context.getSource())))
                .then(literal("enable").executes(context -> setGlobal(context.getSource(), true)))
                .then(literal("disable").executes(context -> setGlobal(context.getSource(), false)))
                .then(
                        literal("toggle")
                                .executes(
                                        context ->
                                                setGlobal(
                                                        context.getSource(),
                                                        !TelekinesisConfigManager.config()
                                                                .enabled())));
    }

    private static int showStatus(final CommandSourceStack source) {
        final ServerPlayer player = source.getPlayer();
        if (player == null) {
            return showGlobalStatus(source);
        }

        final boolean globalEnabled = TelekinesisConfigManager.config().enabled();
        final boolean personalEnabled = TelekinesisPlayerSettings.isEnabled(player);
        return FEEDBACK.neutral(
                source,
                "Server: %s. Personal preference: %s. Effective state: %s.",
                state(globalEnabled),
                state(personalEnabled),
                state(globalEnabled && personalEnabled));
    }

    private static int showGlobalStatus(final CommandSourceStack source) {
        return FEEDBACK.neutral(
                source,
                "Server-wide Telekinesis is %s.",
                state(TelekinesisConfigManager.config().enabled()));
    }

    private static int setPersonal(final CommandSourceStack source, final boolean enabled)
            throws CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        final boolean saved = TelekinesisPlayerSettings.setEnabled(player, enabled);
        FEEDBACK.click(player);
        if (!saved) {
            return FEEDBACK.failure(
                    source,
                    "Your preference is %s for this session, but it could not be saved.",
                    state(enabled));
        }
        return FEEDBACK.success(
                source,
                "Your Telekinesis preference is now %s%s.",
                false,
                state(enabled),
                TelekinesisConfigManager.config().enabled() || !enabled
                        ? ""
                        : " (the server-wide setting is disabled)");
    }

    private static int togglePersonal(final CommandSourceStack source)
            throws CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        return setPersonal(source, !TelekinesisPlayerSettings.isEnabled(player));
    }

    private static int setGlobal(final CommandSourceStack source, final boolean enabled) {
        final boolean saved = TelekinesisConfigManager.setEnabled(enabled);
        if (!saved) {
            return FEEDBACK.failure(
                    source,
                    "Server-wide Telekinesis is %s for this session, but the configuration could not be saved.",
                    state(enabled));
        }
        return FEEDBACK.success(source, "Server-wide Telekinesis is now %s.", true, state(enabled));
    }

    private static int reload(final CommandSourceStack source) {
        final boolean configLoaded = TelekinesisConfigManager.reload();
        final boolean playersLoaded = TelekinesisPlayerSettings.reload();
        if (!configLoaded || !playersLoaded) {
            return FEEDBACK.failure(
                    source,
                    "Could not reload %s; the current values were preserved.%s",
                    !configLoaded && !playersLoaded
                            ? "telekinesis.json and telekinesis-players.json"
                            : configLoaded ? "telekinesis-players.json" : "telekinesis.json",
                    configLoaded
                            ? " telekinesis.json was reloaded."
                            : playersLoaded ? " telekinesis-players.json was reloaded." : "");
        }
        return FEEDBACK.success(
                source,
                "Reloaded telekinesis.json and telekinesis-players.json. Server-wide Telekinesis is %s.",
                false,
                state(TelekinesisConfigManager.config().enabled()));
    }

    /**
     * Operators and the owner of a single-player world. Not command blocks, signs and functions,
     * since one file applies to every world.
     */
    private static boolean mayConfigure(final CommandSourceStack source) {
        // Functions run silent (FunctionCommand.java:107).
        if (source.isSilent()) {
            return false;
        }
        final ServerPlayer player = source.getPlayer();
        // A sign or /execute as names a player who did not send the command.
        if (player != null && source.withSource(player.commandSource()) == source) {
            return Commands.LEVEL_GAMEMASTERS.check(source.permissions())
                    || source.getServer().isSingleplayerOwner(player.nameAndId());
        }
        // The console and RCON. A command block has level 2.
        // A function is compiled without a server, at function-permission-level of server.properties
        // (Commands.createCompilationContext).
        return source.getServer() != null
                && Commands.LEVEL_OWNERS.check(source.permissions());
    }

    private static int showHelp(final CommandSourceStack source) {
        FEEDBACK.neutral(source, "Player commands:");
        FEEDBACK.neutral(
                source, "/telekinesis status – show server, personal, and effective states");
        FEEDBACK.neutral(
                source, "/telekinesis <enable|disable|toggle> – change your persistent preference");
        FEEDBACK.neutral(source, "/telekinesis config – settings for operators and world owners");
        return 1;
    }

    private static String state(final boolean enabled) {
        return enabled ? "enabled" : "disabled";
    }
}

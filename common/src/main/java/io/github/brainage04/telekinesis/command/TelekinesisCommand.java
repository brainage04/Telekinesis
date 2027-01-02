package io.github.brainage04.telekinesis.command;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.command.ConfigCommand;
import io.github.brainage04.brainagelib.feedback.AnswerRows;
import io.github.brainage04.brainagelib.feedback.AnswerRows.Cell;
import io.github.brainage04.brainagelib.feedback.AnswerRows.Link;
import io.github.brainage04.brainagelib.feedback.ModFeedback;
import io.github.brainage04.brainagelib.help.HelpPage;
import io.github.brainage04.brainagelib.platform.IServerPlatform;
import io.github.brainage04.telekinesis.Telekinesis;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

public final class TelekinesisCommand {
    public static final String COMMAND_NAME = "telekinesis";
    private static final String STATUS = "status";
    private static final String ENABLED = "enabled";
    private static final Component SERVER_WIDE = Component.literal("Server-wide Telekinesis");
    private static final ModFeedback FEEDBACK = ModFeedback.create(Telekinesis.MOD_NAME);

    private static final HelpPage HELP =
            HelpPage.create(FEEDBACK, COMMAND_NAME)
                    .command("/telekinesis status", "show whether it is on for you")
                    .command(
                            "/telekinesis <enable|disable|toggle>",
                            "turn it on or off",
                            "Only for you. The server's setting comes first.")
                    .operatorCommand("/telekinesis config", "show the server settings")
                    .operatorCommand(
                            "/telekinesis config enabled <enable|disable>",
                            "for everyone",
                            "Turns Telekinesis on or off for the whole server. toggle switches it.")
                    .operatorCommand(
                            "/telekinesis config reload",
                            "re-read the settings files",
                            "telekinesis.json and telekinesis-players.json");

    private TelekinesisCommand() {}

    public static void initialize(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal(COMMAND_NAME)
                        .executes(context -> showStatus(context.getSource()))
                        .then(literal(STATUS).executes(context -> showStatus(context.getSource())))
                        .then(literal("help").executes(context -> HELP.show(context.getSource())))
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
                                        .requires(IServerPlatform.get().settingsPermission())
                                        .executes(context -> showConfigStatus(context.getSource()))
                                        .then(
                                                literal(STATUS)
                                                        .executes(
                                                                context ->
                                                                        showConfigStatus(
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
                .executes(context -> showConfigStatus(context.getSource()))
                .then(literal(STATUS).executes(context -> showConfigStatus(context.getSource())))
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

        final boolean onServer = TelekinesisConfigManager.config().enabled();
        final boolean own = TelekinesisPlayerSettings.isEnabled(player);
        final Cell state =
                Cell.onOff(Component.literal("Telekinesis"), onServer && own)
                        .command("/telekinesis toggle");
        final List<Link> links = new ArrayList<>();
        if (onServer) {
            links.add(
                    own
                            ? Link.run("Turn off", "/telekinesis disable")
                            : Link.run("Turn on", "/telekinesis enable"));
        } else {
            state.note("turned off on this server")
                    .hint("Your own setting is " + (own ? "On" : "Off"));
        }
        if (ConfigCommand.mayChangeSettings(source)) {
            links.add(Link.run("Server settings", "/telekinesis config"));
        }
        return FEEDBACK.rows(source, AnswerRows.create().row(state).links(links));
    }

    private static int showConfigStatus(final CommandSourceStack source)
            throws CommandSyntaxException {
        requireConfigure(source);
        return showGlobalStatus(source);
    }

    private static int showGlobalStatus(final CommandSourceStack source) {
        return FEEDBACK.rows(
                source,
                AnswerRows.create()
                        .row(
                                Cell.onOff(SERVER_WIDE, TelekinesisConfigManager.config().enabled())
                                        .command("/telekinesis config enabled ")));
    }

    private static int setPersonal(final CommandSourceStack source, final boolean enabled)
            throws CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        final boolean saved = TelekinesisPlayerSettings.setEnabled(player, enabled);
        if (!saved) {
            return FEEDBACK.failure(
                    source,
                    Component.literal("Your preference is ")
                            .append(AnswerRows.onOff(enabled))
                            .append(" for this session, but it could not be saved."));
        }
        final MutableComponent answer =
                AnswerRows.nowOnOff(Component.literal("Your Telekinesis preference"), enabled);
        if (enabled && !TelekinesisConfigManager.config().enabled()) {
            answer.append(" It is turned off on this server.");
        }
        return FEEDBACK.success(source, answer, false);
    }

    private static int togglePersonal(final CommandSourceStack source)
            throws CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        return setPersonal(source, !TelekinesisPlayerSettings.isEnabled(player));
    }

    private static int setGlobal(final CommandSourceStack source, final boolean enabled)
            throws CommandSyntaxException {
        requireConfigure(source);
        final boolean saved = TelekinesisConfigManager.setEnabled(enabled);
        if (!saved) {
            return FEEDBACK.failure(
                    source,
                    SERVER_WIDE
                            .copy()
                            .append(" is ")
                            .append(AnswerRows.onOff(enabled))
                            .append(
                                    " for this session, but the configuration could not be saved."));
        }
        return FEEDBACK.success(source, AnswerRows.nowOnOff(SERVER_WIDE, enabled), true);
    }

    private static int reload(final CommandSourceStack source) throws CommandSyntaxException {
        requireConfigure(source);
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
                Component.literal("Reloaded telekinesis.json and telekinesis-players.json. ")
                        .append(SERVER_WIDE)
                        .append(" is ")
                        .append(AnswerRows.onOff(TelekinesisConfigManager.config().enabled()))
                        .append("."),
                false);
    }

    private static void requireConfigure(final CommandSourceStack source)
            throws CommandSyntaxException {
        if (!ConfigCommand.mayChangeSettings(source)) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().create();
        }
    }
}

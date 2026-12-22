package io.github.brainage04.telekinesis;

import io.github.brainage04.brainagelib.drops.DropPolicies;
import io.github.brainage04.brainagelib.help.ServerModHelpEntry;
import io.github.brainage04.brainagelib.help.ServerModHelpRegistry;
import io.github.brainage04.brainagelib.platform.IServerPlatform;
import io.github.brainage04.telekinesis.command.TelekinesisCommand;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.drop.TelekinesisDropPolicy;
import io.github.brainage04.telekinesis.player.TelekinesisPlayerSettings;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Telekinesis {
    public static final String MOD_ID = "telekinesis";
    public static final String MOD_NAME = "Telekinesis";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private Telekinesis() {}

    public static void initialize() {
        final IServerPlatform platform = IServerPlatform.get();
        final Path configDirectory = platform.configDirectory();
        LOGGER.info("{} initialising...", MOD_NAME);

        TelekinesisConfigManager.initialize(configDirectory);
        platform.onServerStarted(server -> TelekinesisPlayerSettings.start(configDirectory));
        platform.onServerStopping(server -> TelekinesisPlayerSettings.stop());
        platform.onRegisterCommands(
                (dispatcher, context, selection) -> TelekinesisCommand.initialize(dispatcher));
        DropPolicies.register(DropPolicies.DEFAULT_PRIORITY, TelekinesisDropPolicy.INSTANCE);
        ServerModHelpRegistry.register(
                new ServerModHelpEntry(
                        MOD_ID,
                        MOD_NAME,
                        "Sends drops and experience from blocks you mine, mobs you kill, decorations,"
                                + " armour stands and vehicles you break, and explosions you cause"
                                + " straight to you, and pays you for the leaves of a tree you felled.",
                        "/telekinesis help",
                        "/telekinesis config"));
        LOGGER.info("{} initialised.", MOD_NAME);
    }
}

package io.github.brainage04.telekinesis.player;

import io.github.brainage04.brainagelib.storage.JsonFile;
import io.github.brainage04.brainagelib.storage.WorldPlayerStore;
import io.github.brainage04.telekinesis.Telekinesis;
import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import io.github.brainage04.telekinesis.platform.ITelekinesisPlatform;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Each player's Telekinesis preference, stored in {@code config/telekinesis-players.json}. A file
 * that fails to load is kept unchanged; preference changes then apply for the session only.
 */
public final class TelekinesisPlayerSettings {
    private static final String FILE_NAME = "telekinesis-players.json";
    private static final WorldPlayerStore<PlayerPreference> STORE = newStore();
    private static Path file;
    private static boolean reloadFailed;

    private TelekinesisPlayerSettings() {}

    private static WorldPlayerStore<PlayerPreference> newStore() {
        return WorldPlayerStore.builder(
                        FILE_NAME, PlayerPreference.class, () -> new PlayerPreference(null, true))
                .description("Telekinesis player settings")
                .logger(Telekinesis.LOGGER)
                .build();
    }

    public static void initialize(final ITelekinesisPlatform platform) {
        file = platform.configDirectory().resolve(FILE_NAME);
        platform.registerServerStarted(TelekinesisPlayerSettings::start);
        platform.registerServerStopping(TelekinesisPlayerSettings::stop);
    }

    private static synchronized void start(final MinecraftServer server) {
        reloadFailed = false;
        STORE.load(file);
    }

    private static synchronized void stop(final MinecraftServer server) {
        if (!reloadFailed) {
            STORE.close();
        }
    }

    /**
     * Re-reads the players file. A file that fails to load is rejected before the store is touched,
     * because loading clears the in-memory preferences first. After a failed reload, changes stay
     * in memory and nothing is saved until a reload succeeds, so the unreadable file is kept.
     */
    public static synchronized boolean reload() {
        final JsonFile.ILoadResult<?> probe = newStore().load(file);
        if (probe instanceof JsonFile.ILoadResult.Invalid<?>
                || probe instanceof JsonFile.ILoadResult.IoError<?>) {
            reloadFailed = true;
            return false;
        }
        STORE.load(file);
        reloadFailed = false;
        return true;
    }

    public static boolean isEnabled(final ServerPlayer player) {
        return STORE.get(player.getUUID()).enabled();
    }

    public static boolean isEffective(final ServerPlayer player) {
        return TelekinesisConfigManager.config().enabled() && isEnabled(player);
    }

    public static synchronized boolean setEnabled(
            final ServerPlayer player, final boolean enabled) {
        STORE.put(player.getUUID(), new PlayerPreference(player.getGameProfile().name(), enabled));
        return !reloadFailed && STORE.save().saved();
    }

    private record PlayerPreference(String lastKnownName, boolean enabled) {}
}

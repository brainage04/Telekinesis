package io.github.brainage04.telekinesis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.telekinesis.config.TelekinesisConfigManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TelekinesisConfigManagerTest {
    @TempDir Path directory;

    @Test
    void changesArePersistedAndReloaded() throws IOException {
        Files.writeString(this.directory.resolve("telekinesis.json"), "{\"enabled\":true}");
        TelekinesisConfigManager.initialize(this.directory);
        assertTrue(TelekinesisConfigManager.setEnabled(false));
        assertFalse(Files.exists(this.directory.resolve("telekinesis.json.tmp")));
        TelekinesisConfigManager.config().setEnabled(true);
        assertTrue(TelekinesisConfigManager.reload());
        assertFalse(TelekinesisConfigManager.config().enabled());
    }

    @Test
    void malformedAndEmptyReloadPreserveCurrentSetting() throws IOException {
        final Path config = this.directory.resolve("telekinesis.json");
        Files.writeString(config, "{\"enabled\":false}");
        TelekinesisConfigManager.initialize(this.directory);
        for (String invalid : new String[] {"{broken", "null", ""}) {
            Files.writeString(config, invalid);
            assertFalse(TelekinesisConfigManager.reload());
            assertFalse(TelekinesisConfigManager.config().enabled());
        }
    }

    @Test
    void configWrittenByThePreviousVersionLoadsAndKeepsItsFormat() throws IOException {
        final Path config = this.directory.resolve("telekinesis.json");
        final String previous = "{\n  \"enabled\": false\n}";
        Files.writeString(config, previous);
        TelekinesisConfigManager.initialize(this.directory);
        assertFalse(TelekinesisConfigManager.config().enabled());
        assertTrue(TelekinesisConfigManager.setEnabled(false));
        assertEquals(previous, Files.readString(config));
    }

    @Test
    void configThatFailedToLoadIsNotOverwrittenUntilAReloadSucceeds() throws IOException {
        final Path config = this.directory.resolve("telekinesis.json");
        Files.writeString(config, "{\"enabled\":true}");
        TelekinesisConfigManager.initialize(this.directory);
        Files.writeString(config, "{broken");
        assertFalse(TelekinesisConfigManager.reload());
        assertFalse(TelekinesisConfigManager.setEnabled(false));
        assertFalse(
                TelekinesisConfigManager.config().enabled(), "The change applies for the session");
        assertEquals("{broken", Files.readString(config));
        Files.writeString(config, "{\"enabled\":true}");
        assertTrue(TelekinesisConfigManager.reload());
        assertTrue(TelekinesisConfigManager.setEnabled(false));
    }

    @Test
    void saveFailureReportsFailureButKeepsSessionSetting() throws IOException {
        final Path config = this.directory.resolve("telekinesis.json");
        Files.writeString(config, "{\"enabled\":true}");
        TelekinesisConfigManager.initialize(this.directory);
        Files.createDirectory(this.directory.resolve("telekinesis.json.tmp"));
        Files.writeString(
                this.directory.resolve("telekinesis.json.tmp/occupied"), "block replacement");
        assertFalse(TelekinesisConfigManager.setEnabled(false));
        assertFalse(TelekinesisConfigManager.config().enabled());
        assertTrue(Files.readString(config).contains("true"));
    }
}

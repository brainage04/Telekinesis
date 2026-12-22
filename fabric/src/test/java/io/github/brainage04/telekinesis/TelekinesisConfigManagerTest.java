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
    void aMissingSettingIsEnabledAndAMissingConfigIsCreated() throws IOException {
        final Path config = this.directory.resolve("telekinesis.json");
        Files.writeString(config, "{}");
        TelekinesisConfigManager.initialize(this.directory);
        assertTrue(TelekinesisConfigManager.config().enabled());
        Files.delete(config);
        TelekinesisConfigManager.initialize(this.directory);
        assertEquals("{\n  \"enabled\": true\n}", Files.readString(config));
    }

    /// The literal document is the format of the released versions.
    @Test
    void changesAreSavedAndReloadedInTheReleasedFormat() throws IOException {
        final Path config = this.directory.resolve("telekinesis.json");
        final String disabled = "{\n  \"enabled\": false\n}";
        final String enabled = "{\n  \"enabled\": true\n}";
        Files.writeString(config, disabled);
        TelekinesisConfigManager.initialize(this.directory);
        assertFalse(TelekinesisConfigManager.config().enabled());
        assertTrue(TelekinesisConfigManager.setEnabled(true));
        assertEquals(enabled, Files.readString(config));
        Files.writeString(config, disabled);
        assertTrue(TelekinesisConfigManager.reload());
        assertFalse(TelekinesisConfigManager.config().enabled());
    }

    @Test
    void unreadableConfigKeepsTheSettingAndIsNotOverwrittenUntilRepaired() throws IOException {
        final Path config = this.directory.resolve("telekinesis.json");
        Files.writeString(config, "{\"enabled\":false}");
        TelekinesisConfigManager.initialize(this.directory);
        for (String unreadable :
                new String[] {"{broken", "null", "", "[]", "{\"enabled\":\"yes\"}"}) {
            Files.writeString(config, unreadable);
            assertFalse(TelekinesisConfigManager.reload());
            assertFalse(TelekinesisConfigManager.config().enabled());
            assertFalse(TelekinesisConfigManager.setEnabled(false));
            assertEquals(unreadable, Files.readString(config));
        }
        assertFalse(TelekinesisConfigManager.setEnabled(true));
        assertTrue(TelekinesisConfigManager.config().enabled(), "It applies for the session");
        Files.writeString(config, "{\"enabled\":false}");
        assertTrue(TelekinesisConfigManager.reload());
        assertTrue(TelekinesisConfigManager.setEnabled(true));
    }
}

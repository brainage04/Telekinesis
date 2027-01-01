package io.github.brainage04.telekinesis.config;

public final class TelekinesisConfig {
    private boolean enabled = true;

    public boolean enabled() {
        return this.enabled;
    }

    public void setEnabled(final boolean enabled) {
        this.enabled = enabled;
    }
}

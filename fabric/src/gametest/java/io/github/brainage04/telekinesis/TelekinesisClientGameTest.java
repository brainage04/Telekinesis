package io.github.brainage04.telekinesis;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Runs the showcase film, which checks where the drops of every scene end up. */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class TelekinesisClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        TelekinesisShowcase.run(context);
    }
}

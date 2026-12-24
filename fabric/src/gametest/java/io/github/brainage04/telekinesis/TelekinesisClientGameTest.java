package io.github.brainage04.telekinesis;

import io.github.brainage04.brainagelib.gametest.ChatFit;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

@SuppressWarnings("UnstableApiUsage")
public final class TelekinesisClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                TelekinesisShowcase.serverProperties(),
                "Telekinesis recording GameTest",
                TelekinesisShowcase::buildWorld,
                server -> {
                    final List<String> help =
                            server.computeOnServer(
                                    minecraftServer ->
                                            ChatFit.answer(minecraftServer, "telekinesis help"));
                    context.runOnClient(_ -> ChatFit.check(help));
                    TelekinesisShowcase.film(context, server);
                });
    }
}

package io.github.brainage04.telekinesis;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Only a client has a single-player world with an owner. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class TelekinesisConfigAccessGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        if (GameTestRecorderEnvironment.isEnabled()) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runOnServer(TelekinesisConfigAccessGameTest::checkWithCheatsOff);
        }
    }

    private static void checkWithCheatsOff(final MinecraftServer server) {
        server.getWorldData().setAllowCommands(false);
        final ServerPlayer owner = server.getPlayerList().getPlayers().getFirst();
        final ServerPlayer guest =
                new ServerPlayer(
                        server,
                        owner.level(),
                        new GameProfile(UUID.randomUUID(), "LanGuest"),
                        owner.clientInformation());
        if (!mayConfigure(owner)) {
            throw new AssertionError("The owner may configure the world with cheats off");
        }
        if (mayConfigure(guest)) {
            throw new AssertionError("A LAN guest may not configure the world");
        }
    }

    private static boolean mayConfigure(final ServerPlayer player) {
        try {
            player.level()
                    .getServer()
                    .getCommands()
                    .getDispatcher()
                    .execute("telekinesis config status", player.createCommandSourceStack());
            return true;
        } catch (CommandSyntaxException refused) {
            return false;
        }
    }
}

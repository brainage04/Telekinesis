package io.github.brainage04.telekinesis.fabric;

import com.mojang.brigadier.CommandDispatcher;
import io.github.brainage04.telekinesis.platform.ITelekinesisPlatform;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;

public final class FabricTelekinesisPlatform implements ITelekinesisPlatform {
    public static final FabricTelekinesisPlatform INSTANCE = new FabricTelekinesisPlatform();

    private FabricTelekinesisPlatform() {}

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public void registerCommands(final Consumer<CommandDispatcher<CommandSourceStack>> callback) {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> callback.accept(dispatcher));
    }

    @Override
    public void registerServerStarted(final Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STARTED.register(callback::accept);
    }

    @Override
    public void registerServerStopping(final Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STOPPING.register(callback::accept);
    }
}

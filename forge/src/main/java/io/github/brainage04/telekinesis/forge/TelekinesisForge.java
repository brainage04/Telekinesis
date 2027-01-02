package io.github.brainage04.telekinesis.forge;

import io.github.brainage04.telekinesis.Telekinesis;
import net.minecraftforge.fml.common.Mod;

@Mod(Telekinesis.MOD_ID)
public final class TelekinesisForge {
    public TelekinesisForge() {
        Telekinesis.initialize();
    }
}

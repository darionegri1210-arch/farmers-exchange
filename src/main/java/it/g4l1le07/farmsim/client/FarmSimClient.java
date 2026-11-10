package it.g4l1le07.farmsim.client;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.util.ClientLevelAccess;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** Client entry point. Nothing outside this package may reference client-only classes. */
@Mod(value = FarmSimCore.MOD_ID, dist = Dist.CLIENT)
public final class FarmSimClient {
    public FarmSimClient() {
        ClientLevelAccess.install(() -> Minecraft.getInstance().level);
    }
}

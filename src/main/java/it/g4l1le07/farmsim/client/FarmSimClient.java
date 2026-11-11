package it.g4l1le07.farmsim.client;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.network.SyncedMarket;
import it.g4l1le07.farmsim.util.ClientLevelAccess;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client entry point. Nothing outside this package may reference client-only classes. */
@Mod(value = FarmSimCore.MOD_ID, dist = Dist.CLIENT)
public final class FarmSimClient {
    public FarmSimClient() {
        ClientLevelAccess.install(() -> Minecraft.getInstance().level);
        // The next server may not have the mod: do not show it the prices of the previous one.
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> SyncedMarket.clear());
    }
}

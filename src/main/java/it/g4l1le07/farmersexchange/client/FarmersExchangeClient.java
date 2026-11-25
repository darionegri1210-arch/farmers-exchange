package it.g4l1le07.farmersexchange.client;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.compat.ffb.FfbCompat;
import it.g4l1le07.farmersexchange.compat.ffb.client.MarketLockOverlay;
import it.g4l1le07.farmersexchange.compat.sellingbin.SellingBinCompat;
import it.g4l1le07.farmersexchange.compat.sellingbin.SellingBinTooltipReplacement;
import it.g4l1le07.farmersexchange.config.FarmersExchangeClientConfig;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import it.g4l1le07.farmersexchange.network.SyncedLicenses;
import it.g4l1le07.farmersexchange.network.SyncedMarket;
import it.g4l1le07.farmersexchange.util.ClientLevelAccess;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client entry point. Only this package and the {@code client} packages under {@code compat} may
 * reference client-only classes.
 */
@Mod(value = FarmersExchange.MOD_ID, dist = Dist.CLIENT)
public final class FarmersExchangeClient {
    public FarmersExchangeClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, FarmersExchangeClientConfig.SPEC);
        // Mods > Farmers' Exchange > Config: the tooltip mode (and the server config in single player)
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        ClientLevelAccess.install(() -> Minecraft.getInstance().level);
        NeoForge.EVENT_BUS.addListener(PriceTooltip::onItemTooltip);
        // The next server may not have the mod: do not show it the prices of the previous one.
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
            SyncedMarket.clear();
            SyncedLicenses.clear();
            ClientMarket.invalidate();
        });

        if (ModList.get().isLoaded(SellingBinCompat.MOD_ID)) {
            // After every mod is built, so that the Selling Bin listener is already registered.
            modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(SellingBinTooltipReplacement::apply));
        }
        if (ModList.get().isLoaded(FfbCompat.MOD_ID)) {
            MarketLockOverlay.init();
        }
    }
}

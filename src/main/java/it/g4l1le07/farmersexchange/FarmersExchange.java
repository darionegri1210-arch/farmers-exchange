package it.g4l1le07.farmersexchange;

import com.mojang.logging.LogUtils;
import it.g4l1le07.farmersexchange.aging.AgePricing;
import it.g4l1le07.farmersexchange.command.FarmersExchangeCommands;
import it.g4l1le07.farmersexchange.compat.ffb.FfbCompat;
import it.g4l1le07.farmersexchange.compat.sellingbin.SellingBinCompat;
import it.g4l1le07.farmersexchange.compat.vinery.VineryCompat;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.license.LicenseItems;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.network.LicenseSyncPayload;
import it.g4l1le07.farmersexchange.network.MarketSyncPayload;
import it.g4l1le07.farmersexchange.network.SyncedLicenses;
import it.g4l1le07.farmersexchange.network.SyncedMarket;
import it.g4l1le07.farmersexchange.season.OutOfSeasonGrowth;
import it.g4l1le07.farmersexchange.season.SeasonTracker;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;
import org.slf4j.Logger;

@Mod(FarmersExchange.MOD_ID)
public final class FarmersExchange {
    public static final String MOD_ID = "farmers_exchange";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final String NETWORK_VERSION = "1";

    public FarmersExchange(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, FarmersExchangeConfig.SERVER_SPEC);

        modBus.addListener(FarmersExchangeDataMaps::register);
        modBus.addListener(FarmersExchange::registerPayloads);
        modBus.addListener(ModConfigEvent.Loading.class, FarmersExchange::onConfigChanged);
        modBus.addListener(ModConfigEvent.Reloading.class, FarmersExchange::onConfigChanged);

        NeoForge.EVENT_BUS.register(SeasonTracker.get());
        NeoForge.EVENT_BUS.register(MarketManager.get());
        NeoForge.EVENT_BUS.addListener(FarmersExchangeCommands::register);
        // New data maps (reload on the server, sync on a client): prices are worked out again.
        NeoForge.EVENT_BUS.addListener(DataMapsUpdatedEvent.class, event -> {
            if (event.getRegistryKey() == Registries.ITEM) {
                ClientMarket.invalidate();
                if (event.getCause() == DataMapsUpdatedEvent.UpdateCause.SERVER_RELOAD) {
                    AgePricing.reportUnusableEntries();
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> AgePricing.reportUnusableEntries());

        // License items work without the market too: a right click gives the license.
        LicenseItems.init();
        // Bone meal from machines and other mods follows the season rule of Serene Seasons.
        OutOfSeasonGrowth.init();

        // Classes under compat.* touch optional mods: only reach them when the mod is there.
        if (ModList.get().isLoaded(SellingBinCompat.MOD_ID)) {
            SellingBinCompat.init();
        }
        if (ModList.get().isLoaded(FfbCompat.MOD_ID)) {
            FfbCompat.init();
        }
        if (ModList.get().isLoaded(VineryCompat.MOD_ID)) {
            VineryCompat.init();
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // Optional: a client without the mod can still join, it just gets no price updates and
        // sees no locks on the market (the server still refuses what needs a license).
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION).optional();
        registrar.playToClient(
                MarketSyncPayload.TYPE,
                MarketSyncPayload.STREAM_CODEC,
                (payload, context) -> SyncedMarket.accept(payload.full(), payload.multipliers()));
        registrar.playToClient(
                LicenseSyncPayload.TYPE,
                LicenseSyncPayload.STREAM_CODEC,
                (payload, context) -> SyncedLicenses.accept(payload.owned(), payload.bankBalance()));
    }

    private static void onConfigChanged(ModConfigEvent event) {
        if (event.getConfig().getSpec() == FarmersExchangeConfig.SERVER_SPEC) {
            MarketManager.get().onRulesChanged();
            ClientMarket.invalidate();
        }
    }
}

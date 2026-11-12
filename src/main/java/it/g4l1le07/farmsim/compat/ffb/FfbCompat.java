package it.g4l1le07.farmsim.compat.ffb;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.bootstrap.HookStatus;
import it.g4l1le07.farmsim.data.FarmSimDataMaps;
import it.g4l1le07.farmsim.data.MarketLicense;
import it.g4l1le07.farmsim.license.MarketLicenses;
import java.util.Collection;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;

/**
 * Integration with the market of Farming for Blockheads. Call {@link #init()} only when the mod
 * is loaded: the method bodies below reference its classes.
 */
public final class FfbCompat {
    public static final String MOD_ID = "farmingforblockheads";

    private static boolean hookProblemLogged;

    private FfbCompat() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PlayerContainerEvent.Open.class, FfbCompat::onContainerOpen);
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, event -> checkLicenseHook());
        NeoForge.EVENT_BUS.addListener(DataMapsUpdatedEvent.class, FfbCompat::onDataMapsUpdated);
        FarmSimCore.LOGGER.info("Farming for Blockheads found: market offers can require a license");
    }

    /** The client draws the locks from what the server says when the market opens. */
    private static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (event.getContainer() instanceof MarketMenu && event.getEntity() instanceof ServerPlayer player) {
            MarketLicenses.sendOwned(player);
        }
    }

    private static void onDataMapsUpdated(DataMapsUpdatedEvent event) {
        if (event.getRegistryKey() == Registries.ITEM && event.getCause() == DataMapsUpdatedEvent.UpdateCause.SERVER_RELOAD) {
            Collection<MarketLicense> licenses = FarmSimDataMaps.licenses().values();
            long distinct = licenses.stream().map(MarketLicense::stage).distinct().count();
            FarmSimCore.LOGGER.info("Market licenses: {} items need one of {} licenses", licenses.size(), distinct);
        }
    }

    /**
     * Loads the market menu class, which is when the license check goes in, and reports once if
     * it did not: after an update of Farming for Blockheads the game must still start, with a
     * clear message.
     */
    private static void checkLicenseHook() {
        String menuClass = MarketMenu.class.getName();
        HookStatus.State state = HookStatus.get(HookStatus.FFB_MARKET_LICENSE);
        if (!state.usable() && !hookProblemLogged) {
            hookProblemLogged = true;
            String version = ModList.get().getModContainerById(MOD_ID)
                    .map(container -> container.getModInfo().getVersion().toString())
                    .orElse("?");
            FarmSimCore.LOGGER.error("Could not hook the market of Farming for Blockheads {} ({}: {}). "
                            + "Market offers that need a license can be bought without it until FarmSim Core supports this version.",
                    version, menuClass, state);
        }
    }
}

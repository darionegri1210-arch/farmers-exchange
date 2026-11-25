package it.g4l1le07.farmersexchange.compat.ffb;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.compat.numismatics.NumismaticsBank;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.data.MarketLicense;
import it.g4l1le07.farmersexchange.license.MarketLicenses;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.blay09.mods.farmingforblockheads.FarmingForBlockheads;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;

/**
 * Integration with the market of Farming for Blockheads. Call {@link #init()} only when the mod
 * is loaded: the method bodies below reference its classes.
 */
public final class FfbCompat {
    public static final String MOD_ID = "farmingforblockheads";
    /** How often the licenses of players with the market open are looked at again. */
    private static final int RESYNC_TICKS = 20;

    /** What each open market was last told, server thread only. Closed menus drop out by themselves. */
    private static final Map<AbstractContainerMenu, Sent> SENT = new WeakHashMap<>();
    private static boolean chargeProblemLogged;
    private static boolean hookProblemLogged;
    private static boolean textProblemLogged;

    private FfbCompat() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PlayerContainerEvent.Open.class, FfbCompat::onContainerOpen);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, FfbCompat::onServerTick);
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, event -> {
            checkLicenseHook();
            findBank();
        });
        NeoForge.EVENT_BUS.addListener(DataMapsUpdatedEvent.class, FfbCompat::onDataMapsUpdated);
        FarmersExchange.LOGGER.info("Farming for Blockheads found: market offers can require a license and are paid by value");
    }

    /**
     * At the server start, not when the mods load: reaching the bank initializes the main class of
     * Numismatics, which creates its registries and must not run before Numismatics loads itself.
     */
    private static void findBank() {
        if (MarketPayment.bank() == null) {
            MarketPayment.setBank(NumismaticsBank.create());
        }
    }

    /** Licenses and bank balance last sent to an open market. */
    private record Sent(Set<String> owned, long bankBalance) {
    }

    /** The client draws the locks from what the server says when the market opens. */
    private static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (event.getContainer() instanceof MarketMenu menu && event.getEntity() instanceof ServerPlayer player) {
            send(player, menu, now(player));
        }
    }

    /**
     * A license can come or go while the market is open (a quest reward, a command), and so can
     * money in the bank: the client knows within a second. Only players with the market open are
     * looked at.
     */
    private static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % RESYNC_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof MarketMenu menu) {
                Sent now = now(player);
                if (!now.equals(SENT.get(menu))) {
                    send(player, menu, now);
                }
            }
        }
    }

    private static Sent now(ServerPlayer player) {
        return new Sent(MarketLicenses.ownedStages(player), MarketPayment.bankBalanceForClient(player));
    }

    private static void send(ServerPlayer player, MarketMenu menu, Sent now) {
        MarketLicenses.sendOwned(player, now.owned(), now.bankBalance());
        SENT.put(menu, now);
    }

    private static void onDataMapsUpdated(DataMapsUpdatedEvent event) {
        if (event.getRegistryKey() == Registries.ITEM && event.getCause() == DataMapsUpdatedEvent.UpdateCause.SERVER_RELOAD) {
            Collection<MarketLicense> licenses = FarmersExchangeDataMaps.licenses().values();
            if (!licenses.isEmpty()) {
                long distinct = licenses.stream().map(MarketLicense::stage).distinct().count();
                FarmersExchange.LOGGER.info("Market licenses: {} items need one of {} licenses", licenses.size(), distinct);
            }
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
            FarmersExchange.LOGGER.error("Could not hook the market of Farming for Blockheads {} ({}: {}). "
                            + "Market offers that need a license can be bought without it until Farmers' Exchange supports this version.",
                    version, menuClass, state);
        }
        String mainClass = FarmingForBlockheads.class.getName();
        HookStatus.State text = HookStatus.get(HookStatus.FFB_PAYMENT_TEXT);
        if (!text.usable() && !textProblemLogged) {
            textProblemLogged = true;
            FarmersExchange.LOGGER.warn("Market offers keep the price text of Farming for Blockheads ({}: {})", mainClass, text);
        }
        HookStatus.State charge = HookStatus.get(HookStatus.FFB_PAYMENT_CHARGE);
        HookStatus.State click = HookStatus.get(HookStatus.FFB_CLICK);
        if (!(charge.usable() && click.usable()) && !chargeProblemLogged) {
            chargeProblemLogged = true;
            FarmersExchange.LOGGER.warn("Market offers paid in coins keep the rule of Farming for Blockheads: the exact coins"
                    + " in the payment slot ({}: payment {}, click {})", menuClass, charge, click);
        }
    }
}

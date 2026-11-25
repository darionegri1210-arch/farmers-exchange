package it.g4l1le07.farmersexchange.compat.sellingbin;

import it.g4l1le07.farmersexchange.FarmersExchange;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Takes the price line of wd's Selling Bin out of item tooltips: this mod shows the price players
 * actually get, market saturation included, in its place. Without this there would be two price
 * lines, one of them wrong.
 *
 * <p>The Selling Bin adds its line from a static {@code @EventBusSubscriber} class, which FML
 * registers on the game bus as a whole class; unregistering that class removes the listener.
 * The class is looked up by name: if a future version moves it, the game still starts and the
 * log says so. Client only.
 */
public final class SellingBinTooltipReplacement {
    static final String LISTENER = "com.wdiscute.sellingbin.event.SBTooltipEvents";

    private SellingBinTooltipReplacement() {
    }

    public static void apply() {
        Class<?> listener;
        try {
            listener = Class.forName(LISTENER, false, SellingBinTooltipReplacement.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            FarmersExchange.LOGGER.info("wd's Selling Bin tooltip listener {} not found: if that version shows its own price line,"
                    + " tooltips will show both", LISTENER);
            return;
        }
        NeoForge.EVENT_BUS.unregister(listener);
        FarmersExchange.LOGGER.info("Item tooltips: the price line of wd's Selling Bin is replaced by the Farmers' Exchange one");
    }
}

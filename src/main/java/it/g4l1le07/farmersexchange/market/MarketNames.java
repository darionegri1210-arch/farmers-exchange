package it.g4l1le07.farmersexchange.market;

import it.g4l1le07.farmersexchange.market.MarketDirectory.Market;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** How markets are named to players, in commands and tooltips. */
public final class MarketNames {
    private MarketNames() {
    }

    /**
     * The name of a market. A group: the {@code group_name} of the data map ("Wool"), otherwise
     * the translation key {@code farmers_exchange.market_group.<group>}, otherwise the group id made
     * readable ("red_wine" becomes "Red wine"). A single product: its own name.
     */
    public static Component of(Market market) {
        if (market.isGroup()) {
            return market.groupName().orElseGet(() -> Component.translatableWithFallback(
                    "farmers_exchange.market_group." + market.name(), readable(market.name())));
        }
        List<Item> items = market.items();
        return items.isEmpty() ? Component.literal(market.name()) : new ItemStack(items.getFirst()).getHoverName();
    }

    /** True when other products sell on the same market as this one. */
    public static boolean isShared(Market market) {
        return market.items().size() > 1;
    }

    /** A group id as words: separators become spaces, the first letter a capital. */
    static String readable(String id) {
        String words = id.replaceAll("[_./-]+", " ").trim();
        if (words.isEmpty()) {
            return id;
        }
        return words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
    }
}

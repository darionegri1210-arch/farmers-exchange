package it.g4l1le07.farmersexchange.season;

import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.data.SeasonsEntry;
import net.minecraft.world.item.ItemStack;

/**
 * The price of a product out of its season. A product listed in the {@code farmers_exchange:seasons}
 * data map sells for more when the current season is not one of its own: its entry can say how
 * much ({@code out_of_season_multiplier}), otherwise the server config does
 * ({@code season.out_of_season_multiplier}, 1.5).
 *
 * <p>The season multiplies the base price of the selling mod first, then come the age (wine) and
 * the saturation of the market. The season is read when the price is asked for: a new season
 * changes prices at once, without reloading anything.
 */
public final class SeasonPricing {
    private SeasonPricing() {
    }

    /**
     * The multiplier now: 1 in season, for products without seasons, while the season is not known,
     * and on a server without this mod.
     */
    public static double multiplier(ItemStack stack) {
        if (stack.isEmpty() || !FarmersExchangeConfig.rulesKnown() || !FarmersExchangeAPI.isSeasonKnown()) {
            return 1;
        }
        SeasonsEntry entry = FarmersExchangeDataMaps.seasonsEntryOf(stack.getItem());
        if (entry == null) {
            return 1;
        }
        return SeasonRule.multiplier(entry.seasons(), FarmersExchangeAPI.getSeason(), entry.outOfSeasonMultiplier(), FarmersExchangeConfig.outOfSeasonMultiplier());
    }

    /** The base price of one piece for the season now. */
    public static int apply(ItemStack stack, int price) {
        return price <= 0 ? price : SeasonRule.apply(price, multiplier(stack));
    }
}

package it.g4l1le07.farmersexchange.price;

import it.g4l1le07.farmersexchange.aging.AgeInfo;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.market.SaturationModel;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * What a product sells for right now, as shown to players. Plain data.
 *
 * @param basePrice  one piece before market saturation (season and age already included), price units
 * @param multiplier share of the base price the next piece gets
 * @param season     whether the product is in season now
 * @param seasons    seasons in which the product grows, calendar order; empty when unknown
 * @param count      pieces in the stack being looked at
 * @param stackPrice what those pieces would pay sold one by one now
 * @param daysTo95   in-game days until the market is back to 95%; 0 if it is, infinite if never
 * @param daysToFull in-game days until the market is back to the full price; infinite if never
 * @param age        age of the stack and its prices, null when its age does not matter or is unknown
 */
public record PriceInfo(
        int basePrice,
        double multiplier,
        SeasonState season,
        List<FarmSeason> seasons,
        int count,
        long stackPrice,
        double daysTo95,
        double daysToFull,
        @Nullable AgeInfo age) {

    /** A product whose age does not matter. */
    public PriceInfo(int basePrice, double multiplier, SeasonState season, List<FarmSeason> seasons, int count,
                     long stackPrice, double daysTo95, double daysToFull) {
        this(basePrice, multiplier, season, seasons, count, stackPrice, daysTo95, daysToFull, null);
    }

    /** Whether a product is in season, as far as the data packs say. */
    public enum SeasonState {
        IN_SEASON,
        OUT_OF_SEASON,
        /** No season data for the product, or the season itself is not known yet. */
        UNKNOWN;

        public static SeasonState of(List<FarmSeason> seasons, @Nullable FarmSeason current) {
            if (seasons.isEmpty() || current == null) {
                return UNKNOWN;
            }
            return seasons.contains(current) ? IN_SEASON : OUT_OF_SEASON;
        }
    }

    public PriceInfo {
        seasons = List.copyOf(seasons);
    }

    /** What the next piece pays. */
    public double unitPrice() {
        return basePrice * multiplier;
    }

    /** True when the price is visibly below the full price (under 99.5%). */
    public boolean saturated() {
        return multiplier < SaturationModel.FULL;
    }

    /** True while the market is still below 95%: what to wait for is "back to 95%". */
    public boolean belowAlmostFull() {
        return multiplier < SaturationModel.ALMOST_FULL;
    }

    /** How much below the full price, in whole percent: 0 when not saturated, otherwise at least 1. */
    public int dropPercent() {
        if (!saturated()) {
            return 0;
        }
        return (int) Math.max(1, Math.round((1 - multiplier) * 100));
    }
}

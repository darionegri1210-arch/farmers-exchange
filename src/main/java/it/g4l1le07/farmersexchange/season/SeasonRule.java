package it.g4l1le07.farmersexchange.season;

import it.g4l1le07.farmersexchange.api.FarmSeason;
import java.util.List;
import java.util.Optional;

/** The arithmetic of {@link SeasonPricing}, without game types so that unit tests can reach it. */
final class SeasonRule {
    private SeasonRule() {
    }

    /**
     * @param own      the multiplier of the product's entry, when it has one
     * @param fallback the multiplier of the server config
     */
    static double multiplier(List<FarmSeason> seasons, FarmSeason now, Optional<Double> own, double fallback) {
        return seasons.contains(now) ? 1 : own.orElse(fallback);
    }

    /**
     * The price times the multiplier, to the nearest whole unit. With the prices of a pack in
     * whole coins and a multiplier of out-of-season price / in-season price, the result is the
     * out-of-season price exactly: 1600 x 1.5625 = 2500.
     */
    static int apply(int price, double multiplier) {
        if (multiplier == 1) {
            return price;
        }
        return (int) Math.min(Math.round(price * multiplier), Integer.MAX_VALUE);
    }
}

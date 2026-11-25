package it.g4l1le07.farmersexchange.aging;

import java.util.List;

/**
 * How age changes a price: one multiplier per whole year, the last one holds for every later
 * year (the ceiling). Plain Java, no game classes.
 */
public final class AgeCurve {
    /** Age that cannot be read: the price stays the base price. */
    public static final int UNKNOWN = -1;

    private AgeCurve() {
    }

    /**
     * Multiplier of the base price at the given age.
     *
     * @param multipliers one value per year from year 0, never empty
     * @param years       whole years, {@link #UNKNOWN} (or any negative value) when not known
     */
    public static double multiplier(List<Double> multipliers, int years) {
        if (years < 0 || multipliers.isEmpty()) {
            return 1;
        }
        return multipliers.get(Math.min(years, multipliers.size() - 1));
    }

    /** True from the year of the last multiplier on: getting older changes nothing any more. */
    public static boolean atPeak(List<Double> multipliers, int years) {
        return years >= multipliers.size() - 1;
    }

    /** The base price times the multiplier, to the nearest unit, never negative or past {@code Integer.MAX_VALUE}. */
    public static int apply(int basePrice, double multiplier) {
        if (basePrice <= 0 || !(multiplier > 0)) {
            return Math.max(0, basePrice);
        }
        double price = Math.rint(basePrice * multiplier);
        return price >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) price;
    }
}

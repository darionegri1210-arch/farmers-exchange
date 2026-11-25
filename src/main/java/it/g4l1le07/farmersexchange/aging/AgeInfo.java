package it.g4l1le07.farmersexchange.aging;

import org.jetbrains.annotations.Nullable;

/**
 * The age of a stack and what it does to its price, as shown to players. Plain data.
 *
 * @param years         whole years
 * @param youngPrice    base price of one piece at year 0
 * @param nextYearPrice base price of one piece a year from now; {@code -1} when the price is
 *                      already at its peak
 * @param hint          how to make it age, or null when nothing useful can be said
 */
public record AgeInfo(int years, int youngPrice, int nextYearPrice, @Nullable AgingHint hint) {
    /** True when getting older no longer raises the price. */
    public boolean atPeak() {
        return nextYearPrice < 0;
    }
}

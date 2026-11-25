package it.g4l1le07.farmersexchange.market;

/**
 * How one market reacts to sales. Plain data, no Minecraft types.
 *
 * @param threshold      volume at which the price has lost half of what it can lose, above 0
 * @param min            lowest multiplier, 0..1 (1 = this market never saturates)
 * @param recoveryPerDay share of the volume that disappears every in-game day, 0..1
 */
public record SaturationParams(double threshold, double min, double recoveryPerDay) {
    public SaturationParams {
        if (!(threshold > 0) || Double.isInfinite(threshold)) {
            throw new IllegalArgumentException("threshold must be a positive number: " + threshold);
        }
        if (!(min >= 0 && min <= 1)) {
            throw new IllegalArgumentException("min must be between 0 and 1: " + min);
        }
        if (!(recoveryPerDay >= 0 && recoveryPerDay <= 1)) {
            throw new IllegalArgumentException("recoveryPerDay must be between 0 and 1: " + recoveryPerDay);
        }
    }

    /** True when sales can never lower the price: nothing needs to be tracked. */
    public boolean exempt() {
        return min >= 1;
    }
}

package it.g4l1le07.farmersexchange.market;

/**
 * The price curve and its recovery. Pure functions, no state, no Minecraft types.
 *
 * <pre>
 * multiplier(volume) = min + (1 - min) / (1 + volume / threshold)
 * volume after d days = volume * (1 - recoveryPerDay) ^ d
 * </pre>
 *
 * The curve is hyperbolic: it drops quickly at first and then flattens, so there is never a
 * cliff. At {@code volume == threshold} the price has lost half of what it can lose.
 */
public final class SaturationModel {
    /**
     * From this multiplier up a market is shown as fully recovered: players are no longer told
     * about it and "days to 100%" counts up to here.
     */
    public static final double FULL = 0.995;

    /** From this multiplier up a market counts as almost recovered ("back to 95%"). */
    public static final double ALMOST_FULL = 0.95;

    /**
     * Below this volume a market is forgotten. Deliberately tiny and not tied to {@link #FULL}:
     * forgetting a market as soon as it looks full would let a slow trickle of sales, a few
     * pieces between two recovery steps, sell at the full price forever.
     */
    public static final double NEGLIGIBLE_VOLUME = 0.01;

    private SaturationModel() {
    }

    /** Share of the base price paid for the next piece when {@code volume} pieces weigh on the market. */
    public static double multiplier(double volume, SaturationParams params) {
        if (!(volume > 0)) {
            return 1;
        }
        return params.min() + (1 - params.min()) / (1 + volume / params.threshold());
    }

    /**
     * About {@code multiplier(volume) + multiplier(volume + 1) + ...}, {@code count} terms, in
     * closed form: the integral of the curve over the width of each piece. Very close where the
     * curve is almost flat, that is from a few hundred pieces on; the market only uses it beyond
     * the pieces it adds up one by one.
     */
    public static double sum(double volume, double count, SaturationParams params) {
        if (!(count > 0)) {
            return 0;
        }
        double start = params.threshold() + Math.max(volume, 0.5) - 0.5;
        return count * params.min() + (1 - params.min()) * params.threshold() * Math.log1p(count / start);
    }

    /** Volume left after {@code days} in-game days without sales. */
    public static double recovered(double volume, SaturationParams params, double days) {
        if (!(volume > 0)) {
            return 0;
        }
        if (!(days > 0)) {
            return volume;
        }
        return volume * Math.pow(1 - params.recoveryPerDay(), days);
    }

    /** True when the market is close enough to the full price to be shown as full. */
    public static boolean isFull(double volume, SaturationParams params) {
        return multiplier(volume, params) >= FULL;
    }

    /**
     * Volume at which the multiplier equals {@code multiplier}: 0 for 1 or more, infinite when
     * the multiplier is at or below the minimum (never reached).
     */
    public static double volumeAt(double multiplier, SaturationParams params) {
        if (multiplier >= 1) {
            return 0;
        }
        if (multiplier <= params.min()) {
            return Double.POSITIVE_INFINITY;
        }
        return params.threshold() * ((1 - params.min()) / (multiplier - params.min()) - 1);
    }

    /**
     * In-game days without sales before the multiplier climbs back to {@code target}. 0 when it
     * is already there, infinite when it never will (no recovery, or a target of 1 or more).
     */
    public static double daysUntil(double volume, double target, SaturationParams params) {
        if (multiplier(volume, params) >= target) {
            return 0;
        }
        double goal = volumeAt(target, params);
        if (!(goal > 0) || params.recoveryPerDay() <= 0) {
            return Double.POSITIVE_INFINITY;
        }
        if (params.recoveryPerDay() >= 1) {
            return 0;
        }
        return Math.log(volume / goal) / -Math.log1p(-params.recoveryPerDay());
    }
}

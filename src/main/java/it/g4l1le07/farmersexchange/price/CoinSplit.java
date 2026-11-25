package it.g4l1le07.farmersexchange.price;

/**
 * Splits a whole amount into coins, the biggest first. Plain Java, no game types.
 *
 * <p>With coins that are each a multiple of the one below (1, 8, 16, 64, 512, 4096 in
 * Numismatics) taking the biggest coin first gives the fewest coins.
 */
public final class CoinSplit {
    private CoinSplit() {
    }

    /**
     * @param amount the amount, counted in the smallest coin; 0 or more
     * @param values what each coin is worth in the smallest coin, smallest first, all above 0
     * @return how many of each coin, in the same order as {@code values}
     */
    public static long[] split(long amount, long[] values) {
        if (amount < 0) {
            throw new IllegalArgumentException("negative amount: " + amount);
        }
        long[] counts = new long[values.length];
        long left = amount;
        for (int i = values.length - 1; i >= 0; i--) {
            if (values[i] <= 0) {
                throw new IllegalArgumentException("coin value must be above 0: " + values[i]);
            }
            counts[i] = left / values[i];
            left -= counts[i] * values[i];
        }
        if (left != 0) {
            // only when the smallest coin is not worth 1
            counts[0] += 1;
        }
        return counts;
    }
}

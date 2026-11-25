package it.g4l1le07.farmersexchange.price;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CoinSplitTest {
    /** Numismatics, counted in spurs: spur, bevel, sprocket, cog, crown, sun. */
    private static final long[] NUMISMATICS = {1, 8, 16, 64, 512, 4096};

    @Test
    void theBiggestCoinsComeFirst() {
        // 43 = 2 sprockets (32) + 1 bevel (8) + 3 spurs
        assertArrayEquals(new long[] {3, 1, 2, 0, 0, 0}, CoinSplit.split(43, NUMISMATICS));
        // 4673 = 1 sun + 1 crown + 1 cog + 1 spur
        assertArrayEquals(new long[] {1, 0, 0, 1, 1, 1}, CoinSplit.split(4673, NUMISMATICS));
        assertArrayEquals(new long[] {0, 0, 0, 0, 0, 3}, CoinSplit.split(3 * 4096, NUMISMATICS));
    }

    @Test
    void zeroIsNoCoins() {
        assertArrayEquals(new long[6], CoinSplit.split(0, NUMISMATICS));
    }

    @Test
    void theCoinsAlwaysAddUpToTheAmount() {
        for (long amount = 0; amount < 20_000; amount += 7) {
            long[] counts = CoinSplit.split(amount, NUMISMATICS);
            long sum = 0;
            for (int i = 0; i < counts.length; i++) {
                sum += counts[i] * NUMISMATICS[i];
            }
            assertEquals(amount, sum, "amount " + amount);
            // never more of a coin than it takes to make the next one
            for (int i = 0; i < counts.length - 1; i++) {
                long perNext = NUMISMATICS[i + 1] / NUMISMATICS[i];
                assertTrue(counts[i] < perNext, "amount " + amount + ": " + counts[i] + " of coin " + i);
            }
        }
    }

    @Test
    void largeAmountsStayInTheBiggestCoin() {
        long amount = 10_000_000_000L;
        long[] counts = CoinSplit.split(amount, NUMISMATICS);
        assertEquals(amount / 4096, counts[5]);
    }

    @Test
    void badInputIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> CoinSplit.split(-1, NUMISMATICS));
        assertThrows(IllegalArgumentException.class, () -> CoinSplit.split(10, new long[] {1, 0}));
    }
}

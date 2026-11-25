package it.g4l1le07.farmersexchange.price;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * How to pay a price with the money at hand. Plain Java, no game types.
 *
 * <p>Coins are taken whole, pile by pile, in the order given (the market passes the payment slot
 * first, then the inventory from the smallest coin up), each pile only as far as the price still
 * needs it. What the coins do not cover comes from the bank, in whole steps of the bank. The last
 * coin can go past the price: the difference is the change.
 */
public final class CoinPayment {
    private CoinPayment() {
    }

    /**
     * Coins of one kind in one place.
     *
     * @param value what one coin is worth, in units of the selling mod
     * @param count how many coins there are
     */
    public record Pile(long value, int count) {
    }

    /**
     * @param taken    coins to take from each pile, in the order of the piles
     * @param fromBank units to take from the bank, a whole number of bank steps
     * @param change   units to give back
     */
    public record Plan(int[] taken, long fromBank, long change) {
    }

    /**
     * @param price       what to pay, in units; 0 or more
     * @param bankBalance what the bank holds, in units
     * @param bankStep    the smallest amount the bank pays out, in units; 0 or less when there is no bank
     * @return the plan, or null when the money is not enough
     */
    @Nullable
    public static Plan plan(long price, List<Pile> piles, long bankBalance, long bankStep) {
        if (price < 0) {
            throw new IllegalArgumentException("negative price: " + price);
        }
        int[] taken = new int[piles.size()];
        long remaining = price;
        for (int i = 0; i < piles.size() && remaining > 0; i++) {
            Pile pile = piles.get(i);
            if (pile.value() <= 0 || pile.count() <= 0) {
                continue;
            }
            int coins = (int) Math.min(pile.count(), Math.ceilDiv(remaining, pile.value()));
            taken[i] = coins;
            remaining -= coins * pile.value();
        }
        long fromBank = 0;
        if (remaining > 0) {
            if (bankStep <= 0) {
                return null;
            }
            fromBank = Math.ceilDiv(remaining, bankStep) * bankStep;
            if (fromBank > bankBalance) {
                return null;
            }
            remaining -= fromBank;
        }
        return new Plan(taken, fromBank, -remaining);
    }
}

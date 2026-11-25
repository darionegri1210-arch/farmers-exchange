package it.g4l1le07.farmersexchange.price;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import it.g4l1le07.farmersexchange.price.CoinPayment.Pile;
import it.g4l1le07.farmersexchange.price.CoinPayment.Plan;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Values in units of the pack: spur 100, bevel 800, cog 6400, crown 51200. */
class CoinPaymentTest {
    private static final long SPUR = 100;
    private static final long BEVEL = 800;
    private static final long COG = 6400;
    private static final long CROWN = 51200;

    @Test
    void theExactPriceLeavesNoChange() {
        Plan plan = CoinPayment.plan(2 * SPUR, List.of(new Pile(SPUR, 5)), 0, 0);
        assertNotNull(plan);
        assertArrayEquals(new int[] {2}, plan.taken());
        assertEquals(0, plan.fromBank());
        assertEquals(0, plan.change());
    }

    @Test
    void piecesAreTakenInOrderAndOnlyAsFarAsNeeded() {
        // payment slot: 1 spur; pocket: 3 spur, 2 bevel, 1 cog
        List<Pile> piles = List.of(new Pile(SPUR, 1), new Pile(SPUR, 3), new Pile(BEVEL, 2), new Pile(COG, 1));
        Plan plan = CoinPayment.plan(10 * SPUR, piles, 0, 0);
        assertNotNull(plan);
        assertArrayEquals(new int[] {1, 3, 1, 0}, plan.taken());
        assertEquals(2 * SPUR, plan.change());
    }

    @Test
    void onlyBigCoinsGiveChange() {
        Plan plan = CoinPayment.plan(512 * SPUR - COG, List.of(new Pile(CROWN, 2)), 0, 0);
        assertNotNull(plan);
        assertArrayEquals(new int[] {1}, plan.taken());
        assertEquals(COG, plan.change());
    }

    @Test
    void notEnoughMoneyIsNoPlan() {
        assertNull(CoinPayment.plan(3 * SPUR, List.of(new Pile(SPUR, 2)), 0, 0));
        assertNull(CoinPayment.plan(3 * SPUR, List.of(), 0, 0));
        // a bank that holds less than the rest
        assertNull(CoinPayment.plan(3 * SPUR, List.of(new Pile(SPUR, 1)), SPUR, SPUR));
    }

    @Test
    void theBankPaysWhatTheCoinsDoNotCover() {
        Plan plan = CoinPayment.plan(5 * SPUR, List.of(new Pile(SPUR, 2)), 10 * SPUR, SPUR);
        assertNotNull(plan);
        assertArrayEquals(new int[] {2}, plan.taken());
        assertEquals(3 * SPUR, plan.fromBank());
        assertEquals(0, plan.change());
        // the bank pays in whole steps: 150 units cost 2 spurs, 50 come back
        Plan steps = CoinPayment.plan(150, List.of(), 10 * SPUR, SPUR);
        assertNotNull(steps);
        assertEquals(2 * SPUR, steps.fromBank());
        assertEquals(50, steps.change());
    }

    @Test
    void zeroAndEmptyPiles() {
        Plan free = CoinPayment.plan(0, List.of(new Pile(SPUR, 3)), 0, 0);
        assertNotNull(free);
        assertArrayEquals(new int[] {0}, free.taken());
        Plan skip = CoinPayment.plan(SPUR, List.of(new Pile(SPUR, 0), new Pile(0, 4), new Pile(SPUR, 1)), 0, 0);
        assertNotNull(skip);
        assertArrayEquals(new int[] {0, 0, 1}, skip.taken());
        assertThrows(IllegalArgumentException.class, () -> CoinPayment.plan(-1, List.of(), 0, 0));
    }

    @Test
    void whatIsTakenAlwaysCoversThePrice() {
        List<Pile> piles = List.of(new Pile(SPUR, 7), new Pile(BEVEL, 3), new Pile(COG, 2), new Pile(CROWN, 1));
        for (long price = 0; price <= 7 * SPUR + 3 * BEVEL + 2 * COG + CROWN; price += 37) {
            Plan plan = CoinPayment.plan(price, piles, 0, 0);
            assertNotNull(plan, "price " + price);
            long paid = 0;
            for (int i = 0; i < piles.size(); i++) {
                paid += plan.taken()[i] * piles.get(i).value();
            }
            assertEquals(price + plan.change(), paid, "price " + price);
        }
    }
}

package it.g4l1le07.farmersexchange.market;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class MarketStateTest {
    private static final SaturationParams FAST = new SaturationParams(64, 0.5, 0.25);
    private static final SaturationParams PLAN = new SaturationParams(256, 0.5, 0.25);
    private static final SaturationParams EXEMPT = new SaturationParams(64, 1, 0.25);

    // ----------------------------------------------------------------------- sales

    @Test
    void firstPieceGetsTheFullPriceThenItDrops() {
        MarketState market = new MarketState();
        int[] paid = new int[4];
        for (int i = 0; i < paid.length; i++) {
            paid[i] = market.sellPiece("wheat", 100, FAST);
        }
        // exact prices 100, 99.23, 98.48, 97.76; the unpaid cents move to the next piece
        assertArrayEquals(new int[] {100, 99, 98, 98}, paid);
        assertEquals(4, market.volume("wheat"));
    }

    @Test
    void anUnknownMarketIsUntouched() {
        MarketState market = new MarketState();
        assertEquals(0, market.volume("wheat"));
        assertEquals(0, market.carry("wheat"));
        assertEquals(1.0, market.multiplier("wheat", FAST));
        assertTrue(market.isEmpty());
    }

    @Test
    void totalPaidNeverDriftsOneUnitFromTheExactTotal() {
        for (int base : new int[] {1, 3, 25, 37, 400, 409_600, Integer.MAX_VALUE}) {
            MarketState market = new MarketState();
            double exact = 0;
            long paid = 0;
            for (int i = 0; i < 5000; i++) {
                exact += base * SaturationModel.multiplier(i, FAST);
                int piece = market.sellPiece("x", base, FAST);
                assertTrue(piece >= 0, "negative payment for base " + base);
                paid += piece;
                double carry = market.carry("x");
                assertTrue(carry >= 0 && carry < 1, "carry " + carry);
                // doubles lose a little on the huge totals: allow the rounding of the sum itself
                double tolerance = 1 + Math.ulp(exact) * 8;
                assertTrue(Math.abs(exact - paid) < tolerance,
                        "base " + base + ", piece " + i + ": exact " + exact + ", paid " + paid);
            }
        }
    }

    @Test
    void saturationIsVisibleEvenWithAPriceOfOne() {
        MarketState market = new MarketState();
        long paid = 0;
        for (int i = 0; i < 1000; i++) {
            paid += market.sellPiece("cheap", 1, FAST);
        }
        // rounding each piece on its own would pay 1000; the exact total is about 591
        assertTrue(paid >= 590 && paid <= 592, "paid " + paid);
    }

    @Test
    void worthlessThingsPayNothingAndLeaveNoTrace() {
        MarketState market = new MarketState();
        assertEquals(0, market.sellPiece("junk", 0, FAST));
        assertEquals(0, market.sellPiece("junk", -5, FAST));
        assertEquals(0, market.quote("junk", 0, 64, FAST));
        assertTrue(market.isEmpty());
    }

    @Test
    void exemptMarketsPayTheBasePriceAndLeaveNoTrace() {
        MarketState market = new MarketState();
        for (int i = 0; i < 100; i++) {
            assertEquals(40, market.sellPiece("gold", 40, EXEMPT));
        }
        assertEquals(64L * 40, market.quote("gold", 40, 64, EXEMPT));
        assertTrue(market.isEmpty());
    }

    @Test
    void veryHighPricesDoNotOverflow() {
        MarketState market = new MarketState();
        assertEquals(Integer.MAX_VALUE, market.sellPiece("crown", Integer.MAX_VALUE, FAST));
        long total = Integer.MAX_VALUE;
        for (int i = 0; i < 200; i++) {
            int piece = market.sellPiece("crown", Integer.MAX_VALUE, FAST);
            assertTrue(piece > Integer.MAX_VALUE / 2 && piece <= Integer.MAX_VALUE, "piece " + piece);
            total += piece;
        }
        assertTrue(total > 0);
        assertTrue(market.quote("crown", Integer.MAX_VALUE, 99, FAST) > 99L * (Integer.MAX_VALUE / 2));
    }

    // ---------------------------------------------------------------------- quotes

    @Test
    void aQuoteEqualsTheSaleToTheUnit() {
        MarketState market = new MarketState();
        for (int round = 0; round < 40; round++) {
            int count = 1 + round * 7 % 64;
            int base = 1 + round * 13;
            long quote = market.quote("wheat", base, count, FAST);
            long paid = 0;
            for (int i = 0; i < count; i++) {
                paid += market.sellPiece("wheat", base, FAST);
            }
            assertEquals(quote, paid, "round " + round);
            // fractional volumes, as after a real recovery step
            market.recover(0.37, key -> FAST);
        }
    }

    @Test
    void aQuoteChangesNothing() {
        MarketState market = new MarketState();
        market.sellPiece("wheat", 33, FAST);
        market.sellPiece("wheat", 33, FAST);
        double volume = market.volume("wheat");
        double carry = market.carry("wheat");

        market.quote("wheat", 33, 64, FAST);
        market.quote("carrot", 33, 64, FAST);
        market.multiplier("wheat", FAST);

        assertEquals(volume, market.volume("wheat"));
        assertEquals(carry, market.carry("wheat"));
        assertEquals(1, market.size());
        assertEquals(0, market.quote("wheat", 33, 0, FAST));
        assertEquals(0, market.quote("wheat", 33, -3, FAST));
    }

    // ------------------------------------------------------- why the mod exists

    @Test
    void aStackSoldAtOncePaysLessThanItsFirstPieceTimesTheCount() {
        MarketState market = new MarketState();
        long stack = market.quote("wheat", 100, 64, PLAN);
        // average multiplier of 64 pieces on an empty market: 94.7% (docs/PIANO.md)
        assertEquals(6060, stack, 2);
        assertTrue(stack < 64 * 100);
    }

    @Test
    void spreadingSalesOverTwoMarketsPaysMore() {
        MarketState one = new MarketState();
        long together = one.quote("wheat", 100, 512, PLAN);

        MarketState two = new MarketState();
        long split = two.quote("wheat", 100, 256, PLAN) + two.quote("carrot", 100, 256, PLAN);

        assertTrue(split > together, split + " vs " + together);
    }

    @Test
    void waitingPaysMoreThanDumping() {
        MarketState dump = new MarketState();
        long atOnce = dump.quote("wheat", 100, 1024, PLAN);

        MarketState patient = new MarketState();
        long overTime = 0;
        for (int day = 0; day < 16; day++) {
            for (int i = 0; i < 64; i++) {
                overTime += patient.sellPiece("wheat", 100, PLAN);
            }
            patient.recover(1, key -> PLAN);
        }
        // 70% against 80% of the base price (docs/PIANO.md)
        assertEquals(0.70, atOnce / 102_400.0, 0.005);
        assertEquals(0.80, overTime / 102_400.0, 0.005);
    }

    @Test
    void marketsAreIndependentAndAKeyIsOneMarket() {
        MarketState market = new MarketState();
        for (int i = 0; i < 10; i++) {
            market.sellPiece("wheat", 100, FAST);
        }
        assertEquals(1.0, market.multiplier("carrot", FAST));

        // two products of the same group use the same key: they weigh on each other
        for (int i = 0; i < 10; i++) {
            market.sellPiece("@tomato", 50, FAST);
            market.sellPiece("@tomato", 75, FAST);
        }
        assertEquals(20, market.volume("@tomato"));
        assertEquals(10, market.volume("wheat"));
    }

    // -------------------------------------------------------------------- recovery

    @Test
    void aDayOfRecoveryRemovesAQuarterOfTheVolume() {
        MarketState market = new MarketState();
        for (int i = 0; i < 256; i++) {
            market.sellPiece("wheat", 100, PLAN);
        }
        assertEquals(0.75, market.multiplier("wheat", PLAN), 1e-9);

        assertTrue(market.recover(1, key -> PLAN));

        assertEquals(192, market.volume("wheat"), 1e-9);
        assertEquals(0.786, market.multiplier("wheat", PLAN), 0.001);
    }

    @Test
    void marketsAreForgottenOnlyWhenNextToNothingIsLeft() {
        MarketState market = new MarketState();
        for (int i = 0; i < 300; i++) {
            market.sellPiece("wheat", 100, PLAN);
        }
        // after 17 days the price is back above 99.5%, but the 2 pieces left still count
        assertTrue(market.recover(17, key -> PLAN));
        assertTrue(SaturationModel.isFull(market.volume("wheat"), PLAN));
        assertEquals(2.25, market.volume("wheat"), 0.01);
        assertEquals(1, market.size());

        // 300 pieces shrink below a hundredth of a piece after about 36 days
        assertTrue(market.recover(18, key -> PLAN));
        assertEquals(1, market.size());
        assertTrue(market.recover(1, key -> PLAN));
        assertTrue(market.isEmpty());
        assertEquals(1.0, market.multiplier("wheat", PLAN));
    }

    @Test
    void aSlowTrickleOfSalesStillSaturatesTheMarket() {
        // Three pieces between two recovery steps (1000 ticks) never push the price below 99.5%
        // on their own. Forgetting "full" markets at every step would let this go on forever at
        // the full price; instead the volume builds up to what 72 pieces a day deserve.
        MarketState market = new MarketState();
        SaturationParams base = new SaturationParams(384, 0.5, 0.25);
        for (int step = 0; step < 24 * 30; step++) {
            for (int i = 0; i < 3; i++) {
                market.sellPiece("wheat", 25, base);
            }
            market.recover(1000 / 24000.0, key -> base);
        }
        assertEquals(250, market.volume("wheat"), 5);
        assertEquals(0.80, market.multiplier("wheat", base), 0.01);
    }

    @Test
    void recoveryUsesTheParametersOfEachMarket() {
        MarketState market = new MarketState();
        SaturationParams slow = new SaturationParams(256, 0.5, 0.10);
        for (int i = 0; i < 100; i++) {
            market.sellPiece("fast", 100, PLAN);
            market.sellPiece("slow", 100, slow);
        }
        market.recover(1, key -> key.equals("slow") ? slow : PLAN);
        assertEquals(75, market.volume("fast"), 1e-9);
        assertEquals(90, market.volume("slow"), 1e-9);
    }

    @Test
    void nothingChangesWithoutTimeOrWithoutRecovery() {
        MarketState market = new MarketState();
        assertFalse(market.recover(1, key -> PLAN));
        market.sellPiece("wheat", 100, PLAN);
        market.sellPiece("wheat", 100, PLAN);
        market.sellPiece("wheat", 100, PLAN);
        market.sellPiece("wheat", 100, PLAN);

        assertFalse(market.recover(0, key -> PLAN));
        assertFalse(market.recover(-1, key -> PLAN));
        assertFalse(market.recover(Double.NaN, key -> PLAN));
        assertFalse(market.recover(5, key -> new SaturationParams(256, 0.5, 0)));
        assertEquals(4, market.volume("wheat"));
    }

    @Test
    void aMarketThatBecameExemptIsForgotten() {
        MarketState market = new MarketState();
        for (int i = 0; i < 50; i++) {
            market.sellPiece("wheat", 100, PLAN);
        }
        assertTrue(market.recover(0.01, key -> EXEMPT));
        assertTrue(market.isEmpty());
    }

    // ------------------------------------------------------------- reset / restore

    @Test
    void resetForgetsOneMarketOrAll() {
        MarketState market = new MarketState();
        market.sellPiece("wheat", 100, PLAN);
        market.sellPiece("carrot", 100, PLAN);
        market.sellPiece("potato", 100, PLAN);

        assertTrue(market.reset("wheat"));
        assertFalse(market.reset("wheat"));
        assertEquals(0, market.volume("wheat"));
        assertEquals(2, market.resetAll());
        assertEquals(0, market.resetAll());
        assertTrue(market.isEmpty());
    }

    @Test
    void restoreBringsBackWhatWasSavedAndSkipsBrokenNumbers() {
        MarketState saved = new MarketState();
        for (int i = 0; i < 123; i++) {
            saved.sellPiece("wheat", 37, PLAN);
        }
        saved.recover(0.4, key -> PLAN);

        MarketState loaded = new MarketState();
        saved.forEach(loaded::restore);
        assertEquals(saved.volume("wheat"), loaded.volume("wheat"));
        assertEquals(saved.carry("wheat"), loaded.carry("wheat"));
        assertEquals(saved.quote("wheat", 37, 64, PLAN), loaded.quote("wheat", 37, 64, PLAN));

        loaded.restore("zero", 0, 0);
        loaded.restore("negative", -3, 0);
        loaded.restore("nan", Double.NaN, 0);
        loaded.restore("infinite", Double.POSITIVE_INFINITY, 0);
        assertEquals(1, loaded.size());

        loaded.restore("badcarry", 5, 7);
        loaded.restore("nancarry", 5, Double.NaN);
        assertEquals(0, loaded.carry("badcarry"));
        assertEquals(0, loaded.carry("nancarry"));
        assertEquals(5, loaded.volume("badcarry"));
    }

    // ------------------------------------------------------------ many pieces at once

    @Test
    void sellingManyPiecesAtOnceEqualsSellingThemOneByOne() {
        MarketState together = new MarketState();
        MarketState oneByOne = new MarketState();
        together.sellPiece("wheat", 37, FAST);
        oneByOne.sellPiece("wheat", 37, FAST);

        long paid = together.sell("wheat", 37, 64, FAST);
        long sum = 0;
        for (int i = 0; i < 64; i++) {
            sum += oneByOne.sellPiece("wheat", 37, FAST);
        }
        assertEquals(sum, paid);
        assertEquals(oneByOne.volume("wheat"), together.volume("wheat"));
        assertEquals(oneByOne.carry("wheat"), together.carry("wheat"));
        assertEquals(0, together.sell("wheat", 37, 0, FAST));
        assertEquals(0, together.sell("wheat", 0, 64, FAST));
    }

    @Test
    void absurdCountsAreAnsweredAtOnceAndStayConsistent() {
        MarketState market = new MarketState();
        long[] quote = new long[1];
        long[] paid = new long[1];
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            quote[0] = market.quote("wheat", 25, Integer.MAX_VALUE, PLAN);
            paid[0] = market.sell("wheat", 25, Integer.MAX_VALUE, PLAN);
        });
        long full = 25L * Integer.MAX_VALUE;
        assertEquals(quote[0], paid[0], "a quote equals the sale, also beyond the exact pieces");
        assertTrue(paid[0] > full / 2 && paid[0] < full, "paid " + paid[0]);
        assertEquals(Integer.MAX_VALUE, market.volume("wheat"));
        double carry = market.carry("wheat");
        assertTrue(carry >= 0 && carry < 1, "carry " + carry);

        // the biggest price and the biggest count together still fit in a long
        MarketState rich = new MarketState();
        long huge = rich.sell("crown", Integer.MAX_VALUE, Integer.MAX_VALUE, PLAN);
        assertTrue(huge > 0 && huge <= (long) Integer.MAX_VALUE * Integer.MAX_VALUE, "paid " + huge);
    }

    @Test
    void theTailBeyondTheExactPiecesFollowsTheCurve() {
        // one sale of 10000 pieces against the same pieces paid strictly one by one
        MarketState market = new MarketState();
        long tail = market.quote("wheat", 1000, 10_000, PLAN);
        double exact = 0;
        for (int i = 0; i < 10_000; i++) {
            exact += 1000 * SaturationModel.multiplier(i, PLAN);
        }
        assertEquals(exact, tail, 2.0);
    }

    // ------------------------------------------------------- the shared arithmetic

    @Test
    void aSaleCanBeWorkedOutFromAnyStateWithoutAMarket() {
        MarketState market = new MarketState();
        market.restore("wheat", 123.4, 0.37);
        MarketState.Sale sale = MarketState.sale(123.4, 0.37, 25, 64, PLAN);

        assertEquals(market.quote("wheat", 25, 64, PLAN), sale.paid());
        market.sell("wheat", 25, 64, PLAN);
        assertEquals(market.volume("wheat"), sale.volume());
        assertEquals(market.carry("wheat"), sale.carry());
    }

    @Test
    void aSaleOfNothingOrOfExemptGoodsLeavesTheStateAsItWas() {
        assertEquals(new MarketState.Sale(0, 10, 0.5), MarketState.sale(10, 0.5, 0, 64, PLAN));
        assertEquals(new MarketState.Sale(0, 10, 0.5), MarketState.sale(10, 0.5, 25, 0, PLAN));
        assertEquals(new MarketState.Sale(64 * 25, 10, 0.5), MarketState.sale(10, 0.5, 25, 64, EXEMPT));
    }
}

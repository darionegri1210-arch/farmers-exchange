package it.g4l1le07.farmersexchange.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SaturationModelTest {
    /** The example of docs/PIANO.md: threshold 256, minimum 50%, 25% recovery a day. */
    private static final SaturationParams PLAN = new SaturationParams(256, 0.5, 0.25);
    private static final double EPS = 1e-9;

    // ------------------------------------------------------------------ parameters

    @Test
    void parametersAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(0, 0.5, 0.25));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(-1, 0.5, 0.25));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(Double.NaN, 0.5, 0.25));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(Double.POSITIVE_INFINITY, 0.5, 0.25));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(256, -0.1, 0.25));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(256, 1.1, 0.25));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(256, Double.NaN, 0.25));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(256, 0.5, -0.1));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(256, 0.5, 1.1));
        assertThrows(IllegalArgumentException.class, () -> new SaturationParams(256, 0.5, Double.NaN));
    }

    @Test
    void onlyAMinimumOfOneIsExempt() {
        assertTrue(new SaturationParams(256, 1, 0.25).exempt());
        assertFalse(new SaturationParams(256, 0.999, 0.25).exempt());
        assertFalse(new SaturationParams(256, 0, 0).exempt());
    }

    // ----------------------------------------------------------------------- curve

    @Test
    void anUntouchedMarketPaysTheFullPrice() {
        assertEquals(1.0, SaturationModel.multiplier(0, PLAN));
        assertEquals(1.0, SaturationModel.multiplier(-5, PLAN));
        assertEquals(1.0, SaturationModel.multiplier(Double.NaN, PLAN));
    }

    @Test
    void curveMatchesTheTableOfThePlan() {
        assertEquals(0.90, SaturationModel.multiplier(64, PLAN), EPS);
        assertEquals(0.75, SaturationModel.multiplier(256, PLAN), EPS);
        assertEquals(2.0 / 3.0, SaturationModel.multiplier(512, PLAN), EPS);
        assertEquals(0.60, SaturationModel.multiplier(1024, PLAN), EPS);
    }

    @Test
    void atTheThresholdHalfOfTheDropIsGone() {
        for (double min : new double[] {0, 0.25, 0.4, 0.5, 0.9}) {
            SaturationParams params = new SaturationParams(100, min, 0.25);
            assertEquals((1 + min) / 2, SaturationModel.multiplier(100, params), EPS, "min " + min);
        }
    }

    @Test
    void priceOnlyGoesDownAndStaysBetweenMinimumAndOne() {
        double previous = 1;
        for (int volume = 1; volume <= 100_000; volume += 7) {
            double multiplier = SaturationModel.multiplier(volume, PLAN);
            assertTrue(multiplier < previous, "not decreasing at " + volume);
            assertTrue(multiplier > PLAN.min() && multiplier < 1, "out of range at " + volume);
            previous = multiplier;
        }
    }

    @Test
    void hugeVolumesApproachTheMinimumWithoutCrossingIt() {
        assertEquals(0.5, SaturationModel.multiplier(1e12, PLAN), 1e-6);
        assertTrue(SaturationModel.multiplier(1e300, PLAN) >= 0.5);
        assertEquals(0.5, SaturationModel.multiplier(Double.POSITIVE_INFINITY, PLAN));
        assertEquals(0.0, SaturationModel.multiplier(Double.MAX_VALUE, new SaturationParams(1, 0, 0)), 1e-300);
    }

    @Test
    void anExemptMarketNeverMoves() {
        SaturationParams exempt = new SaturationParams(1, 1, 0);
        assertEquals(1.0, SaturationModel.multiplier(1e9, exempt));
        assertTrue(SaturationModel.isFull(1e9, exempt));
    }

    // -------------------------------------------------------------------- recovery

    @Test
    void recoveryMatchesTheTableOfThePlan() {
        assertEquals(192, SaturationModel.recovered(256, PLAN, 1), EPS);
        assertEquals(108, SaturationModel.recovered(256, PLAN, 3), EPS);
        assertEquals(34.171875, SaturationModel.recovered(256, PLAN, 7), EPS);
        assertEquals(768, SaturationModel.recovered(1024, PLAN, 1), EPS);
        assertEquals(432, SaturationModel.recovered(1024, PLAN, 3), EPS);

        assertEquals(0.786, SaturationModel.multiplier(SaturationModel.recovered(256, PLAN, 1), PLAN), 0.001);
        assertEquals(0.852, SaturationModel.multiplier(SaturationModel.recovered(256, PLAN, 3), PLAN), 0.001);
        assertEquals(0.941, SaturationModel.multiplier(SaturationModel.recovered(256, PLAN, 7), PLAN), 0.001);
        assertEquals(0.826, SaturationModel.multiplier(SaturationModel.recovered(1024, PLAN, 7), PLAN), 0.001);
    }

    @Test
    void noTimeNoRecovery() {
        assertEquals(256, SaturationModel.recovered(256, PLAN, 0));
        assertEquals(256, SaturationModel.recovered(256, PLAN, -3));
        assertEquals(256, SaturationModel.recovered(256, PLAN, Double.NaN));
        assertEquals(0, SaturationModel.recovered(0, PLAN, 5));
        assertEquals(0, SaturationModel.recovered(-4, PLAN, 5));
    }

    @Test
    void recoveryRateZeroNeverRecoversAndOneRecoversAtOnce() {
        assertEquals(256, SaturationModel.recovered(256, new SaturationParams(256, 0.5, 0), 100));
        assertEquals(0, SaturationModel.recovered(256, new SaturationParams(256, 0.5, 1), 0.001));
    }

    @Test
    void recoveringInStepsEqualsRecoveringAtOnce() {
        double volume = 1000;
        for (int hour = 0; hour < 24; hour++) {
            volume = SaturationModel.recovered(volume, PLAN, 1000 / 24000.0);
        }
        assertEquals(SaturationModel.recovered(1000, PLAN, 1), volume, 1e-6);

        double irregular = SaturationModel.recovered(SaturationModel.recovered(1000, PLAN, 0.3), PLAN, 2.2);
        assertEquals(SaturationModel.recovered(1000, PLAN, 2.5), irregular, 1e-6);
    }

    // --------------------------------------------------------------------- inverse

    @Test
    void volumeAtIsTheInverseOfTheCurve() {
        for (double volume : new double[] {1, 17.5, 64, 256, 1024, 50_000}) {
            double multiplier = SaturationModel.multiplier(volume, PLAN);
            assertEquals(volume, SaturationModel.volumeAt(multiplier, PLAN), volume * 1e-9);
        }
        assertEquals(0, SaturationModel.volumeAt(1, PLAN));
        assertEquals(0, SaturationModel.volumeAt(1.5, PLAN));
        assertEquals(Double.POSITIVE_INFINITY, SaturationModel.volumeAt(0.5, PLAN));
        assertEquals(Double.POSITIVE_INFINITY, SaturationModel.volumeAt(0.2, PLAN));
    }

    @Test
    void aMarketIsFullFromNinetyNinePointFivePercent() {
        double edge = SaturationModel.volumeAt(SaturationModel.FULL, PLAN);
        assertEquals(2.5858, edge, 0.0001);
        assertTrue(SaturationModel.isFull(0, PLAN));
        assertTrue(SaturationModel.isFull(edge * 0.999, PLAN));
        assertFalse(SaturationModel.isFull(edge * 1.001, PLAN));
    }

    // ------------------------------------------------------------- days to recover

    @Test
    void daysToRecoverMatchThePlan() {
        assertEquals(7.64, SaturationModel.daysUntil(256, 0.95, PLAN), 0.01);
        assertEquals(15.97, SaturationModel.daysUntil(256, SaturationModel.FULL, PLAN), 0.01);
        assertEquals(12.46, SaturationModel.daysUntil(1024, 0.95, PLAN), 0.01);
        assertEquals(20.79, SaturationModel.daysUntil(1024, SaturationModel.FULL, PLAN), 0.01);
    }

    @Test
    void afterThoseDaysTheMarketReallyIsThere() {
        for (double volume : new double[] {10, 256, 4096}) {
            for (double target : new double[] {0.8, 0.95, SaturationModel.FULL}) {
                double days = SaturationModel.daysUntil(volume, target, PLAN);
                double then = SaturationModel.multiplier(SaturationModel.recovered(volume, PLAN, days), PLAN);
                assertTrue(then >= target - 1e-9, volume + " -> " + target + ": " + then);
                if (days > 0) {
                    assertEquals(target, then, 1e-9);
                }
            }
        }
    }

    @Test
    void nothingToWaitForWhenAlreadyThere() {
        assertEquals(0, SaturationModel.daysUntil(0, SaturationModel.FULL, PLAN));
        assertEquals(0, SaturationModel.daysUntil(1, SaturationModel.FULL, PLAN));
        assertEquals(0, SaturationModel.daysUntil(1024, 0.59, PLAN));
        assertEquals(0, SaturationModel.daysUntil(1e9, 0.3, PLAN));
    }

    @Test
    void someTargetsAreNeverReached() {
        assertEquals(Double.POSITIVE_INFINITY, SaturationModel.daysUntil(256, 0.95, new SaturationParams(256, 0.5, 0)));
        assertEquals(Double.POSITIVE_INFINITY, SaturationModel.daysUntil(256, 1.0, PLAN));
        assertEquals(0, SaturationModel.daysUntil(256, 0.95, new SaturationParams(256, 0.5, 1)));
    }

    // ------------------------------------------------------------------ closed form

    @Test
    void sumIsVeryCloseToAddingThePiecesOneByOne() {
        for (double start : new double[] {0, 1, 64, 4096}) {
            for (int count : new int[] {1, 10, 1000, 100_000}) {
                double exact = 0;
                for (int i = 0; i < count; i++) {
                    exact += SaturationModel.multiplier(start + i, PLAN);
                }
                double closed = SaturationModel.sum(start, count, PLAN);
                // the closed form is meant for big volumes: there it is practically exact
                double tolerance = start >= 64 ? 1e-6 * count : 0.01 * count;
                assertEquals(exact, closed, tolerance, "from " + start + ", " + count + " pieces");
            }
        }
    }

    @Test
    void sumOfNothingIsZero() {
        assertEquals(0, SaturationModel.sum(100, 0, PLAN));
        assertEquals(0, SaturationModel.sum(100, -5, PLAN));
        assertEquals(0, SaturationModel.sum(100, Double.NaN, PLAN));
        assertEquals(5, SaturationModel.sum(1e6, 5, new SaturationParams(256, 1, 0.25)), 1e-9);
    }
}

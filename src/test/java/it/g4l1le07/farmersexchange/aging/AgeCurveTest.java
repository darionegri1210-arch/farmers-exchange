package it.g4l1le07.farmersexchange.aging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AgeCurveTest {
    /** The curve of the modpack this mod was made for: x1.5 of the cost when young, x2.5 at one year, ceiling at 5 years. */
    private static final List<Double> PACK = List.of(1.0, 2.5 / 1.5, 2.75 / 1.5, 3.0 / 1.5, 3.25 / 1.5, 3.5 / 1.5);
    private static final int YOUNG_WINE = 462;

    @Test
    void eachYearHasItsMultiplier() {
        assertEquals(1.0, AgeCurve.multiplier(PACK, 0));
        assertEquals(2.5 / 1.5, AgeCurve.multiplier(PACK, 1));
        assertEquals(3.5 / 1.5, AgeCurve.multiplier(PACK, 5));
    }

    @Test
    void theLastMultiplierIsTheCeiling() {
        assertEquals(3.5 / 1.5, AgeCurve.multiplier(PACK, 6));
        assertEquals(3.5 / 1.5, AgeCurve.multiplier(PACK, 1000));
        assertEquals(3.5 / 1.5, AgeCurve.multiplier(PACK, Integer.MAX_VALUE));
        assertFalse(AgeCurve.atPeak(PACK, 4));
        assertTrue(AgeCurve.atPeak(PACK, 5));
        assertTrue(AgeCurve.atPeak(PACK, 40));
    }

    @Test
    void anUnknownAgeKeepsTheBasePrice() {
        assertEquals(1.0, AgeCurve.multiplier(PACK, AgeCurve.UNKNOWN));
        assertEquals(1.0, AgeCurve.multiplier(PACK, -7));
        assertEquals(1.0, AgeCurve.multiplier(List.of(), 3));
    }

    @Test
    void aSingleValueHoldsForEveryAge() {
        List<Double> flat = List.of(1.25);
        assertEquals(1.25, AgeCurve.multiplier(flat, 0));
        assertEquals(1.25, AgeCurve.multiplier(flat, 9));
        assertTrue(AgeCurve.atPeak(flat, 0));
    }

    @Test
    void pricesOfThePackWine() {
        // the table of PIANO.md, section 12, D14
        int[] expected = {462, 770, 847, 924, 1001, 1078, 1078};
        for (int years = 0; years < expected.length; years++) {
            assertEquals(expected[years], AgeCurve.apply(YOUNG_WINE, AgeCurve.multiplier(PACK, years)), "year " + years);
        }
    }

    @Test
    void pricesAreRoundedToTheNearestUnit() {
        assertEquals(2, AgeCurve.apply(1, 1.5));  // 1.5 rounds to even
        assertEquals(4, AgeCurve.apply(3, 1.4));  // 4.2
        assertEquals(5, AgeCurve.apply(3, 1.6));  // 4.8
        assertEquals(1, AgeCurve.apply(1, 1.0));
    }

    @Test
    void noOverflowAndNothingBelowZero() {
        assertEquals(Integer.MAX_VALUE, AgeCurve.apply(Integer.MAX_VALUE, 3));
        assertEquals(Integer.MAX_VALUE, AgeCurve.apply(Integer.MAX_VALUE / 2 + 1, 2));
        assertEquals(0, AgeCurve.apply(0, 3));
        assertEquals(0, AgeCurve.apply(-5, 3));
        assertEquals(40, AgeCurve.apply(40, Double.NaN));
        assertEquals(40, AgeCurve.apply(40, 0));
    }
}

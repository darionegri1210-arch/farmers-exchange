package it.g4l1le07.farmersexchange.season;

import static org.junit.jupiter.api.Assertions.assertEquals;

import it.g4l1le07.farmersexchange.api.FarmSeason;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SeasonRuleTest {
    private static final List<FarmSeason> WHEAT = List.of(FarmSeason.SUMMER, FarmSeason.AUTUMN);

    @Test
    void inSeasonThePriceStays() {
        assertEquals(1, SeasonRule.multiplier(WHEAT, FarmSeason.SUMMER, Optional.of(2.0), 1.5));
        assertEquals(1, SeasonRule.multiplier(WHEAT, FarmSeason.AUTUMN, Optional.empty(), 1.5));
    }

    @Test
    void outOfSeasonTheEntryWinsOverTheConfig() {
        assertEquals(2, SeasonRule.multiplier(WHEAT, FarmSeason.WINTER, Optional.of(2.0), 1.5));
        assertEquals(1.5, SeasonRule.multiplier(WHEAT, FarmSeason.SPRING, Optional.empty(), 1.5));
    }

    /** The whole prices of the pack, in units (100 = 1 spur): out-of-season / in-season gives them exactly. */
    @Test
    void thePackPricesComeOutExactly() {
        assertEquals(200, SeasonRule.apply(100, 2));
        assertEquals(300, SeasonRule.apply(200, 1.5));
        assertEquals(600, SeasonRule.apply(400, 1.5));
        assertEquals(2500, SeasonRule.apply(1600, 1.5625));
        // the same rule in whole spurs
        assertEquals(25, SeasonRule.apply(16, 25.0 / 16));
        assertEquals(3, SeasonRule.apply(2, 3.0 / 2));
    }

    @Test
    void roundingAndLimits() {
        assertEquals(38, SeasonRule.apply(25, 1.5)); // 37.5 rounds up
        assertEquals(7, SeasonRule.apply(7, 1));
        assertEquals(Integer.MAX_VALUE, SeasonRule.apply(Integer.MAX_VALUE, 100));
    }
}

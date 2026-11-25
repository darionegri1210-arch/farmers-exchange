package it.g4l1le07.farmersexchange.price;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.price.PriceInfo.SeasonState;
import java.util.List;
import org.junit.jupiter.api.Test;

class PriceInfoTest {
    private static PriceInfo withMultiplier(double multiplier) {
        return new PriceInfo(100, multiplier, SeasonState.UNKNOWN, List.of(), 1, 100, 0, 0);
    }

    @Test
    void seasonStateNeedsBothTheProductSeasonsAndTheCurrentSeason() {
        List<FarmSeason> wheat = List.of(FarmSeason.SUMMER, FarmSeason.AUTUMN);
        assertEquals(SeasonState.IN_SEASON, SeasonState.of(wheat, FarmSeason.SUMMER));
        assertEquals(SeasonState.OUT_OF_SEASON, SeasonState.of(wheat, FarmSeason.SPRING));
        assertEquals(SeasonState.UNKNOWN, SeasonState.of(List.of(), FarmSeason.SUMMER));
        assertEquals(SeasonState.UNKNOWN, SeasonState.of(wheat, null));
    }

    @Test
    void theMarketCountsAsSaturatedBelowNinetyNinePointFivePercent() {
        assertFalse(withMultiplier(1).saturated());
        assertFalse(withMultiplier(0.995).saturated());
        assertTrue(withMultiplier(0.9949).saturated());
        assertEquals(0, withMultiplier(1).dropPercent());
        assertEquals(0, withMultiplier(0.995).dropPercent());
    }

    @Test
    void aSaturatedMarketNeverShowsMinusZeroPercent() {
        assertEquals(1, withMultiplier(0.9949).dropPercent());
        assertEquals(1, withMultiplier(0.991).dropPercent());
        assertEquals(12, withMultiplier(0.88).dropPercent());
        assertEquals(25, withMultiplier(0.754).dropPercent());
        assertEquals(50, withMultiplier(0.5).dropPercent());
        assertEquals(100, withMultiplier(0).dropPercent());
    }

    @Test
    void whatToWaitForDependsOnHowFarTheMarketIs() {
        assertTrue(withMultiplier(0.94).belowAlmostFull());
        assertFalse(withMultiplier(0.95).belowAlmostFull());
        assertFalse(withMultiplier(0.97).belowAlmostFull());
    }

    @Test
    void theUnitPriceIsTheBasePriceTimesTheMultiplier() {
        assertEquals(87.5, withMultiplier(0.875).unitPrice(), 1e-9);
        assertEquals(100, withMultiplier(1).unitPrice(), 1e-9);
    }

    @Test
    void theSeasonsListCannotBeChangedFromOutside() {
        List<FarmSeason> seasons = new java.util.ArrayList<>(List.of(FarmSeason.SUMMER));
        PriceInfo info = new PriceInfo(100, 1, SeasonState.IN_SEASON, seasons, 1, 100, 0, 0);
        seasons.add(FarmSeason.WINTER);
        assertEquals(List.of(FarmSeason.SUMMER), info.seasons());
    }
}

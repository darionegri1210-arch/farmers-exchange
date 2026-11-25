package it.g4l1le07.farmersexchange.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FarmSubSeasonTest {
    @Test
    void twelveSubSeasonsThreePerSeasonInCalendarOrder() {
        FarmSubSeason[] all = FarmSubSeason.values();
        assertEquals(12, all.length);
        for (FarmSubSeason subSeason : all) {
            assertEquals(FarmSeason.values()[subSeason.ordinal() / 3], subSeason.season(), subSeason.name());
        }
    }

    @Test
    void namesStartWithEarlyMidLate() {
        String[] prefixes = {"EARLY_", "MID_", "LATE_"};
        for (FarmSubSeason subSeason : FarmSubSeason.values()) {
            String expected = prefixes[subSeason.ordinal() % 3] + subSeason.season().name();
            assertEquals(expected, subSeason.name());
        }
    }

    @Test
    void translationKeysAreLowerCase() {
        assertEquals("farmers_exchange.season.autumn", FarmSeason.AUTUMN.translationKey());
        assertEquals("farmers_exchange.sub_season.late_winter", FarmSubSeason.LATE_WINTER.translationKey());
    }

    @Test
    void seasonsAreFoundByNameInAnyCase() {
        assertEquals(java.util.Optional.of(FarmSeason.SUMMER), FarmSeason.byName("summer"));
        assertEquals(java.util.Optional.of(FarmSeason.SUMMER), FarmSeason.byName("SUMMER"));
        assertEquals(java.util.Optional.of(FarmSeason.AUTUMN), FarmSeason.byName("Autumn"));
        assertEquals(java.util.Optional.empty(), FarmSeason.byName("monsoon"));
        assertEquals(java.util.Optional.empty(), FarmSeason.byName(""));
        assertEquals("winter", FarmSeason.WINTER.serializedName());
    }
}

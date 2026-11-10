package it.g4l1le07.farmsim.api;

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
        assertEquals("farmsim_core.season.autumn", FarmSeason.AUTUMN.translationKey());
        assertEquals("farmsim_core.sub_season.late_winter", FarmSubSeason.LATE_WINTER.translationKey());
    }
}

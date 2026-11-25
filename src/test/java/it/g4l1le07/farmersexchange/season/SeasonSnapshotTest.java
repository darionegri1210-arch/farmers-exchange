package it.g4l1le07.farmersexchange.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.api.FarmSubSeason;
import org.junit.jupiter.api.Test;

class SeasonSnapshotTest {
    private static final int DAY = 24000;
    private static final int SUB_SEASON = 6 * DAY; // the pack uses 6 days per sub-season

    @Test
    void firstTickOfTheYear() {
        SeasonSnapshot s = new SeasonSnapshot(FarmSubSeason.EARLY_SPRING, 0, DAY, SUB_SEASON);

        assertEquals(FarmSeason.SPRING, s.season());
        assertEquals(6, s.subSeasonDays());
        assertEquals(18, s.seasonDays());
        assertEquals(1, s.dayOfSubSeason());
        assertEquals(1, s.dayOfSeason());
        assertEquals(6, s.daysUntilNextSubSeason());
        assertEquals(18, s.daysUntilNextSeason());
    }

    @Test
    void secondDayOfSummer() {
        int ticks = 3 * SUB_SEASON + DAY + 500;
        SeasonSnapshot s = new SeasonSnapshot(FarmSubSeason.EARLY_SUMMER, ticks, DAY, SUB_SEASON);

        assertEquals(FarmSeason.SUMMER, s.season());
        assertEquals(2, s.dayOfSubSeason());
        assertEquals(2, s.dayOfSeason());
        assertEquals(5, s.daysUntilNextSubSeason());
        assertEquals(17, s.daysUntilNextSeason());
    }

    @Test
    void startOfMidSpringIsDaySevenOfSpring() {
        SeasonSnapshot s = new SeasonSnapshot(FarmSubSeason.MID_SPRING, SUB_SEASON, DAY, SUB_SEASON);

        assertEquals(1, s.dayOfSubSeason());
        assertEquals(7, s.dayOfSeason());
        assertEquals(6, s.daysUntilNextSubSeason());
        assertEquals(12, s.daysUntilNextSeason());
    }

    @Test
    void lastTickOfTheYear() {
        SeasonSnapshot s = new SeasonSnapshot(FarmSubSeason.LATE_WINTER, 12 * SUB_SEASON - 1, DAY, SUB_SEASON);

        assertEquals(6, s.dayOfSubSeason());
        assertEquals(18, s.dayOfSeason());
        assertEquals(1, s.daysUntilNextSubSeason());
        assertEquals(1, s.daysUntilNextSeason());
    }

    @Test
    void oneDaySubSeasons() {
        SeasonSnapshot s = new SeasonSnapshot(FarmSubSeason.LATE_SPRING, 2 * DAY + 1, DAY, DAY);

        assertEquals(1, s.subSeasonDays());
        assertEquals(3, s.seasonDays());
        assertEquals(1, s.dayOfSubSeason());
        assertEquals(3, s.dayOfSeason());
        assertEquals(1, s.daysUntilNextSubSeason());
        assertEquals(1, s.daysUntilNextSeason());
    }

    @Test
    void brokenDurationsDoNotDivideByZero() {
        SeasonSnapshot s = new SeasonSnapshot(FarmSubSeason.EARLY_SPRING, -5, 0, 0);

        assertEquals(0, s.cycleTicks());
        assertEquals(1, s.dayTicks());
        assertEquals(1, s.subSeasonTicks());
        assertEquals(1, s.dayOfSubSeason());
        assertEquals(3, s.daysUntilNextSeason());
    }

    @Test
    void hugeSubSeasonsDoNotOverflow() {
        SeasonSnapshot s = new SeasonSnapshot(FarmSubSeason.EARLY_SPRING, 0, DAY, Integer.MAX_VALUE);

        assertEquals(Integer.MAX_VALUE / DAY, s.subSeasonDays());
        assertEquals((int) (3L * Integer.MAX_VALUE / DAY), s.seasonDays());
        assertEquals(s.seasonDays() + 1, s.daysUntilNextSeason());
    }

    @Test
    void subSeasonIsRequired() {
        assertThrows(NullPointerException.class, () -> new SeasonSnapshot(null, 0, DAY, SUB_SEASON));
    }
}

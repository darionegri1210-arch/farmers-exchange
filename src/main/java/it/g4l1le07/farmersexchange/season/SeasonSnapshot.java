package it.g4l1le07.farmersexchange.season;

import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.api.FarmSubSeason;
import java.util.Objects;

/**
 * The season of a level at one moment. Plain data: no Minecraft or Serene Seasons types.
 *
 * @param subSeason      current sub-season
 * @param cycleTicks     ticks since the start of the year (early spring)
 * @param dayTicks       length of a day in ticks
 * @param subSeasonTicks length of a sub-season in ticks
 */
public record SeasonSnapshot(FarmSubSeason subSeason, int cycleTicks, int dayTicks, int subSeasonTicks) {
    public SeasonSnapshot {
        Objects.requireNonNull(subSeason, "subSeason");
        cycleTicks = Math.max(0, cycleTicks);
        dayTicks = Math.max(1, dayTicks);
        subSeasonTicks = Math.max(dayTicks, subSeasonTicks);
    }

    public FarmSeason season() {
        return subSeason.season();
    }

    /** Days in a sub-season. */
    public int subSeasonDays() {
        return subSeasonTicks / dayTicks;
    }

    /** Days in a season (three sub-seasons). */
    public int seasonDays() {
        return (int) (seasonTicks() / dayTicks);
    }

    /** Day of the current sub-season, starting at 1. */
    public int dayOfSubSeason() {
        return cycleTicks % subSeasonTicks / dayTicks + 1;
    }

    /** Day of the current season, starting at 1. */
    public int dayOfSeason() {
        return (int) (cycleTicks % seasonTicks() / dayTicks) + 1;
    }

    /** Days left before the sub-season changes, at least 1. */
    public int daysUntilNextSubSeason() {
        return Math.ceilDiv(subSeasonTicks - cycleTicks % subSeasonTicks, dayTicks);
    }

    /** Days left before the season changes, at least 1. */
    public int daysUntilNextSeason() {
        long seasonTicks = seasonTicks();
        return (int) Math.ceilDiv(seasonTicks - cycleTicks % seasonTicks, (long) dayTicks);
    }

    private long seasonTicks() {
        return 3L * subSeasonTicks;
    }
}

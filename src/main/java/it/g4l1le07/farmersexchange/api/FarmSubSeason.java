package it.g4l1le07.farmersexchange.api;

import java.util.Locale;

/** The twelve sub-seasons, in calendar order. Names match Serene Seasons. */
public enum FarmSubSeason {
    EARLY_SPRING(FarmSeason.SPRING),
    MID_SPRING(FarmSeason.SPRING),
    LATE_SPRING(FarmSeason.SPRING),
    EARLY_SUMMER(FarmSeason.SUMMER),
    MID_SUMMER(FarmSeason.SUMMER),
    LATE_SUMMER(FarmSeason.SUMMER),
    EARLY_AUTUMN(FarmSeason.AUTUMN),
    MID_AUTUMN(FarmSeason.AUTUMN),
    LATE_AUTUMN(FarmSeason.AUTUMN),
    EARLY_WINTER(FarmSeason.WINTER),
    MID_WINTER(FarmSeason.WINTER),
    LATE_WINTER(FarmSeason.WINTER);

    private final FarmSeason season;
    private final String translationKey;

    FarmSubSeason(FarmSeason season) {
        this.season = season;
        this.translationKey = "farmers_exchange.sub_season." + name().toLowerCase(Locale.ROOT);
    }

    public FarmSeason season() {
        return season;
    }

    /** Language key of the display name, e.g. {@code farmers_exchange.sub_season.early_spring}. */
    public String translationKey() {
        return translationKey;
    }
}

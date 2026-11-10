package it.g4l1le07.farmsim.api;

/** The four seasons, in calendar order. */
public enum FarmSeason {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER;

    private final String translationKey = "farmsim_core.season." + name().toLowerCase(java.util.Locale.ROOT);

    /** Language key of the display name, e.g. {@code farmsim_core.season.spring}. */
    public String translationKey() {
        return translationKey;
    }
}

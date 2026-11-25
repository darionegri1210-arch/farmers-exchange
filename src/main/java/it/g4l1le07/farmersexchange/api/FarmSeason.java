package it.g4l1le07.farmersexchange.api;

import java.util.Locale;
import java.util.Optional;

/** The four seasons, in calendar order. */
public enum FarmSeason {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER;

    private final String translationKey = "farmers_exchange.season." + name().toLowerCase(Locale.ROOT);

    /** Language key of the display name, e.g. {@code farmers_exchange.season.spring}. */
    public String translationKey() {
        return translationKey;
    }

    /** Name used in data packs: {@code spring}, {@code summer}, {@code autumn}, {@code winter}. */
    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The season with this name, in any case ({@code "spring"}, {@code "SPRING"}). */
    public static Optional<FarmSeason> byName(String name) {
        for (FarmSeason season : values()) {
            if (season.name().equalsIgnoreCase(name)) {
                return Optional.of(season);
            }
        }
        return Optional.empty();
    }
}

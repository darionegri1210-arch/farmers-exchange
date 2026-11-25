package it.g4l1le07.farmersexchange.season;

import it.g4l1le07.farmersexchange.api.FarmSubSeason;
import net.minecraft.world.level.Level;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;

/** The only class that touches Serene Seasons. Everything else goes through {@link SeasonTracker}. */
final class SereneSeasonsBridge {
    private static final FarmSubSeason[] BY_SERENE_ORDINAL = buildTable();

    private SereneSeasonsBridge() {
    }

    /** Works on both sides: Serene Seasons keeps the client in sync by itself. */
    static SeasonSnapshot read(Level level) {
        ISeasonState state = SeasonHelper.getSeasonState(level);
        return new SeasonSnapshot(
                BY_SERENE_ORDINAL[state.getSubSeason().ordinal()],
                state.getSeasonCycleTicks(),
                state.getDayDuration(),
                state.getSubSeasonDuration());
    }

    // Matched by name, so a reordering on their side cannot shift our seasons.
    private static FarmSubSeason[] buildTable() {
        Season.SubSeason[] theirs = Season.SubSeason.values();
        FarmSubSeason[] table = new FarmSubSeason[theirs.length];
        for (Season.SubSeason subSeason : theirs) {
            table[subSeason.ordinal()] = FarmSubSeason.valueOf(subSeason.name());
        }
        return table;
    }
}

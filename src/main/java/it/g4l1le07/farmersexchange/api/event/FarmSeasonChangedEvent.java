package it.g4l1le07.farmersexchange.api.event;

import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.api.FarmSubSeason;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Fired on {@link NeoForge#EVENT_BUS}, on the server thread, every time the sub-season of the
 * overworld changes while a world is running. Check {@link #isSeasonChange()} to react only when
 * the season itself changes (four times a year instead of twelve).
 *
 * <p>Not fired when a world is opened: read the starting season from
 * {@link it.g4l1le07.farmersexchange.api.FarmersExchangeAPI#getSubSeason()}.
 */
public final class FarmSeasonChangedEvent extends Event {
    private final MinecraftServer server;
    private final FarmSubSeason oldSubSeason;
    private final FarmSubSeason newSubSeason;

    public FarmSeasonChangedEvent(MinecraftServer server, FarmSubSeason oldSubSeason, FarmSubSeason newSubSeason) {
        this.server = server;
        this.oldSubSeason = oldSubSeason;
        this.newSubSeason = newSubSeason;
    }

    public MinecraftServer getServer() {
        return server;
    }

    public FarmSubSeason getOldSubSeason() {
        return oldSubSeason;
    }

    public FarmSubSeason getNewSubSeason() {
        return newSubSeason;
    }

    public FarmSeason getOldSeason() {
        return oldSubSeason.season();
    }

    public FarmSeason getNewSeason() {
        return newSubSeason.season();
    }

    /** True when the season changed, false when only the sub-season did. */
    public boolean isSeasonChange() {
        return oldSubSeason.season() != newSubSeason.season();
    }
}

package it.g4l1le07.farmsim.season;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.api.event.FarmSeasonChangedEvent;
import it.g4l1le07.farmsim.config.FarmSimConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Single source of truth for the season. Reads the overworld of the running server at a fixed
 * interval and posts {@link FarmSeasonChangedEvent} when the sub-season changes.
 *
 * <p>Polling is deliberate: the Serene Seasons event lives on the GlitchCore bus, is not fired
 * when a world opens, and remembers the previous world in single player.
 */
public final class SeasonTracker {
    private static final SeasonTracker INSTANCE = new SeasonTracker();

    /** Null while no server runs in this JVM. Read from any thread, written on the server thread. */
    @Nullable
    private volatile SeasonSnapshot current;
    private int ticksUntilCheck;
    private boolean readFailureLogged;

    private SeasonTracker() {
    }

    public static SeasonTracker get() {
        return INSTANCE;
    }

    /** Season of the running server's overworld, or null when no server runs in this JVM. */
    @Nullable
    public SeasonSnapshot current() {
        return current;
    }

    /** Reads the season of a level right now. Works on both sides. */
    public SeasonSnapshot read(Level level) {
        return SereneSeasonsBridge.read(level);
    }

    /**
     * True when Serene Seasons already lists the fertile seasons of the item in its tooltip, so
     * that ours does not repeat them. Works on both sides once tags are loaded.
     */
    public boolean showsFertileSeasons(Item item) {
        return SereneSeasonsBridge.listsFertileSeasons(item);
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        current = null;
        ticksUntilCheck = 0;
        readFailureLogged = false;
        refresh(event.getServer());
        SeasonSnapshot start = current;
        if (start != null) {
            FarmSimCore.LOGGER.info("Season at server start: {}", start.subSeason());
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        current = null;
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (--ticksUntilCheck > 0) {
            return;
        }
        ticksUntilCheck = FarmSimConfig.seasonCheckInterval();
        refresh(event.getServer());
    }

    private void refresh(MinecraftServer server) {
        SeasonSnapshot now;
        try {
            now = SereneSeasonsBridge.read(server.overworld());
        } catch (RuntimeException e) {
            // A failure in another mod must not take the server down every tick.
            if (!readFailureLogged) {
                readFailureLogged = true;
                FarmSimCore.LOGGER.error("Could not read the season from Serene Seasons, keeping the last known one", e);
            }
            return;
        }

        SeasonSnapshot before = current;
        current = now;
        if (before != null && before.subSeason() != now.subSeason()) {
            FarmSimCore.LOGGER.info("Season changed: {} -> {}", before.subSeason(), now.subSeason());
            NeoForge.EVENT_BUS.post(new FarmSeasonChangedEvent(server, before.subSeason(), now.subSeason()));
        }
    }
}

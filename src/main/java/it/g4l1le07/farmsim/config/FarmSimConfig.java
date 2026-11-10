package it.g4l1le07.farmsim.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config ({@code config/farmsim_core-server.toml}), synced to clients by NeoForge. */
public final class FarmSimConfig {
    private static final int DEFAULT_SEASON_CHECK_INTERVAL = 20;

    public static final ModConfigSpec SERVER_SPEC;
    private static final ModConfigSpec.IntValue SEASON_CHECK_INTERVAL;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("season");
        SEASON_CHECK_INTERVAL = builder
                .comment("How often the season is read from Serene Seasons, in ticks (20 = once a second).")
                .translation("farmsim_core.configuration.season.check_interval_ticks")
                .defineInRange("check_interval_ticks", DEFAULT_SEASON_CHECK_INTERVAL, 1, 1200);
        builder.pop();

        SERVER_SPEC = builder.build();
    }

    private FarmSimConfig() {
    }

    /** Safe to call before the server config is loaded: falls back to the default. */
    public static int seasonCheckInterval() {
        return SERVER_SPEC.isLoaded() ? SEASON_CHECK_INTERVAL.get() : DEFAULT_SEASON_CHECK_INTERVAL;
    }
}

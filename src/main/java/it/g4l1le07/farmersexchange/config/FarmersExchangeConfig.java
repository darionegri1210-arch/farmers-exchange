package it.g4l1le07.farmersexchange.config;

import it.g4l1le07.farmersexchange.market.SaturationParams;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config ({@code config/farmers_exchange-server.toml}; a copy in a world's
 * {@code serverconfig} folder overrides it for that world), synced to clients by NeoForge.
 * Every accessor is safe before the config is loaded: it answers with the default.
 */
public final class FarmersExchangeConfig {
    private static final int DEFAULT_SEASON_CHECK_INTERVAL = 20;
    private static final double DEFAULT_OUT_OF_SEASON = 1.5;
    private static final boolean DEFAULT_SATURATION_ENABLED = true;
    private static final double DEFAULT_GLOBAL_MIN = 0.25;
    private static final int DEFAULT_RECOVERY_INTERVAL = 1000;
    private static final int DEFAULT_SYNC_INTERVAL = 100;
    private static final double DEFAULT_THRESHOLD = 256;
    private static final double DEFAULT_MIN = 0.5;
    private static final double DEFAULT_RECOVERY_PER_DAY = 0.25;
    private static final boolean DEFAULT_PAY_FROM_BANK = true;
    private static final boolean DEFAULT_GROWTH_GUARD = true;

    public static final ModConfigSpec SERVER_SPEC;
    private static final ModConfigSpec.IntValue SEASON_CHECK_INTERVAL;
    private static final ModConfigSpec.DoubleValue OUT_OF_SEASON;
    private static final ModConfigSpec.BooleanValue SATURATION_ENABLED;
    private static final ModConfigSpec.DoubleValue GLOBAL_MIN;
    private static final ModConfigSpec.IntValue RECOVERY_INTERVAL;
    private static final ModConfigSpec.IntValue SYNC_INTERVAL;
    private static final ModConfigSpec.DoubleValue THRESHOLD;
    private static final ModConfigSpec.DoubleValue MIN;
    private static final ModConfigSpec.DoubleValue RECOVERY_PER_DAY;
    private static final ModConfigSpec.BooleanValue PAY_FROM_BANK;
    private static final ModConfigSpec.BooleanValue GROWTH_GUARD;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("season");
        SEASON_CHECK_INTERVAL = builder
                .comment("How often the season is read from Serene Seasons, in ticks (20 = once a second).")
                .translation("farmers_exchange.configuration.season.check_interval_ticks")
                .defineInRange("check_interval_ticks", DEFAULT_SEASON_CHECK_INTERVAL, 1, 1200);
        OUT_OF_SEASON = builder
                .comment("Price multiplier of a product sold out of its season (farmers_exchange:seasons data map).",
                        "An entry of the data map can set its own with out_of_season_multiplier. 1 = no change.")
                .translation("farmers_exchange.configuration.season.out_of_season_multiplier")
                .defineInRange("out_of_season_multiplier", DEFAULT_OUT_OF_SEASON, 0.01, 100);
        GROWTH_GUARD = builder
                .comment("When Serene Seasons is set to out_of_season_crop_behavior = 1 (\"Can't grow\"), crops out of season",
                        "do not grow from bone meal used by machines and other mods either (dispensers, fertilizers,",
                        "watering cans, rich soil, sprinklers): the same rule Serene Seasons applies to players.",
                        "Crops in season, crops under greenhouse glass and crops without a season tag are not affected.",
                        "false: only Serene Seasons decides, as without this mod.")
                .translation("farmers_exchange.configuration.season.out_of_season_growth_guard")
                .define("out_of_season_growth_guard", DEFAULT_GROWTH_GUARD);
        builder.pop();

        builder.comment("Market saturation: selling a lot of the same product lowers its price, time brings it back.")
                .push("saturation");
        SATURATION_ENABLED = builder
                .comment("Turns market saturation on or off. When off everything sells at its base price.")
                .translation("farmers_exchange.configuration.saturation.enabled")
                .define("enabled", DEFAULT_SATURATION_ENABLED);
        GLOBAL_MIN = builder
                .comment("Hard floor of the price multiplier: no data pack can push a price below this share of its base value.")
                .translation("farmers_exchange.configuration.saturation.global_min_multiplier")
                .defineInRange("global_min_multiplier", DEFAULT_GLOBAL_MIN, 0, 1);
        RECOVERY_INTERVAL = builder
                .comment("How often markets recover, in ticks of in-game day time (24000 = once a day).",
                        "The recovery after a full day is the same whatever the interval.")
                .translation("farmers_exchange.configuration.saturation.recovery_interval_ticks")
                .defineInRange("recovery_interval_ticks", DEFAULT_RECOVERY_INTERVAL, 20, 24000);
        SYNC_INTERVAL = builder
                .comment("Shortest time between two price updates sent to the players, in ticks.")
                .translation("farmers_exchange.configuration.saturation.sync_interval_ticks")
                .defineInRange("sync_interval_ticks", DEFAULT_SYNC_INTERVAL, 1, 1200);

        builder.comment("Used for every product that the farmers_exchange:saturation data map does not describe,",
                "and for the fields an entry leaves out.").push("defaults");
        THRESHOLD = builder
                .comment("Pieces sold at which the price has lost half of what it can lose.")
                .translation("farmers_exchange.configuration.saturation.defaults.threshold")
                .defineInRange("threshold", DEFAULT_THRESHOLD, 1, 1_000_000_000);
        MIN = builder
                .comment("Lowest price multiplier (1 = no saturation).")
                .translation("farmers_exchange.configuration.saturation.defaults.min")
                .defineInRange("min", DEFAULT_MIN, 0, 1);
        RECOVERY_PER_DAY = builder
                .comment("Share of the sold volume that disappears every in-game day.")
                .translation("farmers_exchange.configuration.saturation.defaults.recovery_per_day")
                .defineInRange("recovery_per_day", DEFAULT_RECOVERY_PER_DAY, 0, 1);
        builder.pop();
        builder.pop();

        builder.comment("The market of Farming for Blockheads: offers paid in coins take any coins worth as much, and give change.")
                .push("market");
        PAY_FROM_BANK = builder
                .comment("When the coins in the payment slot and in the inventory are not enough, the rest comes from",
                        "the player's bank account of Numismatics. false: coins only.")
                .translation("farmers_exchange.configuration.market.pay_from_bank")
                .define("pay_from_bank", DEFAULT_PAY_FROM_BANK);
        builder.pop();

        SERVER_SPEC = builder.build();
    }

    private FarmersExchangeConfig() {
    }

    public static int seasonCheckInterval() {
        return SERVER_SPEC.isLoaded() ? SEASON_CHECK_INTERVAL.get() : DEFAULT_SEASON_CHECK_INTERVAL;
    }

    /**
     * True when a world with this mod is running, here or on the server this client is connected
     * to. Elsewhere prices are left alone, whatever data maps another server left behind.
     */
    public static boolean rulesKnown() {
        return SERVER_SPEC.isLoaded();
    }

    /** For products of the seasons data map without their own multiplier. */
    public static double outOfSeasonMultiplier() {
        return SERVER_SPEC.isLoaded() ? OUT_OF_SEASON.get() : DEFAULT_OUT_OF_SEASON;
    }

    /**
     * Whether bone meal from machines and other mods is held to the season rule. False on a client
     * connected to a server without this mod.
     */
    public static boolean outOfSeasonGrowthGuard() {
        return SERVER_SPEC.isLoaded() && GROWTH_GUARD.get();
    }

    public static boolean payFromBank() {
        return SERVER_SPEC.isLoaded() ? PAY_FROM_BANK.get() : DEFAULT_PAY_FROM_BANK;
    }

    public static boolean saturationEnabled() {
        return SERVER_SPEC.isLoaded() ? SATURATION_ENABLED.get() : DEFAULT_SATURATION_ENABLED;
    }

    /**
     * True when a world with this mod is running, here or on the server this client is connected
     * to, and saturation is on. A client on a server without the mod gets false: no server config
     * arrived, so nothing saturates there.
     */
    public static boolean saturationActive() {
        return SERVER_SPEC.isLoaded() && SATURATION_ENABLED.get();
    }

    public static double globalMinMultiplier() {
        return SERVER_SPEC.isLoaded() ? GLOBAL_MIN.get() : DEFAULT_GLOBAL_MIN;
    }

    public static int recoveryIntervalTicks() {
        return SERVER_SPEC.isLoaded() ? RECOVERY_INTERVAL.get() : DEFAULT_RECOVERY_INTERVAL;
    }

    public static int syncIntervalTicks() {
        return SERVER_SPEC.isLoaded() ? SYNC_INTERVAL.get() : DEFAULT_SYNC_INTERVAL;
    }

    public static double defaultThreshold() {
        return SERVER_SPEC.isLoaded() ? THRESHOLD.get() : DEFAULT_THRESHOLD;
    }

    public static double defaultMin() {
        return SERVER_SPEC.isLoaded() ? MIN.get() : DEFAULT_MIN;
    }

    public static double defaultRecoveryPerDay() {
        return SERVER_SPEC.isLoaded() ? RECOVERY_PER_DAY.get() : DEFAULT_RECOVERY_PER_DAY;
    }

    /** The fallback parameters, with the global floor already applied. */
    public static SaturationParams defaultParams() {
        return new SaturationParams(defaultThreshold(), Math.max(defaultMin(), globalMinMultiplier()), defaultRecoveryPerDay());
    }

    /** Lets the market take money from the bank, or not, for the running game. The config file is not rewritten. */
    public static void setPayFromBank(boolean allowed) {
        PAY_FROM_BANK.set(allowed);
    }

    /** Switches saturation on or off for the running game. The config file is not rewritten. */
    public static void setSaturationEnabled(boolean enabled) {
        SATURATION_ENABLED.set(enabled);
    }

    /** Switches the out-of-season growth guard for the running game. The config file is not rewritten. */
    public static void setOutOfSeasonGrowthGuard(boolean on) {
        GROWTH_GUARD.set(on);
    }
}

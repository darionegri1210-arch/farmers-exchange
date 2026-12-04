package it.g4l1le07.farmersexchange.bootstrap;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether the hooks into other mods are in place. Written by the mixin plugin while classes
 * load, read by the rest of the mod to report an unsupported version instead of failing.
 */
public final class HookStatus {
    /** The per-piece price hook in the sell loop of wd's Selling Bin. */
    public static final String SELLING_BIN_SELL = "selling_bin.sell";
    /** The license check on the market of Farming for Blockheads. */
    public static final String FFB_MARKET_LICENSE = "farmingforblockheads.market_license";
    /** The price of market offers written as a value. Only a display. */
    public static final String FFB_PAYMENT_TEXT = "farmingforblockheads.payment_text";
    /** The one-line "Stored" tooltip of the Selling Bin. Only a display. */
    public static final String SELLING_BIN_STORED = "selling_bin.stored_tooltip";
    /** The market of Farming for Blockheads takes offers paid in coins by value (onItemBought). */
    public static final String FFB_PAYMENT_CHARGE = "farmingforblockheads.payment_charge";
    /** Where a click on the market of Farming for Blockheads starts and ends (clicked). */
    public static final String FFB_CLICK = "farmingforblockheads.click";

    // Bone meal growth of other mods, held to the season rule (season.OutOfSeasonGrowth).
    /** Fertilizer item of Farm & Charm. */
    public static final String GROWTH_FERTILIZER = "farm_and_charm.fertilizer";
    /** Fertilized Farmland of Farm & Charm. */
    public static final String GROWTH_FERTILIZED_FARMLAND = "farm_and_charm.fertilized_farmland";
    /** Fertilized Soil of Farm & Charm. */
    public static final String GROWTH_FERTILIZED_SOIL = "farm_and_charm.fertilized_soil";
    /** Watering Can of Meadow, used on a crop. */
    public static final String GROWTH_WATERING_CAN = "meadow.watering_can";
    /** Watering Can of Meadow, used on the ground around crops. */
    public static final String GROWTH_WATERING_CAN_AREA = "meadow.watering_can_area";
    /** Rich Soil and Rich Soil Farmland of Farmer's Delight. */
    public static final String GROWTH_RICH_SOIL = "farmersdelight.rich_soil";
    /** Sprinkler of Slice & Dice with fertilizer. */
    public static final String GROWTH_SPRINKLER = "sliceanddice.sprinkler_fertilizer";

    public enum State {
        /** The target mod is not installed, or its class was never looked at. */
        ABSENT,
        /** The target class does not look like the version this mod was written for. */
        UNSUPPORTED,
        /**
         * The target looked right and the mixin went in. MixinExtras inserts a wrap while the class
         * finishes loading; the first sale through the Selling Bin hook turns this into APPLIED.
         */
        READY,
        /** Confirmed working: the hook is in the bytecode, or a sale went through it. */
        APPLIED,
        /** The mixin went in without its handler: the hook cannot work. */
        NOT_APPLIED;

        /** False once it is certain that the hook is missing. */
        public boolean usable() {
            return this == READY || this == APPLIED;
        }
    }

    private static final Map<String, State> STATES = new ConcurrentHashMap<>();

    private HookStatus() {
    }

    public static State get(String hook) {
        return STATES.getOrDefault(hook, State.ABSENT);
    }

    static void set(String hook, State state) {
        STATES.put(hook, state);
    }

    /** Called by a hook the first time it runs: from now on it is known to work. */
    public static void confirm(String hook) {
        STATES.put(hook, State.APPLIED);
    }
}

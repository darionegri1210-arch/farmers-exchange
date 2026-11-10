package it.g4l1le07.farmsim.api;

import it.g4l1le07.farmsim.price.PriceSources;
import it.g4l1le07.farmsim.season.SeasonSnapshot;
import it.g4l1le07.farmsim.season.SeasonTracker;
import it.g4l1le07.farmsim.util.ClientLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Public entry point of FarmSim Core, for other mods and for KubeJS scripts.
 *
 * <p>In KubeJS the class is available in every script as {@code FarmSim}, or with
 * {@code Java.loadClass('it.g4l1le07.farmsim.api.FarmSimAPI')}:
 *
 * <pre>{@code
 * FarmSim.getSeasonName()                  // 'SPRING', 'SUMMER', 'AUTUMN' or 'WINTER'
 * FarmSim.getSellPrice('16x minecraft:wheat')
 * }</pre>
 *
 * <p>Prices are in the units of the price source. With wd's Selling Bin they are its value units
 * (the same numbers as in the {@code selling_bin:selling_bin_value} data map).
 *
 * <p>Every method works on both sides. The methods without a {@link Level} argument can be called
 * from any thread; the ones that take a level must run on the thread that owns it.
 */
public final class FarmSimAPI {
    private FarmSimAPI() {
    }

    // ---------------------------------------------------------------- seasons

    /**
     * True when the season can be read: a server is running in this JVM, or the client is in a
     * world. False in menus and while data packs load before the world starts.
     */
    public static boolean isSeasonKnown() {
        return SeasonTracker.get().current() != null || ClientLevelAccess.get() != null;
    }

    /**
     * Current sub-season of the overworld. On a client connected to a remote server, the
     * sub-season of the level the player is in. {@link FarmSubSeason#EARLY_SPRING} while
     * {@link #isSeasonKnown()} is false.
     */
    public static FarmSubSeason getSubSeason() {
        SeasonSnapshot server = SeasonTracker.get().current();
        if (server != null) {
            return server.subSeason();
        }
        Level clientLevel = ClientLevelAccess.get();
        if (clientLevel != null) {
            return SeasonTracker.get().read(clientLevel).subSeason();
        }
        return FarmSubSeason.EARLY_SPRING;
    }

    /** Current season, see {@link #getSubSeason()}. */
    public static FarmSeason getSeason() {
        return getSubSeason().season();
    }

    /** Current season as text: {@code SPRING}, {@code SUMMER}, {@code AUTUMN} or {@code WINTER}. */
    public static String getSeasonName() {
        return getSeason().name();
    }

    /** Sub-season of a specific level, read right now. */
    public static FarmSubSeason getSubSeason(Level level) {
        return SeasonTracker.get().read(level).subSeason();
    }

    /** Season of a specific level, read right now. */
    public static FarmSeason getSeason(Level level) {
        return getSubSeason(level).season();
    }

    // ----------------------------------------------------------------- market

    /**
     * How much of its base price the item sells for right now: 1.0 is the full price, lower
     * values mean the market is saturated. Always 1.0 until market saturation is active.
     */
    public static double getSaturationMultiplier(ItemStack stack) {
        return 1.0;
    }

    /**
     * Base price of one piece, before market saturation. Already includes whatever the price
     * source applies by itself (for the Selling Bin: processors and its global multiplier).
     * 0 if the item cannot be sold or no selling mod is installed.
     */
    public static int getBasePrice(ItemStack stack) {
        return PriceSources.basePrice(stack);
    }

    /** What the next piece sold would pay: base price times the saturation multiplier. */
    public static double getUnitSellPrice(ItemStack stack) {
        return getBasePrice(stack) * getSaturationMultiplier(stack);
    }

    /** What the whole stack would pay if sold now, piece by piece. */
    public static long getSellPrice(ItemStack stack) {
        return Math.round(getUnitSellPrice(stack) * stack.getCount());
    }
}

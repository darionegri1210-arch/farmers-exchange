package it.g4l1le07.farmersexchange.api;

import it.g4l1le07.farmersexchange.aging.AgePricing;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.price.PriceSources;
import it.g4l1le07.farmersexchange.season.SeasonPricing;
import it.g4l1le07.farmersexchange.season.SeasonSnapshot;
import it.g4l1le07.farmersexchange.season.SeasonTracker;
import it.g4l1le07.farmersexchange.util.ClientLevelAccess;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Public entry point of Farmers' Exchange, for other mods and for KubeJS scripts.
 *
 * <p>In KubeJS the class is available in every script as {@code FarmersExchange}, or with
 * {@code Java.loadClass('it.g4l1le07.farmersexchange.api.FarmersExchangeAPI')}:
 *
 * <pre>{@code
 * FarmersExchange.getSeasonName()                         // 'SPRING', 'SUMMER', 'AUTUMN' or 'WINTER'
 * FarmersExchange.isInSeason('minecraft:wheat')
 * FarmersExchange.getSaturationMultiplier('minecraft:wheat')
 * FarmersExchange.getSellPrice('16x minecraft:wheat')
 * }</pre>
 *
 * <p>Prices are in the units of the price source. With wd's Selling Bin they are its value units
 * (the same numbers as in the {@code selling_bin:selling_bin_value} data map).
 *
 * <p><b>Sides and threads.</b> Every method works on both sides. On the server thread the market
 * methods answer with the real state of the market. Anywhere else (the client, also in single
 * player) they answer with what the server last told the client: the same numbers, a few seconds
 * late at most and within a unit for whole stacks. The methods that take a {@link Level} must run
 * on the thread that owns it; {@link #recordSale} only works on the server thread.
 */
public final class FarmersExchangeAPI {
    private FarmersExchangeAPI() {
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

    /**
     * Seasons in which the product grows, in calendar order, from the {@code farmers_exchange:seasons}
     * data map. Empty when no data pack says.
     */
    public static List<FarmSeason> getProductSeasons(ItemStack stack) {
        return stack.isEmpty() ? List.of() : FarmersExchangeDataMaps.seasonsOf(stack.getItem());
    }

    /**
     * True when the product grows in the current season. False when it does not, and also when
     * the season is not known yet or no data pack gives the product's seasons.
     */
    public static boolean isInSeason(ItemStack stack) {
        return isSeasonKnown() && getProductSeasons(stack).contains(getSeason());
    }

    /**
     * Price multiplier of the season now: 1 in season and for products without seasons; out of
     * season the {@code out_of_season_multiplier} of the product, or the one of the server config.
     * Already part of {@link #getBasePrice(ItemStack)}.
     */
    public static double getSeasonMultiplier(ItemStack stack) {
        return SeasonPricing.multiplier(stack);
    }

    // ----------------------------------------------------------------- market

    /**
     * True when selling a lot of the same product lowers its price: the server config says so
     * and, on a client, the server it is connected to has this mod.
     */
    public static boolean isSaturationEnabled() {
        return FarmersExchangeConfig.saturationActive();
    }

    /**
     * How much of its base price the next piece of the item sells for: 1.0 is the full price,
     * lower values mean the market is saturated. Reading it never changes the market.
     */
    public static double getSaturationMultiplier(ItemStack stack) {
        if (stack.isEmpty()) {
            return 1;
        }
        MarketManager market = MarketManager.get();
        return market.isOnServerThread() ? market.multiplier(stack.getItem()) : ClientMarket.multiplier(stack.getItem());
    }

    /**
     * Base price of one piece, before market saturation. Already includes whatever the price
     * source applies by itself (for the Selling Bin: processors and its global multiplier) and,
     * for items in the {@code farmers_exchange:aging} data map, the age of the stack.
     * 0 if the item cannot be sold or no selling mod is installed.
     */
    public static int getBasePrice(ItemStack stack) {
        return PriceSources.basePrice(stack);
    }

    // ------------------------------------------------------------------- aging

    /**
     * Age of the stack in whole years, for items in the {@code farmers_exchange:aging} data map (wine
     * of Vinery: the number its tooltip shows). -1 when the item's age does not matter or cannot
     * be read (no data, Vinery missing, a wine never brewed).
     */
    public static int getAgeYears(ItemStack stack) {
        return AgePricing.years(stack, AgePricing.currentLevel());
    }

    /**
     * How much the age of the stack multiplies its base price: 1.0 when its age does not matter
     * or cannot be read. Already included in {@link #getBasePrice}.
     */
    public static double getAgeMultiplier(ItemStack stack) {
        return AgePricing.multiplier(stack, AgePricing.currentLevel());
    }

    /** What the next piece sold would pay: base price times the saturation multiplier. */
    public static double getUnitSellPrice(ItemStack stack) {
        return getBasePrice(stack) * getSaturationMultiplier(stack);
    }

    /**
     * What the whole stack would pay if sold now, piece by piece: the price drops while the
     * stack is sold, so this is less than the unit price times the count. On the server thread
     * the result is exactly what a sale would pay; elsewhere it is within a unit of it.
     */
    public static long getSellPrice(ItemStack stack) {
        int basePrice = getBasePrice(stack);
        MarketManager market = MarketManager.get();
        return market.isOnServerThread() ? market.quote(stack, basePrice) : ClientMarket.quote(stack, basePrice);
    }

    /**
     * Records a sale made outside the Selling Bin (a script shop, a vendor) at the base price of
     * the item, so that every way of selling weighs on the same market. Returns what the stack
     * pays; giving the money and removing the items is up to the caller.
     *
     * @throws IllegalStateException when not called on the server thread
     */
    public static long recordSale(ItemStack stack) {
        return recordSale(stack, getBasePrice(stack));
    }

    /**
     * Like {@link #recordSale(ItemStack)}, with a base price per piece chosen by the caller.
     *
     * @throws IllegalStateException when not called on the server thread
     */
    public static long recordSale(ItemStack stack, int basePricePerPiece) {
        MarketManager market = MarketManager.get();
        if (!market.isOnServerThread()) {
            throw new IllegalStateException("recordSale must be called on the server thread while a world is running");
        }
        return basePricePerPiece <= 0 ? 0 : market.sell(stack, basePricePerPiece);
    }
}

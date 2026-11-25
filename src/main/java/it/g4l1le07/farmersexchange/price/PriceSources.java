package it.g4l1le07.farmersexchange.price;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.aging.AgePricing;
import it.g4l1le07.farmersexchange.season.SeasonPricing;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;

/** The price sources available in this installation. Empty when no selling mod is present. */
public final class PriceSources {
    private static final List<PriceSource> SOURCES = new CopyOnWriteArrayList<>();
    private static final Set<Object> FAILED = ConcurrentHashMap.newKeySet();
    private static volatile Supplier<List<CurrencyUnit>> coins = List::of;

    private PriceSources() {
    }

    public static void register(PriceSource source) {
        SOURCES.add(source);
    }

    /**
     * Tells which coins the selling mod pays in, smallest first. Prices are shown in them, and
     * the market of Farming for Blockheads takes them by value.
     */
    public static void setCoins(Supplier<List<CurrencyUnit>> supplier) {
        coins = supplier;
    }

    /**
     * Base price of a single piece: the value from the first source that buys it, for the season
     * now (see {@link SeasonPricing}) and the age of the stack (see {@link AgePricing}); 0 if
     * nobody buys it.
     */
    public static int basePrice(ItemStack stack) {
        return AgePricing.apply(stack, AgePricing.currentLevel(), seasonalPrice(stack));
    }

    /** Value of a single piece for the season now, before age; 0 if nobody buys it. */
    public static int seasonalPrice(ItemStack stack) {
        return SeasonPricing.apply(stack, youngPrice(stack));
    }

    /** Value of a single piece from the first source that buys it, before season and age; 0 if nobody does. */
    public static int youngPrice(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        for (PriceSource source : SOURCES) {
            int price;
            try {
                price = source.basePrice(stack);
            } catch (RuntimeException | LinkageError e) {
                // Sources run code of other mods (and of their add-ons). Prices are asked from
                // commands, scripts and tooltips: a failure there must not crash the game. A
                // LinkageError too: the wine age processor of Selling Bin 1.6 throws
                // NoClassDefFoundError with Vinery 1.5.6, which moved the class it reads.
                if (FAILED.add(source)) {
                    FarmersExchange.LOGGER.error("A price source failed for {}: the item is treated as not sellable."
                            + " Further failures of this source are not logged.", stack.getItem(), e);
                }
                continue;
            }
            if (price > 0) {
                return price;
            }
        }
        return 0;
    }

    /** The smallest coin, or empty when prices can only be shown as plain numbers. */
    public static Optional<CurrencyUnit> currencyUnit() {
        List<CurrencyUnit> all = coins();
        return all.isEmpty() ? Optional.empty() : Optional.of(all.getFirst());
    }

    /** The coins of the selling mod, smallest first; empty when it has none. */
    public static List<CurrencyUnit> coins() {
        Supplier<List<CurrencyUnit>> supplier = coins;
        try {
            return supplier.get();
        } catch (RuntimeException | LinkageError e) {
            if (FAILED.add(supplier)) {
                FarmersExchange.LOGGER.error("Could not read the currencies of the selling mod: prices are shown as plain numbers."
                        + " Further failures are not logged.", e);
            }
            return List.of();
        }
    }
}

package it.g4l1le07.farmsim.price;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.aging.AgePricing;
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
    private static volatile Supplier<Optional<CurrencyUnit>> unit = Optional::empty;

    private PriceSources() {
    }

    public static void register(PriceSource source) {
        SOURCES.add(source);
    }

    /** Tells how prices are shown: as multiples of the smallest coin of the selling mod. */
    public static void setCurrencyUnit(Supplier<Optional<CurrencyUnit>> supplier) {
        unit = supplier;
    }

    /**
     * Base price of a single piece: the value from the first source that buys it, for the age
     * of the stack (see {@link AgePricing}); 0 if nobody buys it.
     */
    public static int basePrice(ItemStack stack) {
        return AgePricing.apply(stack, AgePricing.currentLevel(), youngPrice(stack));
    }

    /** Value of a single piece from the first source that buys it, before age; 0 if nobody does. */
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
                    FarmSimCore.LOGGER.error("A price source failed for {}: the item is treated as not sellable."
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
        Supplier<Optional<CurrencyUnit>> supplier = unit;
        try {
            return supplier.get();
        } catch (RuntimeException e) {
            if (FAILED.add(supplier)) {
                FarmSimCore.LOGGER.error("Could not read the currencies of the selling mod: prices are shown as plain numbers."
                        + " Further failures are not logged.", e);
            }
            return Optional.empty();
        }
    }
}

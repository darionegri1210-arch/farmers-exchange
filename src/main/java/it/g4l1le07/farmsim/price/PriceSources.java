package it.g4l1le07.farmsim.price;

import it.g4l1le07.farmsim.FarmSimCore;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.item.ItemStack;

/** The price sources available in this installation. Empty when no selling mod is present. */
public final class PriceSources {
    private static final List<PriceSource> SOURCES = new CopyOnWriteArrayList<>();
    private static final Set<PriceSource> FAILED = ConcurrentHashMap.newKeySet();

    private PriceSources() {
    }

    public static void register(PriceSource source) {
        SOURCES.add(source);
    }

    /** Value of a single piece from the first source that buys it, 0 if nobody does. */
    public static int basePrice(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        for (PriceSource source : SOURCES) {
            int price;
            try {
                price = source.basePrice(stack);
            } catch (RuntimeException e) {
                // Sources run code of other mods (and of their add-ons). Prices are asked from
                // commands, scripts and tooltips: a failure there must not crash the game.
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
}

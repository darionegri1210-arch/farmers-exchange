package it.g4l1le07.farmsim.price;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.item.ItemStack;

/** The price sources available in this installation. Empty when no selling mod is present. */
public final class PriceSources {
    private static final List<PriceSource> SOURCES = new CopyOnWriteArrayList<>();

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
            int price = source.basePrice(stack);
            if (price > 0) {
                return price;
            }
        }
        return 0;
    }
}

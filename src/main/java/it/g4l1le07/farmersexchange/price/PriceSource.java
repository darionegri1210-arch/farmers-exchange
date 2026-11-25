package it.g4l1le07.farmersexchange.price;

import net.minecraft.world.item.ItemStack;

/** Something that knows what one piece of an item sells for, before market saturation. */
@FunctionalInterface
public interface PriceSource {
    /** Value of a single piece of the stack, 0 if this source does not buy it. */
    int basePrice(ItemStack stack);
}

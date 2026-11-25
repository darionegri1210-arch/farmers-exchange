package it.g4l1le07.farmersexchange.aging;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A mod that knows how old an item is. Named in the {@code source} field of the aging data map. */
public interface AgeSource {
    /** Whole years of the stack, {@link AgeCurve#UNKNOWN} when it has no age or it cannot be read. */
    int years(ItemStack stack, Level level);

    /** How players make the item age, or null when nothing can be said. */
    @Nullable
    AgingHint hint();
}

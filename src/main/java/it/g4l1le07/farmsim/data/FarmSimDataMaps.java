package it.g4l1le07.farmsim.data;

import com.mojang.datafixers.util.Either;
import it.g4l1le07.farmsim.FarmSimCore;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.datamaps.AdvancedDataMapType;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * Data maps of the mod. Files live in {@code data/farmsim_core/data_maps/item/<name>.json} of
 * any data pack; keys are items or item tags ({@code #namespace:tag}).
 */
public final class FarmSimDataMaps {
    /**
     * Saturation parameters per item. Server-side only: clients receive ready-made multipliers.
     *
     * <p>NeoForge applies entries in order and lets the last one win. That would make the
     * result depend on where a tag sits in the file, so here an entry written for an item always
     * beats an entry that reaches the item through a tag. Between two entries of the same kind
     * the last one still wins.
     */
    public static final DataMapType<Item, SaturationEntry> SATURATION = AdvancedDataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(FarmSimCore.MOD_ID, "saturation"), Registries.ITEM, SaturationEntry.CODEC)
            .merger(FarmSimDataMaps::preferItemOverTag)
            .build();

    private FarmSimDataMaps() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(SATURATION);
    }

    private static SaturationEntry preferItemOverTag(
            Registry<Item> registry,
            Either<TagKey<Item>, ResourceKey<Item>> firstSource, SaturationEntry first,
            Either<TagKey<Item>, ResourceKey<Item>> secondSource, SaturationEntry second) {
        if (secondSource.right().isPresent()) {
            return second.asPinned();
        }
        // The loader forgets where a merged value came from, so the entry remembers it itself.
        boolean firstFromItem = first.pinned() || firstSource.right().isPresent();
        return firstFromItem ? first.asPinned() : second;
    }
}

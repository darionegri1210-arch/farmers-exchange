package it.g4l1le07.farmsim.data;

import com.mojang.datafixers.util.Either;
import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.api.FarmSeason;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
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
 *
 * <p>Both maps are sent to clients that have the mod (not required to join): tooltips work out
 * prices and seasons on the client.
 */
public final class FarmSimDataMaps {
    /**
     * Saturation parameters per item.
     *
     * <p>When several entries reach the same item (its own key and one or more tags, possibly in
     * several data packs) they are layered field by field. A field written for the item beats the
     * same field reached through a tag, wherever the two sit in the files; between entries of the
     * same kind the later one wins. Fields nobody gives come from the server config. So
     * {@code "#c:crops": {"min": 0.4}} plus {@code "minecraft:wheat": {"threshold": 384}} gives
     * wheat a threshold of 384 and a minimum of 0.4.
     */
    public static final DataMapType<Item, SaturationEntry> SATURATION = AdvancedDataMapType
            .builder(id("saturation"), Registries.ITEM, SaturationEntry.CODEC)
            .synced(SaturationEntry.CODEC, false)
            .merger(FarmSimDataMaps::layer)
            .build();

    /**
     * Seasons in which each product grows, for the "in season / out of season" of tooltips and
     * commands. When several entries reach the same item the later one wins (NeoForge default).
     */
    public static final DataMapType<Item, SeasonsEntry> SEASONS = DataMapType
            .builder(id("seasons"), Registries.ITEM, SeasonsEntry.CODEC)
            .synced(SeasonsEntry.CODEC, false)
            .build();

    private FarmSimDataMaps() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(SATURATION);
        event.register(SEASONS);
    }

    /** Seasons in which the item grows, in calendar order; empty when no data pack says. */
    public static List<FarmSeason> seasonsOf(Item item) {
        SeasonsEntry entry = BuiltInRegistries.ITEM.wrapAsHolder(item).getData(SEASONS);
        return entry == null ? List.of() : entry.seasons();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(FarmSimCore.MOD_ID, path);
    }

    private static SaturationEntry layer(
            Registry<Item> registry,
            Either<TagKey<Item>, ResourceKey<Item>> firstSource, SaturationEntry first,
            Either<TagKey<Item>, ResourceKey<Item>> secondSource, SaturationEntry second) {
        // The loader keeps only the source of the latest entry, so a merged value remembers by
        // itself whether an entry written for the item went into it.
        boolean firstFromItem = first.pinned() || firstSource.right().isPresent();
        boolean secondFromItem = secondSource.right().isPresent();
        SaturationEntry merged = firstFromItem && !secondFromItem ? first.over(second) : second.over(first);
        return firstFromItem || secondFromItem ? merged.asPinned() : merged;
    }
}

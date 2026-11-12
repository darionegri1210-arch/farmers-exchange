package it.g4l1le07.farmsim.season;

import it.g4l1le07.farmsim.api.FarmSubSeason;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;

/** The only class that touches Serene Seasons. Everything else goes through {@link SeasonTracker}. */
final class SereneSeasonsBridge {
    private static final FarmSubSeason[] BY_SERENE_ORDINAL = buildTable();
    private static final List<String> SEASON_NAMES = List.of("spring", "summer", "autumn", "winter");
    // Tags by name: they are part of Serene Seasons' data, not of its internal classes.
    private static final List<TagKey<Item>> CROP_ITEM_TAGS = SEASON_NAMES.stream()
            .map(season -> TagKey.create(Registries.ITEM, cropTag(season))).toList();
    private static final List<TagKey<Block>> CROP_BLOCK_TAGS = SEASON_NAMES.stream()
            .map(season -> TagKey.create(Registries.BLOCK, cropTag(season))).toList();

    private SereneSeasonsBridge() {
    }

    /** Works on both sides: Serene Seasons keeps the client in sync by itself. */
    static SeasonSnapshot read(Level level) {
        ISeasonState state = SeasonHelper.getSeasonState(level);
        return new SeasonSnapshot(
                BY_SERENE_ORDINAL[state.getSubSeason().ordinal()],
                state.getSeasonCycleTicks(),
                state.getDayDuration(),
                state.getSubSeasonDuration());
    }

    /**
     * True when Serene Seasons lists the fertile seasons of the item in its own tooltip. Same
     * rule as its {@code ModFertility}: the item is in one of its crop item tags, or a block with
     * the same id is in one of its crop block tags (the wheat item and the wheat crop, say).
     */
    static boolean listsFertileSeasons(Item item) {
        Holder<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(item);
        if (CROP_ITEM_TAGS.stream().anyMatch(holder::is)) {
            return true;
        }
        ResourceKey<Block> sameId = ResourceKey.create(Registries.BLOCK, BuiltInRegistries.ITEM.getKey(item));
        Optional<Holder.Reference<Block>> block = BuiltInRegistries.BLOCK.getHolder(sameId);
        return block.isPresent() && CROP_BLOCK_TAGS.stream().anyMatch(block.get()::is);
    }

    private static ResourceLocation cropTag(String season) {
        return ResourceLocation.fromNamespaceAndPath("sereneseasons", season + "_crops");
    }

    // Matched by name, so a reordering on their side cannot shift our seasons.
    private static FarmSubSeason[] buildTable() {
        Season.SubSeason[] theirs = Season.SubSeason.values();
        FarmSubSeason[] table = new FarmSubSeason[theirs.length];
        for (Season.SubSeason subSeason : theirs) {
            table[subSeason.ordinal()] = FarmSubSeason.valueOf(subSeason.name());
        }
        return table;
    }
}

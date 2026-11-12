package it.g4l1le07.farmsim.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.g4l1le07.farmsim.api.FarmSeason;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * One entry of the {@code farmsim_core:seasons} item data map: the seasons in which a product
 * grows. Synced to clients, so that tooltips can say whether a product is in season.
 *
 * <pre>{@code
 * "minecraft:wheat": { "seasons": ["summer", "autumn"] }
 * }</pre>
 *
 * Season names are read in any case ({@code "SUMMER"} works too) and written in lower case.
 *
 * @param seasons at least one season, in calendar order, no repetitions
 */
public record SeasonsEntry(List<FarmSeason> seasons) {
    /** One season by name. */
    public static final Codec<FarmSeason> SEASON = Codec.STRING.comapFlatMap(
            name -> FarmSeason.byName(name)
                    .map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown season '" + name + "': expected spring, summer, autumn or winter")),
            FarmSeason::serializedName);

    private static final Codec<List<FarmSeason>> SEASONS = SEASON.listOf().validate(list ->
            list.isEmpty()
                    ? DataResult.error(() -> "seasons must name at least one season")
                    : DataResult.success(list));

    public static final Codec<SeasonsEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SEASONS.fieldOf("seasons").forGetter(SeasonsEntry::seasons)
    ).apply(instance, SeasonsEntry::new));

    public SeasonsEntry {
        Set<FarmSeason> unique = EnumSet.noneOf(FarmSeason.class);
        unique.addAll(seasons);
        seasons = List.copyOf(unique);
    }
}

package it.g4l1le07.farmersexchange.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * One entry of the {@code farmers_exchange:seasons} item data map: the seasons in which a product
 * grows, and how much more it sells for out of them. Synced to clients, so that tooltips can say
 * whether a product is in season and show the same price as the server.
 *
 * <pre>{@code
 * "minecraft:wheat": { "seasons": ["summer", "autumn"], "out_of_season_multiplier": 2 }
 * }</pre>
 *
 * Season names are read in any case ({@code "SUMMER"} works too) and written in lower case.
 *
 * @param seasons               at least one season, in calendar order, no repetitions
 * @param outOfSeasonMultiplier price multiplier out of season; empty for the one of the server config
 */
public record SeasonsEntry(List<FarmSeason> seasons, Optional<Double> outOfSeasonMultiplier) {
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

    private static final Codec<Double> MULTIPLIER = Codec.DOUBLE.validate(multiplier ->
            multiplier > 0 && multiplier <= 100
                    ? DataResult.success(multiplier)
                    : DataResult.error(() -> "out_of_season_multiplier must be above 0 and at most 100, got " + multiplier));

    public static final Codec<SeasonsEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SEASONS.fieldOf("seasons").forGetter(SeasonsEntry::seasons),
            MULTIPLIER.optionalFieldOf("out_of_season_multiplier").forGetter(SeasonsEntry::outOfSeasonMultiplier)
    ).apply(instance, SeasonsEntry::new));

    /** An entry that takes the multiplier of the server config. */
    public SeasonsEntry(List<FarmSeason> seasons) {
        this(seasons, Optional.empty());
    }

    public SeasonsEntry {
        Set<FarmSeason> unique = EnumSet.noneOf(FarmSeason.class);
        unique.addAll(seasons);
        seasons = List.copyOf(unique);
    }
}

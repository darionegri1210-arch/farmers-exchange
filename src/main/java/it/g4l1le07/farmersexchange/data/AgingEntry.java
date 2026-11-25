package it.g4l1le07.farmersexchange.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * One entry of the {@code farmers_exchange:aging} item data map: how the base price of an item
 * changes with its age. Synced to clients, so that tooltips show the price for the age.
 *
 * <pre>{@code
 * "#vinery:red_wine": { "source": "vinery", "multipliers": [1.0, 1.6667, 1.8333, 2.0, 2.1667, 2.3333] }
 * }</pre>
 *
 * @param source      the mod that knows the age of the item; {@value #VINERY} is the only one
 *                    supported for now, and the default
 * @param multipliers multiplier of the base price at 0, 1, 2... whole years; the last one holds
 *                    for every later year. From 1 to {@value #MAX_YEARS} values, each above 0
 */
public record AgingEntry(String source, List<Double> multipliers) {
    public static final String VINERY = "vinery";
    public static final int MAX_YEARS = 100;
    private static final double MAX_MULTIPLIER = 1000;

    private static final Codec<Double> MULTIPLIER = Codec.DOUBLE.validate(value ->
            value > 0 && value <= MAX_MULTIPLIER
                    ? DataResult.success(value)
                    : DataResult.error(() -> "an aging multiplier must be above 0 and at most " + MAX_MULTIPLIER + ", got " + value));

    private static final Codec<List<Double>> MULTIPLIERS = MULTIPLIER.listOf().validate(list ->
            list.isEmpty() || list.size() > MAX_YEARS
                    ? DataResult.error(() -> "multipliers must hold from 1 to " + MAX_YEARS + " values, got " + list.size())
                    : DataResult.success(list));

    public static final Codec<AgingEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("source", VINERY).forGetter(AgingEntry::source),
            MULTIPLIERS.fieldOf("multipliers").forGetter(AgingEntry::multipliers)
    ).apply(instance, AgingEntry::new));

    public AgingEntry {
        multipliers = List.copyOf(multipliers);
    }
}

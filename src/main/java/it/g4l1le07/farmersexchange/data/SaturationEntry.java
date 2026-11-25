package it.g4l1le07.farmersexchange.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/**
 * One entry of the {@code farmers_exchange:saturation} item data map. Every field is optional: what
 * is missing comes from the server config.
 *
 * <pre>{@code
 * "minecraft:wheat": { "threshold": 384, "min": 0.5, "recovery_per_day": 0.25, "group": "grain", "group_name": "Grain" }
 * }</pre>
 *
 * @param threshold      pieces sold at which the price has lost half of what it can lose
 * @param min            lowest price multiplier, 0..1
 * @param recoveryPerDay share of the sold volume that disappears every in-game day, 0..1
 * @param group          products with the same group share one market
 * @param groupName      how players read the group ("Wool"): plain text or a text component.
 *                       One entry of the group is enough
 * @param pinned         internal, never read from or written to JSON: an entry written for the
 *                       item went into this value, so tag entries may only fill its gaps
 *                       (see FarmersExchangeDataMaps)
 */
public record SaturationEntry(
        Optional<Double> threshold,
        Optional<Double> min,
        Optional<Double> recoveryPerDay,
        Optional<String> group,
        Optional<Component> groupName,
        boolean pinned) {
    private static final Pattern GROUP_ID = Pattern.compile("[a-z0-9_./-]+");

    private static final Codec<Double> THRESHOLD = Codec.DOUBLE.validate(value ->
            value > 0 && Double.isFinite(value)
                    ? DataResult.success(value)
                    : DataResult.error(() -> "threshold must be a positive number, got " + value));
    private static final Codec<Double> SHARE = Codec.doubleRange(0, 1);
    private static final Codec<String> GROUP = Codec.STRING.validate(value ->
            GROUP_ID.matcher(value).matches()
                    ? DataResult.success(value)
                    : DataResult.error(() -> "group may only contain a-z, 0-9, '_', '.', '/' and '-', got '" + value + "'"));

    public static final Codec<SaturationEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            THRESHOLD.optionalFieldOf("threshold").forGetter(SaturationEntry::threshold),
            SHARE.optionalFieldOf("min").forGetter(SaturationEntry::min),
            SHARE.optionalFieldOf("recovery_per_day").forGetter(SaturationEntry::recoveryPerDay),
            GROUP.optionalFieldOf("group").forGetter(SaturationEntry::group),
            ComponentSerialization.CODEC.optionalFieldOf("group_name").forGetter(SaturationEntry::groupName)
    ).apply(instance, SaturationEntry::new));

    public SaturationEntry(Optional<Double> threshold, Optional<Double> min, Optional<Double> recoveryPerDay,
                           Optional<String> group, Optional<Component> groupName) {
        this(threshold, min, recoveryPerDay, group, groupName, false);
    }

    SaturationEntry asPinned() {
        return pinned ? this : new SaturationEntry(threshold, min, recoveryPerDay, group, groupName, true);
    }

    /** This entry, with the fields it leaves out taken from {@code below}. */
    SaturationEntry over(SaturationEntry below) {
        return new SaturationEntry(
                threshold.or(below::threshold),
                min.or(below::min),
                recoveryPerDay.or(below::recoveryPerDay),
                group.or(below::group),
                groupName.or(below::groupName),
                pinned);
    }
}

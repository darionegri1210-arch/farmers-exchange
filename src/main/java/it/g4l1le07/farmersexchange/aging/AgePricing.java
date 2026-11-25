package it.g4l1le07.farmersexchange.aging;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.data.AgingEntry;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.util.ClientLevelAccess;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The price of an item for its age. The {@code farmers_exchange:aging} data map says which items age
 * and how their base price grows; an {@link AgeSource} registered by a compatibility class (Vinery)
 * says how old a stack is. Age multiplies the base price before market saturation.
 *
 * <p>Whatever cannot be known (no entry, no source for it, a stack without age, no level) leaves
 * the base price as it is.
 */
public final class AgePricing {
    private static final Map<String, AgeSource> SOURCES = new ConcurrentHashMap<>();
    private static volatile String lastDataReport = "";

    private AgePricing() {
    }

    /** Called by the compatibility class of a mod that knows ages, when it can read them. */
    public static void register(String sourceId, AgeSource source) {
        SOURCES.put(sourceId, source);
    }

    /**
     * The level whose clock decides ages: the overworld on the server thread, the level of the
     * local player elsewhere; null in menus and on a dedicated server outside its thread.
     */
    @Nullable
    public static Level currentLevel() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) {
            return server.overworld();
        }
        return ClientLevelAccess.get();
    }

    /** Whole years of the stack, {@link AgeCurve#UNKNOWN} when its age does not matter or cannot be read. */
    public static int years(ItemStack stack, @Nullable Level level) {
        AgingEntry entry = stack.isEmpty() ? null : FarmersExchangeDataMaps.agingOf(stack.getItem());
        return entry == null ? AgeCurve.UNKNOWN : years(entry, stack, level);
    }

    /** Multiplier of the base price for the age of the stack: 1 when its age does not matter or cannot be read. */
    public static double multiplier(ItemStack stack, @Nullable Level level) {
        AgingEntry entry = stack.isEmpty() ? null : FarmersExchangeDataMaps.agingOf(stack.getItem());
        return entry == null ? 1 : AgeCurve.multiplier(entry.multipliers(), years(entry, stack, level));
    }

    /** The base price of one piece for the age of the stack. */
    public static int apply(ItemStack stack, @Nullable Level level, int youngPrice) {
        if (youngPrice <= 0) {
            return youngPrice;
        }
        return AgeCurve.apply(youngPrice, multiplier(stack, level));
    }

    /**
     * What a tooltip shows about the age of the stack, or null when its age does not matter or
     * cannot be read.
     *
     * @param youngPrice base price of one piece at year 0
     */
    @Nullable
    public static AgeInfo info(ItemStack stack, @Nullable Level level, int youngPrice) {
        AgingEntry entry = stack.isEmpty() ? null : FarmersExchangeDataMaps.agingOf(stack.getItem());
        if (entry == null) {
            return null;
        }
        int years = years(entry, stack, level);
        if (years < 0) {
            return null;
        }
        int next = AgeCurve.atPeak(entry.multipliers(), years)
                ? -1
                : AgeCurve.apply(youngPrice, AgeCurve.multiplier(entry.multipliers(), years + 1));
        AgeSource source = SOURCES.get(entry.source());
        return new AgeInfo(years, youngPrice, next, source == null ? null : source.hint());
    }

    private static int years(AgingEntry entry, ItemStack stack, @Nullable Level level) {
        AgeSource source = SOURCES.get(entry.source());
        if (source == null || level == null) {
            return AgeCurve.UNKNOWN;
        }
        return source.years(stack, level);
    }

    /** Aging entries whose age source is missing or could not be read: count by source, sorted. */
    public static Map<String, Integer> unusableEntries() {
        Map<String, Integer> missing = new TreeMap<>();
        for (Map.Entry<ResourceKey<Item>, AgingEntry> entry : FarmersExchangeDataMaps.agingEntries().entrySet()) {
            String source = entry.getValue().source();
            if (!SOURCES.containsKey(source)) {
                missing.merge(source, 1, Integer::sum);
            }
        }
        return missing;
    }

    /**
     * Server side, after the data loads: says once which aging entries cannot work because the
     * mod that knows the age is missing (or could not be read). Nothing when everything is fine;
     * the same message is not repeated at every reload.
     */
    public static void reportUnusableEntries() {
        Map<String, Integer> missing = unusableEntries();
        String report = missing.toString();
        if (Objects.equals(report, lastDataReport)) {
            return;
        }
        lastDataReport = report;
        missing.forEach((source, count) -> FarmersExchange.LOGGER.warn(
                "Data map farmers_exchange:aging: {} item(s) take their age from '{}', which is not installed or could not be read."
                        + " They sell at their base price.", count, source));
    }
}

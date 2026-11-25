package it.g4l1le07.farmersexchange.market;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.data.SaturationEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Which market an item sells on and how that market behaves: the saturation data map and the
 * config, resolved once and cached. Not thread-safe: the server's market and the client's view
 * each own an instance.
 *
 * <p>An item is a market of its own unless its data map entry names a {@code group}: then every
 * item of the group shares one market, with the parameters of the first item of the group in
 * registry-name order, and the first {@code group_name} found in that order.
 */
public final class MarketDirectory {
    /** Marks the key of a group; the character cannot appear in an item id. */
    private static final String GROUP_PREFIX = "@";

    /**
     * @param key       how the market is called in the saved data: an item id or {@code @group}
     * @param params    how it reacts to sales, with the config defaults and the global floor applied
     * @param items     the items that sell on it; empty for a market whose items no longer exist
     * @param groupName the name a data pack gave the group, if any
     */
    public record Market(String key, SaturationParams params, List<Item> items, Optional<Component> groupName) {
        public boolean isGroup() {
            return key.startsWith(GROUP_PREFIX);
        }

        /** Name of the group without the prefix, or the item id for a single item. */
        public String name() {
            return isGroup() ? key.substring(GROUP_PREFIX.length()) : key;
        }
    }

    private final Map<Item, Market> byItem = new IdentityHashMap<>();
    private final Map<String, Market> byKey = new HashMap<>();
    private final boolean reportProblems;
    private boolean built;

    /** The server's directory: problems in the data are written to the log. */
    public MarketDirectory() {
        this(true);
    }

    /** @param reportProblems false for a second copy (the client's), so that warnings are not repeated */
    public MarketDirectory(boolean reportProblems) {
        this.reportProblems = reportProblems;
    }

    /** Forget everything; the next lookup reads the data map and the config again. */
    public void invalidate() {
        built = false;
    }

    /** The market an item sells on. */
    public Market of(Item item) {
        ensureBuilt();
        Market market = byItem.get(item);
        if (market == null) {
            String key = BuiltInRegistries.ITEM.getKey(item).toString();
            market = new Market(key, resolve(item), List.of(item), Optional.empty());
            byItem.put(item, market);
            byKey.put(key, market);
        }
        return market;
    }

    /**
     * The market behind a saved key. A key nobody sells on any more (item removed, group
     * dissolved) gets the default parameters, so that it still recovers and disappears.
     */
    public Market ofKey(String key) {
        ensureBuilt();
        Market market = byKey.get(key);
        if (market != null) {
            return market;
        }
        if (!key.startsWith(GROUP_PREFIX)) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                Market own = of(BuiltInRegistries.ITEM.get(id));
                if (own.key().equals(key)) {
                    return own;
                }
            }
        }
        market = new Market(key, FarmersExchangeConfig.defaultParams(), List.of(), Optional.empty());
        byKey.put(key, market);
        return market;
    }

    private void ensureBuilt() {
        if (built) {
            return;
        }
        byItem.clear();
        byKey.clear();

        Map<String, List<Item>> groups = new TreeMap<>();
        for (Map.Entry<ResourceKey<Item>, SaturationEntry> entry : BuiltInRegistries.ITEM.getDataMap(FarmersExchangeDataMaps.SATURATION).entrySet()) {
            entry.getValue().group().ifPresent(group ->
                    groups.computeIfAbsent(group, name -> new ArrayList<>()).add(BuiltInRegistries.ITEM.get(entry.getKey())));
        }
        groups.forEach((group, items) -> {
            items.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
            SaturationParams params = resolve(items.getFirst());
            for (Item item : items) {
                if (reportProblems && !resolve(item).equals(params)) {
                    FarmersExchange.LOGGER.warn("Saturation group '{}': {} has different parameters than {}; the group uses those of {}",
                            group, BuiltInRegistries.ITEM.getKey(item), BuiltInRegistries.ITEM.getKey(items.getFirst()),
                            BuiltInRegistries.ITEM.getKey(items.getFirst()));
                }
            }
            Market market = new Market(GROUP_PREFIX + group, params, List.copyOf(items), groupName(group, items));
            byKey.put(market.key(), market);
            items.forEach(item -> byItem.put(item, market));
        });
        built = true;
    }

    /** The first name given to the group, in registry-name order; a different second one is reported. */
    private Optional<Component> groupName(String group, List<Item> items) {
        Optional<Component> name = Optional.empty();
        for (Item item : items) {
            SaturationEntry entry = BuiltInRegistries.ITEM.wrapAsHolder(item).getData(FarmersExchangeDataMaps.SATURATION);
            if (entry == null || entry.groupName().isEmpty()) {
                continue;
            }
            if (name.isEmpty()) {
                name = entry.groupName();
            } else if (reportProblems && !name.get().equals(entry.groupName().get())) {
                FarmersExchange.LOGGER.warn("Saturation group '{}': {} names it '{}', the group keeps '{}'",
                        group, BuiltInRegistries.ITEM.getKey(item), entry.groupName().get().getString(), name.get().getString());
            }
        }
        return name;
    }

    /** Data map entry of the item, completed with the config defaults and the global floor. */
    private static SaturationParams resolve(Item item) {
        SaturationEntry entry = BuiltInRegistries.ITEM.wrapAsHolder(item).getData(FarmersExchangeDataMaps.SATURATION);
        double threshold = FarmersExchangeConfig.defaultThreshold();
        double min = FarmersExchangeConfig.defaultMin();
        double recovery = FarmersExchangeConfig.defaultRecoveryPerDay();
        if (entry != null) {
            threshold = entry.threshold().orElse(threshold);
            min = entry.min().orElse(min);
            recovery = entry.recoveryPerDay().orElse(recovery);
        }
        return new SaturationParams(threshold, Math.max(min, FarmersExchangeConfig.globalMinMultiplier()), recovery);
    }
}

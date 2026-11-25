package it.g4l1le07.farmersexchange.data;

import com.mojang.datafixers.util.Either;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import java.util.List;
import java.util.Map;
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
import org.jetbrains.annotations.Nullable;

/**
 * Data maps of the mod. Files live in {@code data/farmers_exchange/data_maps/item/<name>.json} of
 * any data pack; keys are items or item tags ({@code #namespace:tag}).
 *
 * <p>All maps are sent to clients that have the mod (not required to join): tooltips work out
 * prices, ages and seasons on the client, and the market shows which offers are locked.
 */
public final class FarmersExchangeDataMaps {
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
            .merger(FarmersExchangeDataMaps::layer)
            .build();

    /**
     * Seasons in which each product grows, for the "in season / out of season" of tooltips and
     * commands, and the price multiplier out of season. When several entries reach the same item
     * the later one wins (NeoForge default).
     */
    public static final DataMapType<Item, SeasonsEntry> SEASONS = DataMapType
            .builder(id("seasons"), Registries.ITEM, SeasonsEntry.CODEC)
            .synced(SeasonsEntry.CODEC, false)
            .build();

    /**
     * License needed to buy each item on the Farming for Blockheads market. The license follows
     * the item, whichever offer sells it. When several entries reach the same item the later one
     * wins (NeoForge default).
     */
    public static final DataMapType<Item, MarketLicense> MARKET_LICENSE = DataMapType
            .builder(id("market_license"), Registries.ITEM, MarketLicense.CODEC)
            .synced(MarketLicense.CODEC, false)
            .build();

    /**
     * Items that are licenses: the stage each one gives, and the one it needs first. Synced, so
     * that the market can show "Already owned" on the client too.
     */
    public static final DataMapType<Item, LicenseGrant> LICENSE_GRANT = DataMapType
            .builder(id("license_grant"), Registries.ITEM, LicenseGrant.CODEC)
            .synced(LicenseGrant.CODEC, false)
            .build();

    /**
     * How the base price of each item changes with its age (wine of Vinery). When several entries
     * reach the same item the later one wins (NeoForge default).
     */
    public static final DataMapType<Item, AgingEntry> AGING = DataMapType
            .builder(id("aging"), Registries.ITEM, AgingEntry.CODEC)
            .synced(AgingEntry.CODEC, false)
            .build();

    private FarmersExchangeDataMaps() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(SATURATION);
        event.register(SEASONS);
        event.register(MARKET_LICENSE);
        event.register(LICENSE_GRANT);
        event.register(AGING);
    }

    /** How the item's price changes with age, or null when its age does not matter. */
    @Nullable
    public static AgingEntry agingOf(Item item) {
        return BuiltInRegistries.ITEM.wrapAsHolder(item).getData(AGING);
    }

    /** Every aging entry, by item. */
    public static Map<ResourceKey<Item>, AgingEntry> agingEntries() {
        return BuiltInRegistries.ITEM.getDataMap(AGING);
    }

    /** License needed to buy the item on the market, or null when anyone may buy it. */
    @Nullable
    public static MarketLicense licenseOf(Item item) {
        return BuiltInRegistries.ITEM.wrapAsHolder(item).getData(MARKET_LICENSE);
    }

    /** The license the item is, or null. */
    @Nullable
    public static LicenseGrant grantOf(Item item) {
        return BuiltInRegistries.ITEM.wrapAsHolder(item).getData(LICENSE_GRANT);
    }

    /** Every license item, by item. */
    public static Map<ResourceKey<Item>, LicenseGrant> licenseGrants() {
        return BuiltInRegistries.ITEM.getDataMap(LICENSE_GRANT);
    }

    /** Every license entry, by item. */
    public static Map<ResourceKey<Item>, MarketLicense> licenses() {
        return BuiltInRegistries.ITEM.getDataMap(MARKET_LICENSE);
    }

    /** Seasons in which the item grows, in calendar order; empty when no data pack says. */
    public static List<FarmSeason> seasonsOf(Item item) {
        SeasonsEntry entry = seasonsEntryOf(item);
        return entry == null ? List.of() : entry.seasons();
    }

    /** The seasons entry of the item, null when no data pack has one. */
    @Nullable
    public static SeasonsEntry seasonsEntryOf(Item item) {
        return BuiltInRegistries.ITEM.wrapAsHolder(item).getData(SEASONS);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(FarmersExchange.MOD_ID, path);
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

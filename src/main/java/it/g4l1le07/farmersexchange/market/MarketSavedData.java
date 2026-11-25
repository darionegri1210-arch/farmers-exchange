package it.g4l1le07.farmersexchange.market;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The market of a world on disk: {@code data/farmers_exchange_market.dat} of the overworld. One
 * market for the whole world, shared by every player and every dimension.
 */
public final class MarketSavedData extends SavedData {
    private static final String NAME = "farmers_exchange_market";
    private static final int VERSION = 1;
    private static final long UNKNOWN = -1;

    final MarketState state = new MarketState();
    /** Overworld day time at the last tick, to measure how much in-game time passes. */
    long lastDayTime = UNKNOWN;
    /** Day-time ticks that passed since the last recovery step. */
    long pendingTicks;

    /** The sold volumes. Server thread only. */
    public MarketState state() {
        return state;
    }

    public static MarketSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(MarketSavedData::new, MarketSavedData::load), NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("version", VERSION);
        tag.putLong("last_day_time", lastDayTime);
        tag.putLong("pending_ticks", pendingTicks);
        ListTag markets = new ListTag();
        state.forEach((key, volume, carry) -> {
            CompoundTag market = new CompoundTag();
            market.putString("key", key);
            market.putDouble("volume", volume);
            market.putDouble("carry", carry);
            markets.add(market);
        });
        tag.put("markets", markets);
        return tag;
    }

    public static MarketSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        MarketSavedData data = new MarketSavedData();
        data.lastDayTime = tag.contains("last_day_time", Tag.TAG_LONG) ? tag.getLong("last_day_time") : UNKNOWN;
        data.pendingTicks = Math.max(0, tag.getLong("pending_ticks"));
        ListTag markets = tag.getList("markets", Tag.TAG_COMPOUND);
        for (int i = 0; i < markets.size(); i++) {
            CompoundTag market = markets.getCompound(i);
            String key = market.getString("key");
            if (!key.isEmpty()) {
                data.state.restore(key, market.getDouble("volume"), market.getDouble("carry"));
            }
        }
        return data;
    }
}

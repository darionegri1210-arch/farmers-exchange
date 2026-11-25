package it.g4l1le07.farmersexchange.market;

import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.market.MarketDirectory.Market;
import it.g4l1le07.farmersexchange.network.MarketSyncPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The market of the running server: sells, quotes, lets time pass and keeps clients informed.
 *
 * <p>Everything here runs on the server thread, except the two flags that other threads may
 * set. Cost: every tick one day-time comparison; every sold piece one map lookup; every
 * recovery step (default once per 1000 ticks) one pass over the markets that were sold to.
 */
public final class MarketManager {
    /** A market counts as "almost recovered" from this multiplier up. */
    public static final double ALMOST_FULL = SaturationModel.ALMOST_FULL;

    private static final MarketManager INSTANCE = new MarketManager();
    private static final double TICKS_PER_DAY = 24000;

    /**
     * A market as shown by commands.
     *
     * @param daysToAlmostFull in-game days until {@link #ALMOST_FULL}, infinite if never
     * @param daysToFull       in-game days until the full price, infinite if never
     */
    public record MarketView(Market market, double volume, double multiplier, double daysToAlmostFull, double daysToFull) {
    }

    private final MarketDirectory directory = new MarketDirectory();
    private final SyncTracker<Item> sync = new SyncTracker<>();
    @Nullable
    private volatile MinecraftServer server;
    @Nullable
    private MarketSavedData data;
    /** Data map or config changed. Set from any thread, handled on the next server tick. */
    private volatile boolean rulesChanged;

    private MarketManager() {
    }

    public static MarketManager get() {
        return INSTANCE;
    }

    /** True on the thread of the running server: only there the methods below may be called. */
    public boolean isOnServerThread() {
        MinecraftServer current = server;
        return current != null && current.isSameThread();
    }

    // ------------------------------------------------------------------ operations

    /**
     * Sells one piece of the stack: returns what it pays and records the sale. With saturation
     * off, or before a world is running, the piece pays its base price and nothing is recorded.
     */
    public int sellPiece(ItemStack stack, int basePrice) {
        MarketSavedData current = data;
        if (current == null || basePrice <= 0 || stack.isEmpty() || !FarmersExchangeConfig.saturationEnabled()) {
            return basePrice;
        }
        Market market = directory.of(stack.getItem());
        if (market.params().exempt()) {
            return basePrice;
        }
        int paid = current.state.sellPiece(market.key(), basePrice, market.params());
        current.setDirty();
        touch(market);
        return paid;
    }

    /** Sells every piece of the stack, one by one. Returns the total paid. */
    public long sell(ItemStack stack, int basePrice) {
        if (stack.isEmpty() || basePrice <= 0) {
            return 0;
        }
        MarketSavedData current = data;
        if (current == null || !FarmersExchangeConfig.saturationEnabled()) {
            return (long) basePrice * stack.getCount();
        }
        Market market = directory.of(stack.getItem());
        if (market.params().exempt()) {
            return (long) basePrice * stack.getCount();
        }
        long paid = current.state.sell(market.key(), basePrice, stack.getCount(), market.params());
        current.setDirty();
        touch(market);
        return paid;
    }

    /** What the whole stack would pay if sold now, piece by piece. Records nothing. */
    public long quote(ItemStack stack, int basePrice) {
        if (stack.isEmpty() || basePrice <= 0) {
            return 0;
        }
        MarketSavedData current = data;
        if (current == null || !FarmersExchangeConfig.saturationEnabled()) {
            return (long) basePrice * stack.getCount();
        }
        Market market = directory.of(stack.getItem());
        return current.state.quote(market.key(), basePrice, stack.getCount(), market.params());
    }

    /** Share of the base price the next piece of the item would get. */
    public double multiplier(Item item) {
        MarketSavedData current = data;
        if (current == null || !FarmersExchangeConfig.saturationEnabled()) {
            return 1;
        }
        Market market = directory.of(item);
        return current.state.multiplier(market.key(), market.params());
    }

    /** The market of an item, for display. */
    public MarketView view(Item item) {
        return view(directory.of(item));
    }

    /** Every market that pays visibly less than the full price, the most saturated first. */
    public List<MarketView> saturated() {
        List<MarketView> views = new ArrayList<>();
        MarketSavedData current = data;
        if (current != null && FarmersExchangeConfig.saturationEnabled()) {
            current.state.forEach((key, volume, carry) -> {
                MarketView view = view(directory.ofKey(key));
                if (view.multiplier() < SaturationModel.FULL) {
                    views.add(view);
                }
            });
            views.sort(Comparator.comparingDouble(MarketView::multiplier));
        }
        return views;
    }

    /** Brings the market of an item back to the full price. Returns false if it already was. */
    public boolean reset(Item item) {
        MarketSavedData current = data;
        if (current == null) {
            return false;
        }
        Market market = directory.of(item);
        if (!current.state.reset(market.key())) {
            return false;
        }
        current.setDirty();
        touch(market);
        return true;
    }

    /** Brings every market back to the full price. Returns how many were not. */
    public int resetAll() {
        MarketSavedData current = data;
        if (current == null || current.state.isEmpty()) {
            return 0;
        }
        List<Market> markets = knownMarkets(current);
        int count = current.state.resetAll();
        current.setDirty();
        markets.forEach(this::touch);
        return count;
    }

    /** What a player who joins now would be told. For tests and diagnostics. */
    public Map<Item, Float> syncSnapshot() {
        return sync.snapshot();
    }

    /** Tells the manager that the config changed. Any thread. */
    public void onRulesChanged() {
        rulesChanged = true;
    }

    // ---------------------------------------------------------------------- events

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        MarketSavedData loaded = MarketSavedData.get(event.getServer());
        data = loaded;
        server = event.getServer();
        rulesChanged = false;
        directory.invalidate();
        sync.clear();
        knownMarkets(loaded).forEach(this::touch);
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        server = null;
        data = null;
        directory.invalidate();
        sync.clear();
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MarketSavedData current = data;
        if (current == null) {
            return;
        }
        MinecraftServer running = event.getServer();
        if (rulesChanged) {
            rulesChanged = false;
            directory.invalidate();
            sync.clear();
            knownMarkets(current).forEach(this::touch);
            broadcast(running, new MarketSyncPayload(true, sync.resync()));
        }
        tickClock(running, current);
        Map<Item, Float> changes = sync.poll(running.getTickCount(), FarmersExchangeConfig.syncIntervalTicks());
        if (!changes.isEmpty()) {
            broadcast(running, new MarketSyncPayload(false, changes));
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        // Always sent, even empty: it also clears what the client remembers from another world.
        if (data != null && event.getEntity() instanceof ServerPlayer player) {
            send(player, new MarketSyncPayload(true, sync.snapshot()));
        }
    }

    @SubscribeEvent
    public void onDataMapsUpdated(DataMapsUpdatedEvent event) {
        if (event.getCause() == DataMapsUpdatedEvent.UpdateCause.SERVER_RELOAD && event.getRegistryKey() == Registries.ITEM) {
            rulesChanged = true;
        }
    }

    // -------------------------------------------------------------------- internals

    /**
     * Measures in-game time with the overworld day time, like Serene Seasons does: sleeping
     * through the night counts, a frozen day cycle freezes the market, a jump back counts for
     * nothing. Recovery is applied in steps; the result does not depend on the step size.
     */
    private void tickClock(MinecraftServer running, MarketSavedData current) {
        long dayTime = running.overworld().getDayTime();
        if (current.state.isEmpty()) {
            current.lastDayTime = dayTime;
            current.pendingTicks = 0;
            return;
        }
        if (current.lastDayTime >= 0 && dayTime > current.lastDayTime) {
            current.pendingTicks += dayTime - current.lastDayTime;
        }
        current.lastDayTime = dayTime;
        if (current.pendingTicks < FarmersExchangeConfig.recoveryIntervalTicks()) {
            return;
        }
        double days = current.pendingTicks / TICKS_PER_DAY;
        current.pendingTicks = 0;
        List<Market> before = knownMarkets(current);
        if (current.state.recover(days, key -> directory.ofKey(key).params())) {
            current.setDirty();
            before.forEach(this::touch);
        }
    }

    private List<Market> knownMarkets(MarketSavedData current) {
        List<Market> markets = new ArrayList<>(current.state.size());
        current.state.forEach((key, volume, carry) -> markets.add(directory.ofKey(key)));
        return markets;
    }

    private MarketView view(Market market) {
        MarketSavedData current = data;
        double volume = current != null && FarmersExchangeConfig.saturationEnabled() ? current.state.volume(market.key()) : 0;
        SaturationParams params = market.params();
        return new MarketView(
                market,
                volume,
                SaturationModel.multiplier(volume, params),
                SaturationModel.daysUntil(volume, ALMOST_FULL, params),
                SaturationModel.daysUntil(volume, SaturationModel.FULL, params));
    }

    /** Tells the sync tracker the current multiplier of every item of the market. */
    private void touch(Market market) {
        MarketSavedData current = data;
        double multiplier = current != null && FarmersExchangeConfig.saturationEnabled()
                ? current.state.multiplier(market.key(), market.params())
                : 1;
        for (Item item : market.items()) {
            sync.update(item, multiplier);
        }
    }

    private static void broadcast(MinecraftServer running, MarketSyncPayload payload) {
        for (ServerPlayer player : running.getPlayerList().getPlayers()) {
            send(player, payload);
        }
    }

    private static void send(ServerPlayer player, MarketSyncPayload payload) {
        // Clients without the mod simply do not get price updates.
        if (player.connection.hasChannel(MarketSyncPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }
}

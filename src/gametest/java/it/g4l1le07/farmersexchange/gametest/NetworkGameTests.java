package it.g4l1le07.farmersexchange.gametest;

import io.netty.buffer.Unpooled;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.network.MarketSyncPayload;
import it.g4l1le07.farmersexchange.network.SyncedMarket;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * What the client does with price updates. Game tests run without a client, so the packet goes
 * through its codec by hand and is applied to the client-side store, which has no client-only
 * types and works the same on the test server.
 */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NetworkGameTests {
    private NetworkGameTests() {
    }

    @GameTest(template = "empty", batch = "network")
    public static void priceUpdatesCrossTheNetworkAndReplaceOrUpdate(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        try {
            SyncedMarket.clear();

            // a full packet replaces everything the client knows
            MarketSyncPayload full = roundTrip(new MarketSyncPayload(true, Map.of(Items.WHEAT, 0.75f, Items.CARROT, 0.9f)), registries);
            helper.assertTrue(full.full() && full.multipliers().equals(Map.of(Items.WHEAT, 0.75f, Items.CARROT, 0.9f)),
                    "full packet after the network: " + full);
            SyncedMarket.accept(full.full(), full.multipliers());
            helper.assertTrue(SyncedMarket.multiplier(Items.WHEAT) == 0.75f && SyncedMarket.multiplier(Items.CARROT) == 0.9f,
                    "multipliers after the full packet");
            helper.assertTrue(SyncedMarket.multiplier(Items.POTATO) == 1, "an item nobody mentioned sells at the full price");

            // an update changes what it lists; 1 means back to the full price
            MarketSyncPayload update = roundTrip(new MarketSyncPayload(false,
                    Map.of(Items.WHEAT, 0.8f, Items.CARROT, 1f, Items.POTATO, 0.95f)), registries);
            helper.assertTrue(!update.full(), "an update must stay an update");
            SyncedMarket.accept(update.full(), update.multipliers());
            helper.assertTrue(SyncedMarket.multiplier(Items.WHEAT) == 0.8f, "wheat after the update");
            helper.assertTrue(SyncedMarket.multiplier(Items.CARROT) == 1, "carrot is back to the full price");
            helper.assertTrue(SyncedMarket.multiplier(Items.POTATO) == 0.95f, "potato after the update");
            helper.assertTrue(SyncedMarket.size() == 2, "known products: " + SyncedMarket.size());

            // an empty full packet: another world, or a server whose market is untouched
            MarketSyncPayload empty = roundTrip(new MarketSyncPayload(true, Map.of()), registries);
            SyncedMarket.accept(empty.full(), empty.multipliers());
            helper.assertTrue(SyncedMarket.size() == 0 && SyncedMarket.multiplier(Items.WHEAT) == 1, "after an empty full packet");
        } finally {
            SyncedMarket.clear();
        }
        helper.succeed();
    }

    private static MarketSyncPayload roundTrip(MarketSyncPayload payload, RegistryAccess registries) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        try {
            MarketSyncPayload.STREAM_CODEC.encode(buffer, payload);
            MarketSyncPayload decoded = MarketSyncPayload.STREAM_CODEC.decode(buffer);
            if (buffer.isReadable()) {
                throw new IllegalStateException(buffer.readableBytes() + " bytes left after decoding");
            }
            return decoded;
        } finally {
            buffer.release();
        }
    }
}

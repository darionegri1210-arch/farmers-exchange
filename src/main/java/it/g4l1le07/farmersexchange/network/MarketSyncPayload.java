package it.g4l1le07.farmersexchange.network;

import it.g4l1le07.farmersexchange.FarmersExchange;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Server to client: price multipliers of the products that sell below their full price.
 *
 * @param full        true replaces everything the client knows, false updates the listed items
 * @param multipliers item to multiplier; 1 or more means "back to the full price"
 */
public record MarketSyncPayload(boolean full, Map<Item, Float> multipliers) implements CustomPacketPayload {
    public static final Type<MarketSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FarmersExchange.MOD_ID, "market_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarketSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MarketSyncPayload::full,
            ByteBufCodecs.<RegistryFriendlyByteBuf, Item, Float, Map<Item, Float>>map(
                    HashMap::new, ByteBufCodecs.registry(Registries.ITEM), ByteBufCodecs.FLOAT),
            MarketSyncPayload::multipliers,
            MarketSyncPayload::new);

    @Override
    public Type<MarketSyncPayload> type() {
        return TYPE;
    }
}

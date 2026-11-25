package it.g4l1le07.farmersexchange.network;

import it.g4l1le07.farmersexchange.FarmersExchange;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client, when the player opens the market and while it stays open: the licenses the
 * player owns among those the market asks for, and the money in the bank the market may take.
 * Only used to draw the locks and the "cannot buy" mark: the server checks every purchase by itself.
 *
 * @param owned       stages, as written in the {@code farmers_exchange:market_license} data map
 * @param bankBalance units of the selling mod in the player's bank, 0 when the market cannot use it
 */
public record LicenseSyncPayload(Set<String> owned, long bankBalance) implements CustomPacketPayload {
    public static final Type<LicenseSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FarmersExchange.MOD_ID, "license_sync"));

    public static final StreamCodec<FriendlyByteBuf, LicenseSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.collection(HashSet::new)), LicenseSyncPayload::owned,
            ByteBufCodecs.VAR_LONG, LicenseSyncPayload::bankBalance,
            LicenseSyncPayload::new);

    public LicenseSyncPayload {
        owned = Set.copyOf(owned);
        bankBalance = Math.max(0, bankBalance);
    }

    /** Licenses only, with no bank. */
    public LicenseSyncPayload(Set<String> owned) {
        this(owned, 0);
    }

    @Override
    public Type<LicenseSyncPayload> type() {
        return TYPE;
    }
}

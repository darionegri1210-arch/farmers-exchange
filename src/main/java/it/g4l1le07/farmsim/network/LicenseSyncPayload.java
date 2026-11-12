package it.g4l1le07.farmsim.network;

import it.g4l1le07.farmsim.FarmSimCore;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client, when the player opens the market: the licenses the player owns among those
 * the market asks for. Only used to draw the locks: the server checks every purchase by itself.
 *
 * @param owned stages, as written in the {@code farmsim_core:market_license} data map
 */
public record LicenseSyncPayload(Set<String> owned) implements CustomPacketPayload {
    public static final Type<LicenseSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FarmSimCore.MOD_ID, "license_sync"));

    public static final StreamCodec<FriendlyByteBuf, LicenseSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.collection(HashSet::new)), LicenseSyncPayload::owned,
            LicenseSyncPayload::new);

    public LicenseSyncPayload {
        owned = Set.copyOf(owned);
    }

    @Override
    public Type<LicenseSyncPayload> type() {
        return TYPE;
    }
}

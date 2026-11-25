package it.g4l1le07.farmersexchange.license;

import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.data.LicenseGrant;
import it.g4l1le07.farmersexchange.data.MarketLicense;
import it.g4l1le07.farmersexchange.network.LicenseSyncPayload;
import it.g4l1le07.farmersexchange.network.SyncedLicenses;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Who may buy what on the market. Knows nothing of Farming for Blockheads: it works on the item
 * an offer sells, so it can be tested and reused without that mod.
 *
 * <p>On the server a license is a player tag (KubeJS stages are player tags). On the client it is
 * what the server sent with {@link LicenseSyncPayload}: the client never decides a purchase, it
 * only draws the locks. A server without the mod sends nothing and blocks nothing: its client
 * shows no locks, even if the data map is still there from another server.
 */
public final class MarketLicenses {
    private MarketLicenses() {
    }

    /** License needed to buy the stack, or null when anyone may buy it. */
    @Nullable
    public static MarketLicense required(ItemStack stack) {
        return stack.isEmpty() ? null : FarmersExchangeDataMaps.licenseOf(stack.getItem());
    }

    /** License the player lacks to buy the stack, or null when the player may buy it. */
    @Nullable
    public static MarketLicense missing(Player player, ItemStack stack) {
        MarketLicense license = required(stack);
        return license == null || owns(player, license.stage()) ? null : license;
    }

    public static boolean mayBuy(Player player, ItemStack stack) {
        return missing(player, stack) == null;
    }

    public static boolean owns(Player player, String stage) {
        if (player.level().isClientSide()) {
            return !SyncedLicenses.known() || SyncedLicenses.owns(stage);
        }
        return player.getTags().contains(stage);
    }

    /**
     * Why the player cannot buy the stack on the market, or null when they can: a license is
     * missing, or the stack is a license the player owns already or cannot take yet.
     */
    @Nullable
    public static Component lock(Player player, ItemStack stack) {
        MarketLicense license = missing(player, stack);
        if (license != null) {
            return Component.translatable("farmers_exchange.market.license_required", license.displayName());
        }
        LicenseGrant grant = LicenseItems.grantOf(stack);
        return grant == null ? null : LicenseItems.refusal(player, grant);
    }

    /**
     * The name of a license for players: the name of the market license with that stage, else the
     * name of the license item that gives it, else a translation of the stage (or the stage).
     */
    public static Component nameOf(String stage) {
        for (MarketLicense license : FarmersExchangeDataMaps.licenses().values()) {
            if (license.stage().equals(stage)) {
                return license.displayName();
            }
        }
        for (Map.Entry<ResourceKey<Item>, LicenseGrant> entry : FarmersExchangeDataMaps.licenseGrants().entrySet()) {
            if (entry.getValue().stage().equals(stage)) {
                return BuiltInRegistries.ITEM.getOrThrow(entry.getKey()).getDescription();
            }
        }
        return Component.translatableWithFallback("farmers_exchange.license." + stage, stage);
    }

    /** The licenses the player owns among those the data maps name. */
    public static Set<String> ownedStages(Player player) {
        Set<String> named = new HashSet<>();
        for (MarketLicense license : FarmersExchangeDataMaps.licenses().values()) {
            named.add(license.stage());
        }
        for (LicenseGrant grant : FarmersExchangeDataMaps.licenseGrants().values()) {
            named.add(grant.stage());
            grant.requires().ifPresent(named::add);
        }
        Set<String> owned = new HashSet<>();
        for (String stage : named) {
            if (player.getTags().contains(stage)) {
                owned.add(stage);
            }
        }
        return owned;
    }

    /** Tells the player's client which licenses it owns, so that it can draw the locks. */
    public static void sendOwned(ServerPlayer player, Set<String> owned, long bankBalance) {
        // A client without the mod has no channel: it just sees no locks.
        if (player.connection.hasChannel(LicenseSyncPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new LicenseSyncPayload(owned, bankBalance));
        }
    }
}

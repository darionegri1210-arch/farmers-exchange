package it.g4l1le07.farmsim.license;

import it.g4l1le07.farmsim.data.FarmSimDataMaps;
import it.g4l1le07.farmsim.data.MarketLicense;
import it.g4l1le07.farmsim.network.LicenseSyncPayload;
import it.g4l1le07.farmsim.network.SyncedLicenses;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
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
        return stack.isEmpty() ? null : FarmSimDataMaps.licenseOf(stack.getItem());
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

    /** The licenses the player owns among those the data map names. */
    public static Set<String> ownedStages(Player player) {
        Set<String> owned = new HashSet<>();
        for (MarketLicense license : FarmSimDataMaps.licenses().values()) {
            if (player.getTags().contains(license.stage())) {
                owned.add(license.stage());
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

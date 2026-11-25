package it.g4l1le07.farmersexchange.network;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.item.Item;

/**
 * What the server told this client about the market. Only used to show prices: the server
 * always decides what a sale pays.
 *
 * <p>No client-only types here, so the class is harmless on a dedicated server (where it simply
 * stays empty). The map is replaced, never changed, so any thread can read it.
 */
public final class SyncedMarket {
    private static volatile Map<Item, Float> multipliers = Map.of();

    private SyncedMarket() {
    }

    /** Applies a packet from the server. */
    public static void accept(boolean full, Map<Item, Float> changes) {
        Map<Item, Float> next = full ? new IdentityHashMap<>() : new IdentityHashMap<>(multipliers);
        changes.forEach((item, multiplier) -> {
            if (multiplier >= 1f) {
                next.remove(item);
            } else {
                next.put(item, multiplier);
            }
        });
        multipliers = next;
    }

    /** Share of the base price the item sells for, 1 when the server reported nothing. */
    public static double multiplier(Item item) {
        Float multiplier = multipliers.get(item);
        return multiplier == null ? 1 : multiplier;
    }

    /** Number of products currently known to sell below the full price. */
    public static int size() {
        return multipliers.size();
    }

    /** Forgets everything, when the client leaves a server. */
    public static void clear() {
        multipliers = Map.of();
    }
}

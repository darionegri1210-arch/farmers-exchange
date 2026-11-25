package it.g4l1le07.farmersexchange.network;

import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * The licenses this client's player owns, as the server last said. Only used to draw the locks
 * on the market: the server checks every purchase by itself.
 *
 * <p>No game types here, so the class is harmless on a dedicated server (where it stays empty).
 * The set is replaced, never changed, so any thread can read it.
 */
public final class SyncedLicenses {
    /** Null until the server says something: a server without the mod never does. */
    @Nullable
    private static volatile Set<String> owned;
    private static volatile long bankBalance;

    private SyncedLicenses() {
    }

    /** Applies a packet from the server without a bank: the new set replaces the old one. */
    public static void accept(Set<String> licenses) {
        accept(licenses, 0);
    }

    /** Applies a packet from the server: licenses and bank balance replace the old ones. */
    public static void accept(Set<String> licenses, long bank) {
        owned = Set.copyOf(licenses);
        bankBalance = Math.max(0, bank);
    }

    /** The money in the bank the market may take, in units of the selling mod, as the server last said; 0 if unknown. */
    public static long bankBalance() {
        return bankBalance;
    }

    /** True once this server has said which licenses the player owns. */
    public static boolean known() {
        return owned != null;
    }

    /** True when the server said the player owns the license. */
    public static boolean owns(String stage) {
        Set<String> current = owned;
        return current != null && current.contains(stage);
    }

    /** Forgets everything, when leaving a server. */
    public static void clear() {
        owned = null;
        bankBalance = 0;
    }
}

package it.g4l1le07.farmsim.network;

import java.util.Set;

/**
 * The licenses this client's player owns, as the server last said. Only used to draw the locks
 * on the market: the server checks every purchase by itself.
 *
 * <p>No game types here, so the class is harmless on a dedicated server (where it stays empty).
 * The set is replaced, never changed, so any thread can read it.
 */
public final class SyncedLicenses {
    private static volatile Set<String> owned = Set.of();

    private SyncedLicenses() {
    }

    /** Applies a packet from the server: the new set replaces the old one. */
    public static void accept(Set<String> licenses) {
        owned = Set.copyOf(licenses);
    }

    public static boolean owns(String stage) {
        return owned.contains(stage);
    }

    /** Forgets everything, when leaving a server. */
    public static void clear() {
        owned = Set.of();
    }
}

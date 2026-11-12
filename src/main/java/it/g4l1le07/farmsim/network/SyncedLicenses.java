package it.g4l1le07.farmsim.network;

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

    private SyncedLicenses() {
    }

    /** Applies a packet from the server: the new set replaces the old one. */
    public static void accept(Set<String> licenses) {
        owned = Set.copyOf(licenses);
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
    }
}

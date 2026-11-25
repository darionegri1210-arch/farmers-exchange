package it.g4l1le07.farmersexchange.network;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** What the client remembers of the licenses the server sent. */
class SyncedLicensesTest {
    @AfterEach
    void forget() {
        SyncedLicenses.clear();
    }

    @Test
    void nothingIsKnownUntilTheServerSpeaks() {
        SyncedLicenses.clear();
        assertFalse(SyncedLicenses.known());
        assertFalse(SyncedLicenses.owns("licenza_agricoltore"));
    }

    @Test
    void eachPacketReplacesThePreviousOne() {
        SyncedLicenses.accept(Set.of("licenza_agricoltore"));
        assertTrue(SyncedLicenses.known());
        assertTrue(SyncedLicenses.owns("licenza_agricoltore"));
        assertFalse(SyncedLicenses.owns("licenza_impresa"));

        SyncedLicenses.accept(Set.of());
        assertTrue(SyncedLicenses.known(), "an empty set is an answer: the player owns none");
        assertFalse(SyncedLicenses.owns("licenza_agricoltore"));
    }

    @Test
    void laterChangesToTheSentSetDoNotLeakIn() {
        Set<String> sent = new HashSet<>(Set.of("licenza_agricoltore"));
        SyncedLicenses.accept(sent);
        sent.add("licenza_impresa");
        assertFalse(SyncedLicenses.owns("licenza_impresa"));
    }

    @Test
    void leavingTheServerForgetsEverything() {
        SyncedLicenses.accept(Set.of("licenza_agricoltore"));
        SyncedLicenses.clear();
        assertFalse(SyncedLicenses.known());
        assertFalse(SyncedLicenses.owns("licenza_agricoltore"));
    }
}

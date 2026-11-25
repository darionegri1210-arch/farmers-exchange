package it.g4l1le07.farmersexchange.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SyncTrackerTest {
    private static final int INTERVAL = 100;

    @Test
    void nothingToSendWhenNothingHappened() {
        SyncTracker<String> tracker = new SyncTracker<>();
        assertTrue(tracker.poll(0, INTERVAL).isEmpty());
        assertTrue(tracker.snapshot().isEmpty());
    }

    @Test
    void aSaturatedProductIsSentOnce() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);

        assertEquals(Map.of("wheat", 0.9f), tracker.poll(500, INTERVAL));
        assertTrue(tracker.poll(1000, INTERVAL).isEmpty());
    }

    @Test
    void changesBelowAThousandthAreNotSent() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.poll(0, INTERVAL);

        tracker.update("wheat", 0.9004);
        assertTrue(tracker.poll(1000, INTERVAL).isEmpty());

        tracker.update("wheat", 0.898);
        assertEquals(Map.of("wheat", 0.898f), tracker.poll(2000, INTERVAL));
    }

    @Test
    void sendsAreSpacedByTheInterval() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        assertEquals(1, tracker.poll(1000, INTERVAL).size());

        // a busy auto-seller: a change every tick
        for (int tick = 1001; tick < 1100; tick++) {
            tracker.update("wheat", 0.9 - (tick - 1000) * 0.002);
            assertTrue(tracker.poll(tick, INTERVAL).isEmpty(), "sent at tick " + tick);
        }
        Map<String, Float> batch = tracker.poll(1100, INTERVAL);
        assertEquals(1, batch.size());
        assertEquals(0.9f - 99 * 0.002f, batch.get("wheat"), 1e-4f);
    }

    @Test
    void severalProductsTravelTogether() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.update("carrot", 0.8);
        tracker.update("potato", 0.7);
        assertEquals(Map.of("wheat", 0.9f, "carrot", 0.8f, "potato", 0.7f), tracker.poll(0, INTERVAL));
    }

    @Test
    void aRecoveredProductIsSentAsOneAndThenForgotten() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.poll(0, INTERVAL);

        tracker.update("wheat", 1.0);
        assertEquals(Map.of("wheat", 1f), tracker.poll(1000, INTERVAL));

        tracker.update("wheat", 1.0);
        assertTrue(tracker.poll(2000, INTERVAL).isEmpty());
        assertTrue(tracker.snapshot().isEmpty());
    }

    @Test
    void productsAtFullPriceAreNeverSent() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 1.0);
        tracker.update("carrot", 0.997); // above 99.5% counts as full
        assertTrue(tracker.poll(0, INTERVAL).isEmpty());
        assertTrue(tracker.snapshot().isEmpty());
    }

    @Test
    void aProductThatRecoversBeforeBeingSentIsNeverMentioned() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.update("wheat", 1.0);
        assertTrue(tracker.poll(0, INTERVAL).isEmpty());
    }

    @Test
    void snapshotListsWhatIsBelowFullPriceAndChangesNothing() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.update("carrot", 1.0);

        assertEquals(Map.of("wheat", 0.9f), tracker.snapshot());
        // the pending change is still sent to everybody afterwards
        assertEquals(Map.of("wheat", 0.9f), tracker.poll(0, INTERVAL));
    }

    @Test
    void resyncReplacesWhatClientsKnow() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.poll(0, INTERVAL);
        tracker.update("carrot", 0.8);

        assertEquals(Map.of("wheat", 0.9f, "carrot", 0.8f), tracker.resync());
        assertTrue(tracker.poll(1000, INTERVAL).isEmpty());

        tracker.update("carrot", 0.7);
        assertEquals(Map.of("carrot", 0.7f), tracker.poll(2000, INTERVAL));
    }

    @Test
    void clearForgetsEverything() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.poll(5000, INTERVAL);
        tracker.clear();

        assertTrue(tracker.snapshot().isEmpty());
        assertTrue(tracker.poll(5001, INTERVAL).isEmpty());
        tracker.update("wheat", 0.9);
        assertEquals(1, tracker.poll(5002, INTERVAL).size());
    }

    @Test
    void aClockThatWentBackDoesNotBlockSending() {
        SyncTracker<String> tracker = new SyncTracker<>();
        tracker.update("wheat", 0.9);
        tracker.poll(10_000, INTERVAL);
        tracker.update("wheat", 0.8);
        assertEquals(1, tracker.poll(50, INTERVAL).size());
    }
}

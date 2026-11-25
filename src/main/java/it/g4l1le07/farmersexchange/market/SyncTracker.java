package it.g4l1le07.farmersexchange.market;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Decides what clients need to hear about the market, and when. Pure Java.
 *
 * <p>Clients only show prices, so they get the multiplier of the products below the full price
 * and nothing else. An entry is sent again only when it moved by a thousandth or more, and
 * never more often than the given interval: a busy auto-seller does not flood the network.
 *
 * @param <K> what a multiplier is attached to (an item)
 */
public final class SyncTracker<K> {
    private static final long NEVER = Long.MIN_VALUE;

    /** Latest multiplier of everything below the full price. */
    private final Map<K, Float> latest = new HashMap<>();
    /** What every client was last told, in thousandths. */
    private final Map<K, Integer> sent = new HashMap<>();
    private final Set<K> dirty = new HashSet<>();
    private long lastSendTime = NEVER;

    /** Tells the tracker the current multiplier of something. Cheap; call it on every change. */
    public void update(K key, double multiplier) {
        if (multiplier >= SaturationModel.FULL) {
            latest.remove(key);
        } else {
            latest.put(key, (float) multiplier);
        }
        dirty.add(key);
    }

    /**
     * What changed enough to be worth sending since the last call that returned something.
     * A value of 1 means "back to the full price, forget it". Empty when nothing changed or
     * when the last send is less than {@code intervalTicks} ago.
     */
    public Map<K, Float> poll(long now, int intervalTicks) {
        if (dirty.isEmpty()) {
            return Map.of();
        }
        if (lastSendTime != NEVER && now >= lastSendTime && now - lastSendTime < intervalTicks) {
            return Map.of();
        }
        Map<K, Float> changes = new HashMap<>();
        for (K key : dirty) {
            Float multiplier = latest.get(key);
            if (multiplier == null) {
                if (sent.remove(key) != null) {
                    changes.put(key, 1f);
                }
            } else {
                Integer thousandths = Math.round(multiplier * 1000);
                if (!thousandths.equals(sent.put(key, thousandths))) {
                    changes.put(key, multiplier);
                }
            }
        }
        dirty.clear();
        if (!changes.isEmpty()) {
            lastSendTime = now;
        }
        return changes;
    }

    /** Everything below the full price, for a client that just joined. Changes nothing. */
    public Map<K, Float> snapshot() {
        return new HashMap<>(latest);
    }

    /**
     * Everything below the full price, to replace what every client knows. After this call
     * the tracker considers all of it sent.
     */
    public Map<K, Float> resync() {
        sent.clear();
        latest.forEach((key, multiplier) -> sent.put(key, Math.round(multiplier * 1000)));
        dirty.clear();
        return new HashMap<>(latest);
    }

    /** Forgets everything, as if no market had ever been touched. */
    public void clear() {
        latest.clear();
        sent.clear();
        dirty.clear();
        lastSendTime = NEVER;
    }
}

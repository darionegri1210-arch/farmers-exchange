package it.g4l1le07.farmsim.market;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Function;

/**
 * The sold volume of every market of a world. Pure Java: no Minecraft types, not thread-safe
 * (the server thread owns it).
 *
 * <p>Prices are integers, the curve is not. Each market keeps the fraction it could not pay
 * ({@code carry}) and adds it to the next piece, so the total paid never drifts more than one
 * unit away from the exact total, however small the prices are.
 */
public final class MarketState {
    private static final class Entry {
        double volume;
        double carry;
    }

    private final Map<String, Entry> entries = new HashMap<>();

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }

    /** Pieces currently weighing on the market, 0 for a market nobody sold to. */
    public double volume(String key) {
        Entry entry = entries.get(key);
        return entry == null ? 0 : entry.volume;
    }

    /** Unpaid fraction carried to the next sale, 0..1. */
    public double carry(String key) {
        Entry entry = entries.get(key);
        return entry == null ? 0 : entry.carry;
    }

    /** Share of the base price the next piece would get. */
    public double multiplier(String key, SaturationParams params) {
        return SaturationModel.multiplier(volume(key), params);
    }

    /**
     * Sells one piece: returns what it pays and records the sale. A base price of 0 or less
     * pays 0 and records nothing; an exempt market pays the base price and records nothing.
     */
    public int sellPiece(String key, int basePrice, SaturationParams params) {
        if (basePrice <= 0) {
            return 0;
        }
        if (params.exempt()) {
            return basePrice;
        }
        Entry entry = entries.computeIfAbsent(key, k -> new Entry());
        double exact = basePrice * SaturationModel.multiplier(entry.volume, params) + entry.carry;
        double paid = Math.floor(exact);
        entry.carry = exact - paid;
        entry.volume += 1;
        return (int) Math.min(paid, Integer.MAX_VALUE);
    }

    /** What {@code count} pieces would pay if sold now, one by one. Changes nothing. */
    public long quote(String key, int basePrice, int count, SaturationParams params) {
        if (basePrice <= 0 || count <= 0) {
            return 0;
        }
        if (params.exempt()) {
            return (long) basePrice * count;
        }
        // Same arithmetic, in the same order, as sellPiece: a quote equals the sale to the unit.
        double volume = volume(key);
        double carry = carry(key);
        long total = 0;
        for (int i = 0; i < count; i++) {
            double exact = basePrice * SaturationModel.multiplier(volume, params) + carry;
            double paid = Math.floor(exact);
            carry = exact - paid;
            volume += 1;
            total += (long) Math.min(paid, Integer.MAX_VALUE);
        }
        return total;
    }

    /**
     * Lets {@code days} in-game days pass on every market and forgets the ones that are back
     * to the full price. Returns true if anything changed.
     */
    public boolean recover(double days, Function<String, SaturationParams> paramsOf) {
        if (!(days > 0) || entries.isEmpty()) {
            return false;
        }
        boolean changed = false;
        Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Entry> mapEntry = iterator.next();
            Entry entry = mapEntry.getValue();
            SaturationParams params = paramsOf.apply(mapEntry.getKey());
            double volume = SaturationModel.recovered(entry.volume, params, days);
            if (params.exempt() || SaturationModel.isFull(volume, params)) {
                iterator.remove();
                changed = true;
            } else if (volume != entry.volume) {
                entry.volume = volume;
                changed = true;
            }
        }
        return changed;
    }

    /** Forgets one market. Returns true if it was known. */
    public boolean reset(String key) {
        return entries.remove(key) != null;
    }

    /** Forgets every market. Returns how many there were. */
    public int resetAll() {
        int count = entries.size();
        entries.clear();
        return count;
    }

    /** Puts a market back as it was saved. Entries without volume or with broken numbers are skipped. */
    public void restore(String key, double volume, double carry) {
        if (!(volume > 0) || Double.isInfinite(volume)) {
            return;
        }
        Entry entry = new Entry();
        entry.volume = volume;
        entry.carry = carry >= 0 && carry < 1 ? carry : 0;
        entries.put(key, entry);
    }

    /** Visits every market: key, volume, carry. */
    public void forEach(EntryVisitor visitor) {
        entries.forEach((key, entry) -> visitor.visit(key, entry.volume, entry.carry));
    }

    @FunctionalInterface
    public interface EntryVisitor {
        void visit(String key, double volume, double carry);
    }
}

package it.g4l1le07.farmersexchange.market;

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
    /**
     * Pieces paid one by one with the exact arithmetic. Real stacks never come close; beyond it
     * (only reachable through the API with absurd counts) the rest of the curve is added up in
     * closed form, so that no call can stall the server.
     */
    static final int EXACT_PIECES = 4096;

    /**
     * The outcome of selling some pieces.
     *
     * @param paid   what they pay in total
     * @param volume volume of the market afterwards
     * @param carry  unpaid fraction carried to the next sale afterwards
     */
    public record Sale(long paid, double volume, double carry) {
    }

    private static final class Entry {
        double volume;
        double carry;
    }

    private final Map<String, Entry> entries = new HashMap<>();

    /**
     * Sells {@code count} pieces one by one from a market with the given volume and carry. The
     * single piece of arithmetic behind sales, quotes and the prices shown to players.
     */
    public static Sale sale(double volume, double carry, int basePrice, int count, SaturationParams params) {
        if (basePrice <= 0 || count <= 0) {
            return new Sale(0, volume, carry);
        }
        if (params.exempt()) {
            return new Sale((long) basePrice * count, volume, carry);
        }
        long total = 0;
        int exact = Math.min(count, EXACT_PIECES);
        for (int i = 0; i < exact; i++) {
            // base x multiplier < base + 1 even with the carry: a piece fits in an int
            double value = basePrice * SaturationModel.multiplier(volume, params) + carry;
            double paid = Math.floor(value);
            carry = value - paid;
            volume += 1;
            total += (long) paid;
        }
        int rest = count - exact;
        if (rest > 0) {
            double value = basePrice * SaturationModel.sum(volume, rest, params) + carry;
            double paid = Math.floor(value);
            // at these magnitudes the fraction is lost in rounding: keep it in range
            carry = Math.clamp(value - paid, 0, Math.nextDown(1.0));
            volume += rest;
            total += (long) paid;
        }
        return new Sale(total, volume, carry);
    }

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
        // One piece never pays more than its base price: the cast is safe.
        return (int) trade(key, basePrice, 1, params, true);
    }

    /** Sells {@code count} pieces one by one: returns what they pay and records the sale. */
    public long sell(String key, int basePrice, int count, SaturationParams params) {
        return trade(key, basePrice, count, params, true);
    }

    /**
     * What {@code count} pieces would pay if sold now, one by one. Changes nothing, and equals
     * to the unit what {@link #sell} would pay.
     */
    public long quote(String key, int basePrice, int count, SaturationParams params) {
        return trade(key, basePrice, count, params, false);
    }

    private long trade(String key, int basePrice, int count, SaturationParams params, boolean record) {
        if (basePrice <= 0 || count <= 0) {
            return 0;
        }
        if (params.exempt()) {
            return (long) basePrice * count;
        }
        Entry entry = entries.get(key);
        Sale sale = sale(entry == null ? 0 : entry.volume, entry == null ? 0 : entry.carry, basePrice, count, params);
        if (record) {
            if (entry == null) {
                entry = new Entry();
                entries.put(key, entry);
            }
            entry.volume = sale.volume();
            entry.carry = sale.carry();
        }
        return sale.paid();
    }

    /**
     * Lets {@code days} in-game days pass on every market and forgets the ones with next to no
     * volume left. Returns true if anything changed.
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
            if (params.exempt() || volume < SaturationModel.NEGLIGIBLE_VOLUME) {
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

package it.g4l1le07.farmersexchange.price;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * How numbers are written to players. Prices and percentages are always whole numbers ("2,759
 * Spur", "88%"): the sums behind them keep their decimals, only what is shown is rounded.
 *
 * <p>The mod ships its texts in English only (the Italian file stays in the repository, out of
 * the jar), so numbers use the English format too: {@link #PLAYERS} everywhere.
 */
public record PriceFormat(Locale locale) {
    /** The format of every number shown by the mod. */
    public static final PriceFormat PLAYERS = new PriceFormat(Locale.ENGLISH);
    /** Kept for tests and for the day a second language comes back. */
    public static final PriceFormat ROOT = new PriceFormat(Locale.ROOT);

    /** For a Minecraft language code such as {@code it_it} or {@code en_us}. */
    public static PriceFormat of(String languageCode) {
        if (languageCode == null || languageCode.isBlank()) {
            return ROOT;
        }
        return new PriceFormat(Locale.forLanguageTag(languageCode.replace('_', '-')));
    }

    /** {@code 0.875} becomes {@code "88"}: whole percent, half up, no percent sign. */
    public String percent(double multiplier) {
        return whole(multiplier * 100);
    }

    /** A whole number, half up, with thousands separators: {@code 2759.4} is {@code "2,759"}. */
    public String whole(double value) {
        DecimalFormat format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(locale));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    /** Two decimals at most, for what is not a price: "1.5 times faster". */
    public String number(double value) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(locale)).format(value);
    }

    /**
     * A price as one whole number in the smallest coin of the selling mod ("43" with the coin
     * icon, or "43 Spur"); as a plain whole number when the selling mod has no coins.
     */
    public MutableComponent price(double units) {
        List<CurrencyUnit> coins = PriceSources.coins();
        if (coins.isEmpty()) {
            return Component.literal(whole(units));
        }
        return CoinText.of(whole(shownAmount(units)), coins.getFirst());
    }

    /** The whole number a price is shown with: counted in the smallest coin, or in units without coins. */
    public static long shownAmount(double units) {
        List<CurrencyUnit> coins = PriceSources.coins();
        return Math.round(coins.isEmpty() ? units : units / coins.getFirst().value());
    }

    /** In-game days from now, rounded up: "now", "in 1 day", "in 5 days", "never". */
    public static Component inDays(double days) {
        if (Double.isInfinite(days) || Double.isNaN(days)) {
            return Component.translatable("farmers_exchange.duration.never");
        }
        if (days <= 0) {
            return Component.translatable("farmers_exchange.duration.now");
        }
        int count = (int) Math.min(Math.ceil(days), Integer.MAX_VALUE);
        return Component.translatable(count == 1 ? "farmers_exchange.in_days.one" : "farmers_exchange.in_days.other", count);
    }
}

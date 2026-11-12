package it.g4l1le07.farmsim.price;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Numbers and prices written the way the reader expects them: "0,38 Spur" in Italian, "0.38 Spur"
 * in English. The text around them is translated by the client; the numbers are formatted where
 * the text is built, so they follow the reader's language explicitly.
 */
public record PriceFormat(Locale locale) {
    /** Plain "0.38", for the server console. */
    public static final PriceFormat ROOT = new PriceFormat(Locale.ROOT);

    /** For a Minecraft language code such as {@code it_it} or {@code en_us}. */
    public static PriceFormat of(String languageCode) {
        if (languageCode == null || languageCode.isBlank()) {
            return ROOT;
        }
        return new PriceFormat(Locale.forLanguageTag(languageCode.replace('_', '-')));
    }

    /** {@code 0.875} becomes {@code "87.5"}: one decimal at most, no percent sign. */
    public String percent(double multiplier) {
        return format("0.#", multiplier * 100);
    }

    /** Two decimals at most. */
    public String number(double value) {
        return format("0.##", value);
    }

    /** A price in coins of the selling mod when it has any, as a plain number otherwise. */
    public MutableComponent price(double units) {
        Optional<CurrencyUnit> unit = PriceSources.currencyUnit();
        if (unit.isEmpty()) {
            return Component.literal(number(units));
        }
        return Component.translatable("farmsim_core.price", number(units / unit.get().value()), unit.get().item().getDescription());
    }

    /** In-game days from now, rounded up: "now", "in 1 day", "in 5 days", "never". */
    public static Component inDays(double days) {
        if (Double.isInfinite(days) || Double.isNaN(days)) {
            return Component.translatable("farmsim_core.duration.never");
        }
        if (days <= 0) {
            return Component.translatable("farmsim_core.duration.now");
        }
        int count = (int) Math.min(Math.ceil(days), Integer.MAX_VALUE);
        return Component.translatable(count == 1 ? "farmsim_core.in_days.one" : "farmsim_core.in_days.other", count);
    }

    private String format(String pattern, double value) {
        return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale)).format(value);
    }
}

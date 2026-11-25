package it.g4l1le07.farmersexchange.price;

import it.g4l1le07.farmersexchange.aging.AgeInfo;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/**
 * The price lines of an item tooltip. No client-only types, so that game tests can check them;
 * the client decides when to show them.
 *
 * <pre>
 * Sells for 43 (spur) each · out of season · -12%            always: one line
 *   Full price 49 (spur) · back to 95% in 3 days              with Shift: at most three lines
 *   64 pieces: 2,560 (spur)
 *   Market: Red wines
 * </pre>
 *
 * The age of a wine takes the place of the season ("aged 7 years"); with Shift, when the market
 * is not saturated, the first line gives the price of next year.
 *
 * <p>With small prices the drop can vanish in the rounding: wheat at 2 sells for 1.6, shown as
 * 2. "Sells for 2" next to "Full price 2" would read as a mistake, so then the first Shift line
 * only says when the market recovers; the stack line still gives the real value.
 */
public final class PriceLines {
    /** From this drop on, the market state is red instead of yellow. */
    static final int STRONG_DROP_PERCENT = 25;
    /** Lines added while Shift is held, at most. */
    public static final int MAX_DETAILS = 3;
    private static final String INDENT = "  ";

    private PriceLines() {
    }

    /**
     * @param details true while Shift is held: adds the detail lines
     * @param market  name of the shared market of the product, or null when it has its own
     */
    public static List<Component> build(PriceInfo info, boolean details, PriceFormat format, @Nullable Component market) {
        List<Component> lines = new ArrayList<>();
        lines.add(mainLine(info, format));
        if (!details) {
            return lines;
        }
        List<Component> extra = new ArrayList<>();
        AgeInfo age = info.age();
        if (info.saturated()) {
            extra.add(PriceFormat.shownAmount(info.unitPrice()) == PriceFormat.shownAmount(info.basePrice())
                    ? marketRecovery(info)
                    : detail("farmers_exchange.tooltip.full", gold(format.price(info.basePrice())), recovery(info)));
        } else if (age != null) {
            extra.add(age.atPeak()
                    ? detail("farmers_exchange.tooltip.peak")
                    : detail("farmers_exchange.tooltip.next_year", gold(format.price(age.nextYearPrice()))));
        }
        if (info.count() > 1) {
            extra.add(detail("farmers_exchange.tooltip.stack", format.whole(info.count()), gold(format.price(info.stackPrice()))));
        }
        if (market != null) {
            extra.add(detail("farmers_exchange.tooltip.shared", market));
        }
        // only when there is room left: it is the least useful of the lines
        if (extra.size() < MAX_DETAILS && age != null && age.hint() != null && age.hint().cellarFaster()) {
            extra.add(detail("farmers_exchange.tooltip.cellar"));
        }
        lines.addAll(extra.subList(0, Math.min(MAX_DETAILS, extra.size())));
        return lines;
    }

    private static Component mainLine(PriceInfo info, PriceFormat format) {
        MutableComponent line = Component.translatable("farmers_exchange.tooltip.sells_for", gold(format.price(info.unitPrice())))
                .withStyle(ChatFormatting.GRAY);
        switch (info.season()) {
            case IN_SEASON -> line.append(separator())
                    .append(Component.translatable("farmers_exchange.tooltip.in_season").withStyle(ChatFormatting.GREEN));
            case OUT_OF_SEASON -> line.append(separator())
                    .append(Component.translatable("farmers_exchange.tooltip.out_of_season").withStyle(ChatFormatting.AQUA));
            case UNKNOWN -> {
            }
        }
        AgeInfo age = info.age();
        if (age != null) {
            Component text = age.years() == 0
                    ? Component.translatable("farmers_exchange.tooltip.age.young").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("farmers_exchange.tooltip.age.aged", years(age.years())).withStyle(ChatFormatting.LIGHT_PURPLE);
            line.append(separator()).append(text);
        }
        if (info.saturated()) {
            ChatFormatting color = info.dropPercent() >= STRONG_DROP_PERCENT ? ChatFormatting.RED : ChatFormatting.YELLOW;
            line.append(separator()).append(Component.translatable("farmers_exchange.tooltip.drop", info.dropPercent()).withStyle(color));
        }
        return line;
    }

    /** "1 year", "3 years". */
    public static Component years(int years) {
        return years == 1
                ? Component.translatable("farmers_exchange.age.years.one")
                : Component.translatable("farmers_exchange.age.years.other", years);
    }

    /** "back to 95% in 3 days" below 95%, then "full price in 5 days"; "no recovery" when it never does. */
    private static Component recovery(PriceInfo info) {
        if (Double.isInfinite(info.daysToFull())) {
            return Component.translatable("farmers_exchange.recovery.never");
        }
        if (info.belowAlmostFull()) {
            return Component.translatable("farmers_exchange.recovery.to_almost", PriceFormat.inDays(info.daysTo95()));
        }
        return Component.translatable("farmers_exchange.recovery.to_full", PriceFormat.inDays(info.daysToFull()));
    }

    /** The Shift line when the full price would look the same: "Market recovers to 95% in 7 days". */
    private static Component marketRecovery(PriceInfo info) {
        if (Double.isInfinite(info.daysToFull())) {
            return detail("farmers_exchange.tooltip.recovers.never");
        }
        if (info.belowAlmostFull()) {
            return detail("farmers_exchange.tooltip.recovers.to_almost", PriceFormat.inDays(info.daysTo95()));
        }
        return detail("farmers_exchange.tooltip.recovers.to_full", PriceFormat.inDays(info.daysToFull()));
    }

    /** Season names joined with commas: "Summer, Autumn". */
    public static Component seasonList(List<FarmSeason> seasons) {
        MutableComponent list = Component.empty();
        for (int i = 0; i < seasons.size(); i++) {
            if (i > 0) {
                list.append(", ");
            }
            list.append(Component.translatable(seasons.get(i).translationKey()));
        }
        return list;
    }

    private static Component detail(String key, Object... args) {
        return Component.literal(INDENT).append(Component.translatable(key, args)).withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent gold(MutableComponent price) {
        return price.withStyle(ChatFormatting.GOLD);
    }

    private static Component separator() {
        return Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY);
    }
}

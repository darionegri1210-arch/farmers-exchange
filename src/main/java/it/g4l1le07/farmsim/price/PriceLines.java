package it.g4l1le07.farmsim.price;

import it.g4l1le07.farmsim.aging.AgeInfo;
import it.g4l1le07.farmsim.aging.AgingHint;
import it.g4l1le07.farmsim.api.FarmSeason;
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
 * Sells for 0.33 Spur each · out of season · market saturated -12%      always
 *   Full price: 0.38 Spur                                                 with Shift
 *   These 64 pieces: 20.15 Spur
 *   Grows in: Summer, Autumn
 *   Back to 95% in 3 days
 *   Market shared with: Tomato (Farm &amp; Charm)
 * </pre>
 *
 * For an item whose age changes its price (wine):
 *
 * <pre>
 * Sells for 7.70 Spur each · aged 1 year                                always
 *   Young: 4.62 Spur · at 2 years: 8.47 Spur                              with Shift
 *   Ages anywhere, even in a chest
 *   1.5 times faster in wine storage without sky light (cellar)
 * </pre>
 */
public final class PriceLines {
    /** From this drop on, the market state is red instead of yellow. */
    static final int STRONG_DROP_PERCENT = 25;
    private static final String INDENT = "  ";

    private PriceLines() {
    }

    /**
     * @param details     true while Shift is held: adds the detail lines
     * @param sharedWith  other products of the same market, or null when it is not shared
     * @param listSeasons false when the tooltip already lists the seasons (Serene Seasons does it
     *                    for its crops): the "Grows in" detail would repeat them
     */
    public static List<Component> build(PriceInfo info, boolean details, PriceFormat format, @Nullable Component sharedWith,
                                        boolean listSeasons) {
        List<Component> lines = new ArrayList<>();
        lines.add(mainLine(info, format));
        if (!details) {
            return lines;
        }
        if (info.saturated()) {
            lines.add(detail("farmsim_core.tooltip.full_price", gold(format.price(info.basePrice()))));
        }
        AgeInfo age = info.age();
        if (age != null) {
            lines.add(agePrices(age, format));
            lines.addAll(agingHint(age.hint(), format));
        }
        if (info.count() > 1) {
            lines.add(detail("farmsim_core.tooltip.stack", info.count(), gold(format.price(info.stackPrice()))));
        }
        if (listSeasons && !info.seasons().isEmpty()) {
            lines.add(detail("farmsim_core.tooltip.grows_in", seasonList(info.seasons())));
        }
        if (info.saturated()) {
            lines.add(recovery(info));
        }
        if (sharedWith != null) {
            lines.add(detail("farmsim_core.tooltip.shared", sharedWith));
        }
        return lines;
    }

    private static Component mainLine(PriceInfo info, PriceFormat format) {
        MutableComponent line = Component.translatable("farmsim_core.tooltip.sells_for", gold(format.price(info.unitPrice())))
                .withStyle(ChatFormatting.GRAY);
        switch (info.season()) {
            case IN_SEASON -> line.append(separator())
                    .append(Component.translatable("farmsim_core.tooltip.in_season").withStyle(ChatFormatting.GREEN));
            case OUT_OF_SEASON -> line.append(separator())
                    .append(Component.translatable("farmsim_core.tooltip.out_of_season").withStyle(ChatFormatting.AQUA));
            case UNKNOWN -> {
            }
        }
        AgeInfo age = info.age();
        if (age != null) {
            Component text = age.years() == 0
                    ? Component.translatable("farmsim_core.tooltip.age.young").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("farmsim_core.tooltip.age.aged", years(age.years())).withStyle(ChatFormatting.LIGHT_PURPLE);
            line.append(separator()).append(text);
        }
        if (info.saturated()) {
            ChatFormatting color = info.dropPercent() >= STRONG_DROP_PERCENT ? ChatFormatting.RED : ChatFormatting.YELLOW;
            line.append(separator())
                    .append(Component.translatable("farmsim_core.tooltip.saturated", info.dropPercent()).withStyle(color));
        }
        return line;
    }

    /** "Young: 4.62 Spur · at 2 years: 8.47 Spur", or "Young: 4.62 Spur · price already at its peak". */
    private static Component agePrices(AgeInfo age, PriceFormat format) {
        if (age.atPeak()) {
            return detail("farmsim_core.tooltip.age.peak", gold(format.price(age.youngPrice())));
        }
        return detail("farmsim_core.tooltip.age.next", gold(format.price(age.youngPrice())), years(age.years() + 1),
                gold(format.price(age.nextYearPrice())));
    }

    /** Where the item ages and how to make it age faster, as the mod that ages it is set up. */
    private static List<Component> agingHint(@Nullable AgingHint hint, PriceFormat format) {
        if (hint == null) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        switch (hint.where()) {
            case ANYWHERE -> lines.add(detail("farmsim_core.tooltip.age.hint.anywhere"));
            case STORAGE_ONLY -> lines.add(detail("farmsim_core.tooltip.age.hint.storage"));
            case NOWHERE -> lines.add(detail("farmsim_core.tooltip.age.hint.off"));
            case UNKNOWN -> lines.add(detail("farmsim_core.tooltip.age.hint.cellar"));
        }
        if (hint.cellarFaster()) {
            lines.add(detail("farmsim_core.tooltip.age.hint.cellar_faster", format.number(hint.cellarMultiplier())));
        }
        return lines;
    }

    /** "1 year", "3 years". */
    public static Component years(int years) {
        return years == 1
                ? Component.translatable("farmsim_core.age.years.one")
                : Component.translatable("farmsim_core.age.years.other", years);
    }

    private static Component recovery(PriceInfo info) {
        if (Double.isInfinite(info.daysToFull())) {
            return detail("farmsim_core.tooltip.recovery.never");
        }
        if (info.belowAlmostFull()) {
            return detail("farmsim_core.tooltip.recovery.almost", PriceFormat.inDays(info.daysTo95()));
        }
        return detail("farmsim_core.tooltip.recovery.full", PriceFormat.inDays(info.daysToFull()));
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

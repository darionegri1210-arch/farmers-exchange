package it.g4l1le07.farmsim.price;

import it.g4l1le07.farmsim.config.FarmSimClientConfig.PriceStyle;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Prices written in coins. Numismatics adds its six coin icons to the default font of the game
 * ({@code assets/minecraft/font/default.json}, characters U+F011 to U+F016): with it installed a
 * price can carry the icons in any text, tooltips and chat alike. Without it, the coin names.
 */
final class CoinText {
    /** The font characters of Numismatics, by coin item. */
    private static final Map<String, String> ICONS = Map.of(
            "numismatics:spur", "",
            "numismatics:bevel", "",
            "numismatics:sprocket", "",
            "numismatics:cog", "",
            "numismatics:crown", "",
            "numismatics:sun", "");

    private CoinText() {
    }

    /**
     * @param coins the coins, smallest first; not empty
     * @param units the price in units of the selling mod
     */
    static MutableComponent of(List<CurrencyUnit> coins, double units, PriceStyle style, PriceFormat format) {
        CurrencyUnit smallest = coins.getFirst();
        long amount = Math.round(units / smallest.value());
        if (style == PriceStyle.NUMBER || amount == 0) {
            return withCoin(format.whole(amount), smallest);
        }
        long[] values = new long[coins.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = Math.max(1, Math.round((double) coins.get(i).value() / smallest.value()));
        }
        long[] counts = CoinSplit.split(amount, values);
        MutableComponent text = Component.empty();
        boolean first = true;
        for (int i = counts.length - 1; i >= 0; i--) {
            if (counts[i] == 0) {
                continue;
            }
            if (!first) {
                text.append(icon(smallest) == null ? ", " : " ");
            }
            text.append(withCoin(format.whole(counts[i]), coins.get(i)));
            first = false;
        }
        return text;
    }

    /** "43" and the coin: its icon right after the number, or " Spur". */
    private static MutableComponent withCoin(String number, CurrencyUnit coin) {
        String icon = icon(coin);
        if (icon == null) {
            return Component.translatable("farmsim_core.price", number, coin.item().getDescription());
        }
        // The icons are coloured pictures: white keeps the colour of the text around them off them.
        return Component.literal(number).append(Component.literal(icon).withStyle(ChatFormatting.WHITE));
    }

    @Nullable
    private static String icon(CurrencyUnit coin) {
        if (!ModList.get().isLoaded("numismatics")) {
            return null;
        }
        return ICONS.get(BuiltInRegistries.ITEM.getKey(coin.item()).toString());
    }
}

package it.g4l1le07.farmersexchange.price;

import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Prices written as one number in the smallest coin. Numismatics adds its six coin icons to the
 * default font of the game ({@code assets/minecraft/font/default.json}, characters U+F011 to
 * U+F016): with it installed a price can carry the icon in any text, tooltips and chat alike.
 * Without it, the name of the coin.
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

    /** "43" and the coin: its icon right after the number, or " Spur". */
    static MutableComponent of(String number, CurrencyUnit coin) {
        String icon = icon(coin);
        if (icon == null) {
            return Component.translatable("farmers_exchange.price", number, coin.item().getDescription());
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

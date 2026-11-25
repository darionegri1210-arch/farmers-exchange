package it.g4l1le07.farmersexchange.compat.sellingbin;

import com.wdiscute.sellingbin.bin.SellingBinBlockEntity;
import it.g4l1le07.farmersexchange.aging.AgePricing;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.season.SeasonPricing;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Called from the mixin in the Selling Bin. Kept out of the mixin package on purpose. */
public final class SellingBinHooks {
    private static volatile boolean confirmed;

    private SellingBinHooks() {
    }

    /**
     * The bin is about to add the value of one piece to its stored value. Returns the stored
     * value it should end up with: the old one plus what the market pays for that piece. The
     * sale is recorded here, exactly once per piece.
     *
     * @param requested the stored value the bin wanted to write: old value + base value of a piece
     */
    public static int storedValueAfterSale(SellingBinBlockEntity bin, int requested) {
        if (!confirmed) {
            confirmed = true;
            HookStatus.confirm(HookStatus.SELLING_BIN_SELL);
        }
        int before = bin.storedValue;
        int basePrice = requested - before;
        Level level = bin.getLevel();
        if (basePrice <= 0 || level == null || level.isClientSide()) {
            return requested;
        }
        // The piece is still in the slot: the bin shrinks the stack right after this write.
        ItemStack selling = bin.getItem(0);
        if (selling.isEmpty()) {
            return requested;
        }
        // The bin's value is the in-season price of a young piece: season and age come first.
        int paid = MarketManager.get().sellPiece(selling, AgePricing.apply(selling, level, SeasonPricing.apply(selling, basePrice)));
        return (int) Math.min((long) before + paid, Integer.MAX_VALUE);
    }

    /**
     * Called by the bin mixin for the tooltip on the arrow: the stored value as one price, in the
     * style of the tooltips. Null keeps the original list (should anything go wrong).
     */
    @Nullable
    public static List<Component> storedLines(int storedValue) {
        try {
            return List.of(Component.translatable("farmers_exchange.bin.stored",
                    PriceFormat.PLAYERS.price(storedValue).withStyle(ChatFormatting.GOLD)));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }
}

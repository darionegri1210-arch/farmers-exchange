package it.g4l1le07.farmersexchange.mixin.sellingbin;

import com.wdiscute.sellingbin.bin.Currency;
import it.g4l1le07.farmersexchange.compat.sellingbin.SellingBinHooks;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The tooltip on the arrow of the Selling Bin: one line, "Stored: 78", instead of the stored value
 * written in every currency with decimals. Only the bin screen asks for it.
 */
@Mixin(value = Currency.class, remap = false)
public abstract class CurrencyMixin {
    @Inject(method = "getListOfCurrenciesFromValue", at = @At("HEAD"), cancellable = true, require = 0)
    private static void farmersexchange$storedLine(List<Currency> currencies, int progressAvailable, boolean addCurrenciesText,
                                           CallbackInfoReturnable<List<Component>> callback) {
        List<Component> lines = SellingBinHooks.storedLines(progressAvailable);
        if (lines != null) {
            callback.setReturnValue(lines);
        }
    }
}

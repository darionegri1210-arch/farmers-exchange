package it.g4l1le07.farmsim.mixin.sellingbin;

import com.wdiscute.sellingbin.bin.SellingBinBlockEntity;
import it.g4l1le07.farmsim.compat.sellingbin.SellingBinHooks;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The Selling Bin works out the value of an item once per {@code sell} call and then adds it to
 * {@code storedValue} for every piece of the stack. That addition is the only place where a real
 * sale happens, one piece at a time: button "sell one", button "sell all" and auto-sell all go
 * through it, and nothing else does (tooltips, JEI, slot checks and hoppers only ask for the
 * value). So this is where the market price of the piece replaces the fixed one.
 *
 * <p>Applied only if the bin still has this exact shape, see FarmSimMixinPlugin.
 */
@Mixin(value = SellingBinBlockEntity.class, remap = false)
public abstract class SellingBinBlockEntityMixin {
    @Redirect(
            method = "sell",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/wdiscute/sellingbin/bin/SellingBinBlockEntity;storedValue:I",
                    opcode = Opcodes.PUTFIELD),
            require = 0)
    private void farmsim$applySaturation(SellingBinBlockEntity bin, int storedValue) {
        bin.storedValue = SellingBinHooks.storedValueAfterSale(bin, storedValue);
    }
}

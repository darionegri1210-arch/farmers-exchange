package it.g4l1le07.farmersexchange.mixin.sellingbin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.wdiscute.sellingbin.bin.SellingBinBlockEntity;
import it.g4l1le07.farmersexchange.compat.sellingbin.SellingBinHooks;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The Selling Bin works out the value of an item once per {@code sell} call and then adds it to
 * {@code storedValue} for every piece of the stack. That addition is the only place where a real
 * sale happens, one piece at a time: button "sell one", button "sell all" and auto-sell all go
 * through it, and nothing else does (tooltips, JEI, slot checks and hoppers only ask for the
 * value). So this is where the market price of the piece replaces the fixed one.
 *
 * <p>A {@code @WrapOperation} (MixinExtras, shipped with NeoForge) rather than a
 * {@code @Redirect}: if another mod wraps the same write, the two run one inside the other
 * instead of clashing. Applied only if the bin still has this exact shape, see
 * FarmersExchangeMixinPlugin.
 */
@Mixin(value = SellingBinBlockEntity.class, remap = false)
public abstract class SellingBinBlockEntityMixin {
    @WrapOperation(
            method = "sell",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/wdiscute/sellingbin/bin/SellingBinBlockEntity;storedValue:I",
                    opcode = Opcodes.PUTFIELD),
            require = 0)
    private void farmersexchange$applySaturation(SellingBinBlockEntity bin, int storedValue, Operation<Void> original) {
        original.call(bin, SellingBinHooks.storedValueAfterSale(bin, storedValue));
    }
}

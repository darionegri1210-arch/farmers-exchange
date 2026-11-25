package it.g4l1le07.farmersexchange.mixin.ffb;

import it.g4l1le07.farmersexchange.compat.ffb.FfbMarketHooks;
import net.blay09.mods.farmingforblockheads.FarmingForBlockheads;
import net.blay09.mods.farmingforblockheads.api.Payment;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The price of a market offer paid in coins, written as a value ("512" with the coin icon)
 * instead of "2x Cog". The market screen, the offer tooltip and JEI all ask this method.
 */
@Mixin(value = FarmingForBlockheads.class, remap = false)
public abstract class FarmingForBlockheadsMixin {
    @Inject(method = "getDefaultPaymentComponent", at = @At("HEAD"), cancellable = true, require = 0)
    private static void farmersexchange$priceByValue(Payment payment, CallbackInfoReturnable<Component> callback) {
        Component text = FfbMarketHooks.paymentText(payment);
        if (text != null) {
            callback.setReturnValue(text);
        }
    }
}

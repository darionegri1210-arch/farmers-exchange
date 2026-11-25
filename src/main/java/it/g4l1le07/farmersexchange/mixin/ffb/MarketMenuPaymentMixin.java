package it.g4l1le07.farmersexchange.mixin.ffb;

import it.g4l1le07.farmersexchange.compat.ffb.FfbMarketHooks;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Payment by value on the market of Farming for Blockheads. {@code onItemBought()} runs when the
 * bought item leaves the basket, by any way: for offers paid in coins the money is taken here by
 * value, with the change, instead of the coins of the offer from the payment slot.
 *
 * <p>The mixin plugin checks the method before this goes in. Without it, offers keep the rule of
 * the market and {@code isReadyToBuy()} asks for the exact coins again: never a purchase for less.
 */
@Mixin(value = MarketMenu.class, remap = false)
public abstract class MarketMenuPaymentMixin {
    @Shadow
    @Final
    private Player player;

    @Inject(method = "onItemBought", at = @At("HEAD"), cancellable = true, require = 0)
    private void farmersexchange$chargeByValue(CallbackInfo callback) {
        if (FfbMarketHooks.chargeSelected((MarketMenu) (Object) this, player)) {
            callback.cancel();
        }
    }
}

package it.g4l1le07.farmersexchange.mixin.ffb;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import it.g4l1le07.farmersexchange.compat.ffb.FfbMarketHooks;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Licenses and payment by value on the market of Farming for Blockheads. {@code isReadyToBuy()} is
 * the one check behind every way of taking the bought item out of the basket (click, shift-click,
 * number keys, drop key, double click): when it says no, the offer can still be selected and shows
 * its price, but the item stays in the basket. For offers paid in coins the answer is "the money
 * at hand pays the value" instead of "the exact coins are in the payment slot" (see
 * {@link it.g4l1le07.farmersexchange.compat.ffb.MarketPayment}).
 *
 * <p>Runs on both sides. The server decides; the client says no as well, so that it does not show
 * a purchase the server would undo, and the market draws its own "cannot buy" mark.
 */
@Mixin(value = MarketMenu.class, remap = false)
public abstract class MarketMenuMixin {
    @Shadow
    @Final
    private Player player;

    @ModifyReturnValue(method = "isReadyToBuy", at = @At("RETURN"), require = 0)
    private boolean farmersexchange$readyToBuy(boolean ready) {
        return FfbMarketHooks.readyToBuy((MarketMenu) (Object) this, player, ready);
    }
}

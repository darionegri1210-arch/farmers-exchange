package it.g4l1le07.farmersexchange.mixin.ffb;

import it.g4l1le07.farmersexchange.compat.ffb.MarketPayment;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks where a click on the market of Farming for Blockheads starts and ends. A shift-click
 * repeats the purchase inside one {@code clicked()} call: knowing that, the payment by value lets
 * it go on only with the coins of the payment slot, as the market does by itself.
 *
 * <p>Changes nothing in the method. Without this hook payment by value stays off.
 */
@Mixin(value = MarketMenu.class, remap = false)
public abstract class MarketMenuClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), require = 0)
    private void farmersexchange$clickStarts(int slot, int button, ClickType type, Player player, CallbackInfo callback) {
        MarketPayment.clickStarts((MarketMenu) (Object) this);
    }

    @Inject(method = "clicked", at = @At("RETURN"), require = 0)
    private void farmersexchange$clickEnds(int slot, int button, ClickType type, Player player, CallbackInfo callback) {
        MarketPayment.clickEnds((MarketMenu) (Object) this);
    }
}

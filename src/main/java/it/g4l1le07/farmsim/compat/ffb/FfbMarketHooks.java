package it.g4l1le07.farmsim.compat.ffb;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.data.MarketLicense;
import it.g4l1le07.farmsim.license.MarketLicenses;
import it.g4l1le07.farmsim.price.CurrencyUnit;
import it.g4l1le07.farmsim.price.PriceFormat;
import it.g4l1le07.farmsim.price.PriceSources;
import net.blay09.mods.farmingforblockheads.api.Payment;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * License checks on the offers of the Farming for Blockheads market. Offers are read as plain
 * recipes: only the menu class of the market is named here, and the mixin plugin checks it
 * before the hook goes in.
 */
public final class FfbMarketHooks {
    private static volatile boolean failureLogged;

    private FfbMarketHooks() {
    }

    /**
     * Called by the market mixin from {@code MarketMenu.isReadyToBuy()}: false when the player
     * lacks the license the selected offer asks for.
     */
    public static boolean mayBuySelected(MarketMenu menu, Player player) {
        try {
            return missingLicense(player, menu.getSelectedRecipe()) == null;
        } catch (RuntimeException | LinkageError e) {
            // Better a market that refuses a purchase than one that hands out locked items.
            if (!failureLogged) {
                failureLogged = true;
                FarmSimCore.LOGGER.error("License check on the Farming for Blockheads market failed: purchases are refused", e);
            }
            return false;
        }
    }

    /**
     * What an offer paid in one kind of coin costs, as a value in the style of the tooltips
     * ("512" with the coin icon); null for anything else, which keeps the text of the market.
     */
    @Nullable
    public static Component paymentText(Payment payment) {
        try {
            CurrencyUnit coin = coinOf(payment);
            return coin == null ? null : PriceFormat.PLAYERS.price((double) coin.value() * payment.count());
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The coin a payment asks for, when it asks for exactly one kind of coin of the selling mod. */
    @Nullable
    static CurrencyUnit coinOf(Payment payment) {
        ItemStack[] items = payment.ingredient().getItems();
        if (items.length != 1) {
            return null;
        }
        for (CurrencyUnit coin : PriceSources.coins()) {
            if (coin.item() == items[0].getItem()) {
                return coin;
            }
        }
        return null;
    }

    /** License the player lacks to buy what the offer sells, or null when the player may buy it. */
    @Nullable
    public static MarketLicense missingLicense(Player player, @Nullable RecipeHolder<?> offer) {
        if (offer == null) {
            return null;
        }
        return MarketLicenses.missing(player, offer.value().getResultItem(player.level().registryAccess()));
    }
}

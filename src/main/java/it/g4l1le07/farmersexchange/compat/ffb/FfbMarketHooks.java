package it.g4l1le07.farmersexchange.compat.ffb;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.data.MarketLicense;
import it.g4l1le07.farmersexchange.license.LicenseItems;
import it.g4l1le07.farmersexchange.license.MarketLicenses;
import it.g4l1le07.farmersexchange.price.CurrencyUnit;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.price.PriceSources;
import net.blay09.mods.farmingforblockheads.api.Payment;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.blay09.mods.farmingforblockheads.recipe.MarketRecipe;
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
    private static volatile boolean chargeFailureLogged;

    private FfbMarketHooks() {
    }

    /**
     * Called by the market mixin from {@code MarketMenu.isReadyToBuy()}: false when the player
     * lacks the license the selected offer asks for; for an offer paid in coins, whether the money
     * at hand pays its value; otherwise what the market says.
     *
     * @param marketSays the answer of the market itself
     */
    public static boolean readyToBuy(MarketMenu menu, Player player, boolean marketSays) {
        try {
            if (lockOf(player, menu.getSelectedRecipe()) != null) {
                return false;
            }
            long price = MarketPayment.price(menu, player);
            return price < 0 ? marketSays : MarketPayment.canPay(menu, player, price);
        } catch (RuntimeException | LinkageError e) {
            // Better a market that refuses a purchase than one that hands out locked or unpaid items.
            if (!failureLogged) {
                failureLogged = true;
                FarmersExchange.LOGGER.error("Purchase check on the Farming for Blockheads market failed: purchases are refused", e);
            }
            return false;
        }
    }

    /**
     * Called by the payment mixin from {@code MarketMenu.onItemBought()}: for an offer paid in
     * coins, takes its value from the player (server side) and refills the basket. True when the
     * market must not take the coins of the offer itself.
     */
    public static boolean chargeSelected(MarketMenu menu, Player player) {
        long price;
        try {
            price = MarketPayment.price(menu, player);
        } catch (RuntimeException | LinkageError e) {
            logChargeFailure(e);
            return false;
        }
        if (!player.level().isClientSide()) {
            grantBoughtLicense(menu, player);
        }
        if (price < 0) {
            return false;
        }
        try {
            if (!player.level().isClientSide()) {
                MarketPayment.charge(menu, player, price);
            }
            menu.slotsChanged(menu.getSlot(MarketPayment.PAYMENT_SLOT).container);
        } catch (RuntimeException | LinkageError e) {
            // The item is already out of the basket: letting the market take its coins too could
            // take them twice.
            logChargeFailure(e);
        }
        return true;
    }

    /** A license item leaving the basket: its stage now, the item away at the end of the tick. */
    private static void grantBoughtLicense(MarketMenu menu, Player player) {
        try {
            RecipeHolder<MarketRecipe> offer = menu.getSelectedRecipe();
            if (offer != null) {
                LicenseItems.bought(player, offer.value().getResultItem(player.level().registryAccess()));
            }
        } catch (RuntimeException | LinkageError e) {
            logChargeFailure(e);
        }
    }

    private static void logChargeFailure(Throwable e) {
        if (!chargeFailureLogged) {
            chargeFailureLogged = true;
            FarmersExchange.LOGGER.error("Payment by value on the Farming for Blockheads market failed", e);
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

    /** Why the player cannot buy what the offer sells (license missing, license item owned), or null. */
    @Nullable
    public static Component lockOf(Player player, @Nullable RecipeHolder<?> offer) {
        if (offer == null) {
            return null;
        }
        return MarketLicenses.lock(player, offer.value().getResultItem(player.level().registryAccess()));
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

package it.g4l1le07.farmsim.compat.ffb;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.data.MarketLicense;
import it.g4l1le07.farmsim.license.MarketLicenses;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.world.entity.player.Player;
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

    /** License the player lacks to buy what the offer sells, or null when the player may buy it. */
    @Nullable
    public static MarketLicense missingLicense(Player player, @Nullable RecipeHolder<?> offer) {
        if (offer == null) {
            return null;
        }
        return MarketLicenses.missing(player, offer.value().getResultItem(player.level().registryAccess()));
    }
}

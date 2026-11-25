package it.g4l1le07.farmersexchange.client;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.config.FarmersExchangeClientConfig;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import it.g4l1le07.farmersexchange.market.MarketDirectory.Market;
import it.g4l1le07.farmersexchange.market.MarketNames;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.price.PriceInfo;
import it.g4l1le07.farmersexchange.price.PriceLines;
import it.g4l1le07.farmersexchange.price.PriceSources;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Adds the selling price to the tooltip of every item that can be sold, right below its name
 * (where the Selling Bin used to put its own price line).
 */
public final class PriceTooltip {
    /** The "Age: N" line of Vinery: our price line already says the age. */
    private static final String VINERY_AGE_KEY = "tooltip.vinery.age";

    private static boolean failureLogged;

    private PriceTooltip() {
    }

    public static void onItemTooltip(ItemTooltipEvent event) {
        try {
            addPriceLines(event);
        } catch (RuntimeException e) {
            // Prices come from other mods' data and code: a tooltip must never crash the game.
            if (!failureLogged) {
                failureLogged = true;
                FarmersExchange.LOGGER.error("Could not add the price to the tooltip of {}; further failures are not logged",
                        event.getItemStack().getItem(), e);
            }
        }
    }

    private static void addPriceLines(ItemTooltipEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        // Some mods build tooltips for search indexes on worker threads: prices are not for them.
        if (!minecraft.isSameThread()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        boolean details = Screen.hasShiftDown();
        if (!details && FarmersExchangeClientConfig.tooltipMode() == FarmersExchangeClientConfig.TooltipMode.SHIFT) {
            return;
        }
        int basePrice = PriceSources.basePrice(stack);
        if (basePrice <= 0) {
            return;
        }

        FarmSeason season = FarmersExchangeAPI.isSeasonKnown() ? FarmersExchangeAPI.getSeason() : null;
        PriceInfo info = ClientMarket.priceInfo(stack, basePrice, season);
        Component sharedWith = null;
        if (details) {
            Market market = ClientMarket.market(stack.getItem());
            if (MarketNames.isShared(market)) {
                sharedWith = MarketNames.of(market);
            }
        }
        PriceFormat format = PriceFormat.PLAYERS;

        List<Component> tooltip = event.getToolTip();
        if (info.age() != null) {
            removeVineryAge(tooltip);
        }
        tooltip.addAll(Math.min(1, tooltip.size()), PriceLines.build(info, details, format, sharedWith));
    }

    /**
     * Takes out "Age: N" of Vinery with the blank lines Vinery puts around it (effect, blank, age,
     * blank, days left): the effect is then followed by "Days Left to Improve Quality".
     */
    private static void removeVineryAge(List<Component> tooltip) {
        for (int i = 0; i < tooltip.size(); i++) {
            if (tooltip.get(i).getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(VINERY_AGE_KEY)) {
                tooltip.remove(i);
                if (i < tooltip.size() && tooltip.get(i).getString().isEmpty()) {
                    tooltip.remove(i);
                }
                if (i > 0 && tooltip.get(i - 1).getString().isEmpty()) {
                    tooltip.remove(i - 1);
                }
                return;
            }
        }
    }
}

package it.g4l1le07.farmsim.client;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.api.FarmSeason;
import it.g4l1le07.farmsim.api.FarmSimAPI;
import it.g4l1le07.farmsim.config.FarmSimClientConfig;
import it.g4l1le07.farmsim.market.ClientMarket;
import it.g4l1le07.farmsim.market.MarketDirectory.Market;
import it.g4l1le07.farmsim.market.MarketNames;
import it.g4l1le07.farmsim.price.PriceFormat;
import it.g4l1le07.farmsim.price.PriceInfo;
import it.g4l1le07.farmsim.price.PriceLines;
import it.g4l1le07.farmsim.price.PriceSources;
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

    /**
     * Temporary, for the screenshots of the two price styles (plan, section 13): shows the Shift
     * lines without Shift. Set from a test script only; goes away with the style option.
     */
    public static volatile boolean previewDetails;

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
                FarmSimCore.LOGGER.error("Could not add the price to the tooltip of {}; further failures are not logged",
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
        boolean details = Screen.hasShiftDown() || previewDetails;
        if (!details && FarmSimClientConfig.tooltipMode() == FarmSimClientConfig.TooltipMode.SHIFT) {
            return;
        }
        int basePrice = PriceSources.basePrice(stack);
        if (basePrice <= 0) {
            return;
        }

        FarmSeason season = FarmSimAPI.isSeasonKnown() ? FarmSimAPI.getSeason() : null;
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

    /** Takes out "Age: N" of Vinery, and one of the two blank lines around it if both are there. */
    private static void removeVineryAge(List<Component> tooltip) {
        for (int i = 0; i < tooltip.size(); i++) {
            if (tooltip.get(i).getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(VINERY_AGE_KEY)) {
                tooltip.remove(i);
                if (i > 0 && i < tooltip.size() && tooltip.get(i - 1).getString().isEmpty() && tooltip.get(i).getString().isEmpty()) {
                    tooltip.remove(i);
                }
                return;
            }
        }
    }
}

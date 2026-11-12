package it.g4l1le07.farmsim.compat.ffb.client;

import com.mojang.blaze3d.systems.RenderSystem;
import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.compat.ffb.FfbMarketHooks;
import it.g4l1le07.farmsim.data.MarketLicense;
import net.blay09.mods.farmingforblockheads.client.gui.screen.MarketScreen;
import net.blay09.mods.farmingforblockheads.menu.MarketBasketSlot;
import net.blay09.mods.farmingforblockheads.menu.MarketListingSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Locks on the market of Farming for Blockheads: offers the player has no license for are dimmed
 * with a padlock, and their tooltip names the license. Only drawing: the server refuses the
 * purchase by itself.
 */
public final class MarketLockOverlay {
    private static final ResourceLocation LOCK = ResourceLocation.fromNamespaceAndPath(FarmSimCore.MOD_ID, "market/locked");
    private static final int LOCK_SIZE = 8;
    private static final int VEIL = 0x80000000;
    /** In front of the items and counts drawn in the slots (up to 300), behind a carried item (382 on). */
    private static final float DEPTH = 320;

    /** Set when a newer Farming for Blockheads no longer fits: the locks stop, the game goes on. */
    private static volatile boolean broken;

    private MarketLockOverlay() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ContainerScreenEvent.Render.Foreground.class, MarketLockOverlay::onForeground);
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, MarketLockOverlay::onTooltip);
    }

    private static void onForeground(ContainerScreenEvent.Render.Foreground event) {
        if (broken || !(event.getContainerScreen() instanceof MarketScreen screen)) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        // The pose already starts at the corner of the window, where slot positions count from.
        GuiGraphics graphics = event.getGuiGraphics();
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, DEPTH);
            for (Slot slot : screen.getMenu().slots) {
                if (slot instanceof MarketListingSlot listing && listing.isActive()
                        && FfbMarketHooks.missingLicense(player, listing.getRecipe()) != null) {
                    graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, VEIL);
                    // fill() is drawn at once and turns blending off again; the sprite needs it on
                    RenderSystem.enableBlend();
                    graphics.blitSprite(LOCK, slot.x + 16 - LOCK_SIZE, slot.y, LOCK_SIZE, LOCK_SIZE);
                    RenderSystem.disableBlend();
                }
            }
        } catch (RuntimeException | LinkageError e) {
            stop(e);
        } finally {
            graphics.pose().popPose();
        }
    }

    private static void onTooltip(ItemTooltipEvent event) {
        Player player = event.getEntity();
        if (broken || player == null || !(Minecraft.getInstance().screen instanceof MarketScreen screen)) {
            return;
        }
        try {
            // Only the tooltip of the hovered offer or of the basket, not of the player's own items.
            Slot slot = screen.getSlotUnderMouse();
            if (slot == null || slot.getItem() != event.getItemStack()) {
                return;
            }
            RecipeHolder<?> offer = null;
            if (slot instanceof MarketListingSlot listing) {
                offer = listing.getRecipe();
            } else if (slot instanceof MarketBasketSlot) {
                offer = screen.getMenu().getSelectedRecipe();
            }
            MarketLicense missing = FfbMarketHooks.missingLicense(player, offer);
            if (missing != null) {
                event.getToolTip().add(Component.translatable("farmsim_core.market.license_required", missing.displayName())
                        .withStyle(ChatFormatting.RED));
            }
        } catch (RuntimeException | LinkageError e) {
            stop(e);
        }
    }

    private static void stop(Throwable e) {
        if (!broken) {
            broken = true;
            FarmSimCore.LOGGER.error("Market locks of Farming for Blockheads switched off: this version does not fit. "
                    + "The server still refuses what needs a license.", e);
        }
    }
}

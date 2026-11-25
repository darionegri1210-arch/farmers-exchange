package it.g4l1le07.farmersexchange.license;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.compat.kubejs.KubeJsStages;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.data.LicenseGrant;
import it.g4l1le07.farmersexchange.network.SyncedLicenses;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Items that are licenses ({@code farmers_exchange:license_grant} data map). Bought on the market,
 * the stage comes at once and the item goes away at the end of the tick, wherever the click put it
 * (cursor, inventory, ground); obtained another way, a right click gives the stage and uses the
 * item up. Nobody gets a license twice, nor one whose required license is missing.
 */
public final class LicenseItems {
    /** Bought license items still to take away, server thread only. */
    private static final List<Bought> BOUGHT = new ArrayList<>();
    /** How far a license item thrown out of the basket can have gone in the same tick. */
    private static final double THROWN_REACH = 8;

    private LicenseItems() {
    }

    private record Bought(Player player, Item item) {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, LicenseItems::onRightClick);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> takeBoughtItems());
    }

    /** The license the stack is, or null. */
    @Nullable
    public static LicenseGrant grantOf(ItemStack stack) {
        return stack.isEmpty() ? null : FarmersExchangeDataMaps.grantOf(stack.getItem());
    }

    /**
     * Why the player cannot get this license now, or null when they can. A client that has not
     * heard from the server yet says nothing: the server decides anyway.
     */
    @Nullable
    public static Component refusal(Player player, LicenseGrant grant) {
        if (player.level().isClientSide() && !SyncedLicenses.known()) {
            return null;
        }
        if (MarketLicenses.owns(player, grant.stage())) {
            return Component.translatable("farmers_exchange.license.already_owned");
        }
        if (grant.requires().isPresent() && !MarketLicenses.owns(player, grant.requires().get())) {
            return Component.translatable("farmers_exchange.market.license_required", MarketLicenses.nameOf(grant.requires().get()));
        }
        return null;
    }

    /**
     * Called on the server when the market hands the item over: a license gives its stage now (so
     * a shift-click buys it once), and the item is taken away at the end of the tick.
     */
    public static void bought(Player player, ItemStack result) {
        LicenseGrant grant = grantOf(result);
        if (grant == null) {
            return;
        }
        KubeJsStages.add(player, grant.stage());
        BOUGHT.add(new Bought(player, result.getItem()));
    }

    /** A right click with a license item: the stage, or the reason why not. */
    public static InteractionResult use(Player player, ItemStack stack) {
        LicenseGrant grant = grantOf(stack);
        if (grant == null) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide()) {
            // The server decides and answers with a message.
            return InteractionResult.SUCCESS;
        }
        Component refusal = refusal(player, grant);
        if (refusal != null) {
            player.displayClientMessage(refusal.copy().withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        Component name = stack.getHoverName();
        KubeJsStages.add(player, grant.stage());
        stack.shrink(1);
        player.displayClientMessage(Component.translatable("farmers_exchange.license.activated", name).withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.CONSUME;
    }

    private static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        InteractionResult result = use(event.getEntity(), event.getItemStack());
        if (result != InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    /** End of the server tick: each bought license item goes away from where the click put it. */
    static void takeBoughtItems() {
        if (BOUGHT.isEmpty()) {
            return;
        }
        List<Bought> now = new ArrayList<>(BOUGHT);
        BOUGHT.clear();
        for (Bought bought : now) {
            if (!takeOne(bought.player(), bought.item())) {
                FarmersExchange.LOGGER.warn("A license item bought by {} was not found to take away: {}",
                        bought.player().getName().getString(), bought.item());
            }
        }
    }

    private static boolean takeOne(Player player, Item item) {
        AbstractContainerMenu menu = player.containerMenu;
        ItemStack carried = menu.getCarried();
        if (carried.is(item)) {
            carried.shrink(1);
            menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            return true;
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                stack.shrink(1);
                inventory.setChanged();
                return true;
            }
        }
        List<ItemEntity> thrown = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(THROWN_REACH),
                entity -> entity.getItem().is(item) && entity.getOwner() == player);
        if (!thrown.isEmpty()) {
            ItemEntity entity = thrown.getFirst();
            ItemStack stack = entity.getItem().copy();
            stack.shrink(1);
            if (stack.isEmpty()) {
                entity.discard();
            } else {
                entity.setItem(stack);
            }
            return true;
        }
        return false;
    }
}

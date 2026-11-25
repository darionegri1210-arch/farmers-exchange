package it.g4l1le07.farmersexchange.compat.ffb;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.network.SyncedLicenses;
import it.g4l1le07.farmersexchange.price.CoinPayment.Pile;
import it.g4l1le07.farmersexchange.price.CoinPayment.Plan;
import it.g4l1le07.farmersexchange.price.CoinPayment;
import it.g4l1le07.farmersexchange.price.CoinSplit;
import it.g4l1le07.farmersexchange.price.CurrencyUnit;
import it.g4l1le07.farmersexchange.price.PriceSources;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.blay09.mods.farmingforblockheads.api.Payment;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.blay09.mods.farmingforblockheads.recipe.MarketRecipe;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Offers of the Farming for Blockheads market paid in one kind of coin, paid by value: "2 cogs"
 * costs 128 spurs, and any coins of the selling mod worth that much pay it, with the change given
 * back. The money comes from the payment slot first, then from the inventory (smallest coin
 * first), then, if the server config allows it, from the bank.
 *
 * <p>Two hooks of the market menu: {@code isReadyToBuy()} asks {@link #canPay}, and
 * {@code onItemBought()} calls {@link #charge} instead of taking the coins of the offer from the
 * payment slot. Every way of taking the item out of the basket goes through both, in the same
 * click, on the server thread: the money checked is the money taken. Without the second hook the
 * market keeps its own rule (the exact coins in the payment slot).
 *
 * <p>A shift-click repeats the purchase as long as the market is ready. The first one pays with all
 * the money at hand; the following ones of the same click only with the coins of the payment slot,
 * as the market does by itself: nobody empties the bank with one click. A third hook, on
 * {@code clicked()}, tells where a click starts and ends; without it payment by value stays off.
 *
 * <p>The client runs the same check on what it knows (its inventory, the bank balance sent with
 * the licenses) and takes the coins from its own copy of the inventory, so that it does not show
 * purchases the server would refuse; only the server touches the bank and gives change, and what
 * it says replaces the guess of the client.
 */
public final class MarketPayment {
    /** Slot of the market menu where the player puts the payment. */
    public static final int PAYMENT_SLOT = 0;

    /** Menus handling a click now: true once something was bought in it. Client and server menus alike. */
    private static final Map<MarketMenu, Boolean> CLICKS = Collections.synchronizedMap(new WeakHashMap<>());

    @Nullable
    private static volatile MarketBank bank;

    private MarketPayment() {
    }

    /** The bank of this server, or null. Set when the compatibility starts; game tests put their own. */
    public static void setBank(@Nullable MarketBank newBank) {
        bank = newBank;
    }

    @Nullable
    public static MarketBank bank() {
        return bank;
    }

    /** Called by the click mixin when the menu starts handling a click. */
    public static void clickStarts(MarketMenu menu) {
        CLICKS.put(menu, false);
    }

    /** Called by the click mixin when the menu is done with a click. */
    public static void clickEnds(MarketMenu menu) {
        CLICKS.remove(menu);
    }

    /** The value of the selected offer in units, or -1 when the market's own rule applies. */
    public static long price(MarketMenu menu) {
        if (!HookStatus.get(HookStatus.FFB_PAYMENT_CHARGE).usable() || !HookStatus.get(HookStatus.FFB_CLICK).usable()) {
            return -1;
        }
        RecipeHolder<MarketRecipe> offer = menu.getSelectedRecipe();
        if (offer == null) {
            return -1;
        }
        Payment payment = offer.value().getPaymentOrDefault();
        CurrencyUnit coin = FfbMarketHooks.coinOf(payment);
        return coin == null ? -1 : (long) coin.value() * payment.count();
    }

    /**
     * The value of the selected offer for this player's side: a client that has not heard from
     * the server (a server without this mod never speaks) keeps the market's own rule, like the
     * server does.
     */
    public static long price(MarketMenu menu, Player player) {
        if (player.level().isClientSide() && !SyncedLicenses.known()) {
            return -1;
        }
        return price(menu);
    }

    /** True when the money at hand pays the price. */
    public static boolean canPay(MarketMenu menu, Player player, long price) {
        return plan(menu, player, price, sources(menu, player)) != null;
    }

    /**
     * Takes the price from the player and gives the change. Called right after the market said it
     * could be paid, on both sides: the client only takes the coins from its copy.
     */
    public static void charge(MarketMenu menu, Player player, long price) {
        boolean server = !player.level().isClientSide();
        List<Source> sources = sources(menu, player);
        Plan plan = plan(menu, player, price, sources);
        if (plan == null) {
            if (server) {
                // Cannot happen: the same thread checked the same money a moment ago.
                FarmersExchange.LOGGER.error("Farming for Blockheads market: {} took an offer of {} units without the money for it",
                        player.getName().getString(), price);
            }
            return;
        }
        CLICKS.replace(menu, true);
        long change = plan.change();
        if (server && plan.fromBank() > 0) {
            MarketBank current = bank;
            if (current == null || !current.withdraw(player, plan.fromBank())) {
                FarmersExchange.LOGGER.error("Farming for Blockheads market: the bank did not pay {} units for {}",
                        plan.fromBank(), player.getName().getString());
                change -= plan.fromBank();
            }
        }
        for (int i = 0; i < sources.size(); i++) {
            sources.get(i).stack().shrink(plan.taken()[i]);
        }
        menu.getSlot(PAYMENT_SLOT).setChanged();
        player.getInventory().setChanged();
        if (server) {
            giveChange(player, change);
        }
    }

    /** What the server tells the client about the bank: its balance when the market may use it, otherwise 0. */
    public static long bankBalanceForClient(Player player) {
        MarketBank current = bank;
        return current != null && FarmersExchangeConfig.payFromBank() ? current.balance(player) : 0;
    }

    /** True when this click already bought something: from here on only the payment slot pays. */
    private static boolean repeating(MarketMenu menu) {
        return Boolean.TRUE.equals(CLICKS.get(menu));
    }

    @Nullable
    private static Plan plan(MarketMenu menu, Player player, long price, List<Source> sources) {
        List<Pile> piles = new ArrayList<>(sources.size());
        for (Source source : sources) {
            piles.add(new Pile(source.value(), source.stack().getCount()));
        }
        long balance;
        long step;
        if (repeating(menu)) {
            balance = 0;
            step = 0;
        } else if (player.level().isClientSide()) {
            List<CurrencyUnit> coins = PriceSources.coins();
            balance = SyncedLicenses.bankBalance();
            step = coins.isEmpty() ? 0 : coins.getFirst().value();
        } else {
            MarketBank current = bank;
            boolean useBank = current != null && FarmersExchangeConfig.payFromBank();
            balance = useBank ? current.balance(player) : 0;
            step = useBank ? current.step() : 0;
        }
        return CoinPayment.plan(price, piles, balance, step);
    }

    /** A pile of coins: the live stack, and what one coin is worth. */
    private record Source(ItemStack stack, long value) {
    }

    /** The payment slot, then the inventory from the smallest coin up (not while a click repeats). */
    private static List<Source> sources(MarketMenu menu, Player player) {
        List<CurrencyUnit> coins = PriceSources.coins();
        List<Source> sources = new ArrayList<>();
        Slot payment = menu.getSlot(PAYMENT_SLOT);
        addIfCoin(sources, coins, payment.getItem());
        if (repeating(menu)) {
            return sources;
        }
        List<Source> pocket = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            addIfCoin(pocket, coins, stack);
        }
        pocket.sort(Comparator.comparingLong(Source::value));
        sources.addAll(pocket);
        return sources;
    }

    private static void addIfCoin(List<Source> sources, List<CurrencyUnit> coins, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        for (CurrencyUnit coin : coins) {
            if (stack.is(coin.item()) && coin.value() > 0) {
                sources.add(new Source(stack, coin.value()));
                return;
            }
        }
    }

    /** The change in the biggest coins, into the inventory; on the ground when it is full. */
    private static void giveChange(Player player, long change) {
        List<CurrencyUnit> coins = PriceSources.coins();
        if (change <= 0 || coins.isEmpty()) {
            return;
        }
        long smallest = coins.getFirst().value();
        long[] values = new long[coins.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = Math.max(1, coins.get(i).value() / smallest);
        }
        // Whole coins only: a remainder below the smallest coin cannot be paid back.
        long[] counts = CoinSplit.split(change / smallest, values);
        for (int i = counts.length - 1; i >= 0; i--) {
            long left = counts[i];
            while (left > 0) {
                ItemStack stack = new ItemStack(coins.get(i).item());
                int size = (int) Math.min(left, stack.getMaxStackSize());
                stack.setCount(size);
                player.getInventory().placeItemBackInInventory(stack);
                left -= size;
            }
        }
    }
}

package it.g4l1le07.farmersexchange.gametest;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.compat.ffb.MarketBank;
import it.g4l1le07.farmersexchange.compat.ffb.MarketPayment;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import java.util.List;
import java.util.Set;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Payment by value on a real market menu of Farming for Blockheads. Coins are those of the
 * built-in currency pack of the Selling Bin: emerald 100, block of emerald 900. The test offers:
 * a wooden hoe for 2 emeralds (no license), a stone hoe for 3 wheat (not coins: the market's own
 * rule).
 *
 * <p>Selecting an offer moves money the way the market does: the payment of the previous offer
 * back to the inventory, one coin of the new one from the inventory to the payment slot (the
 * whole stack with Shift). Money is therefore counted in both places.
 *
 * <p>Registered from {@link GameTestRegistration} only with Farming for Blockheads and the Selling
 * Bin: this class cannot even be loaded without them.
 */
@PrefixGameTestTemplate(false)
public final class MarketPaymentGameTests {
    private static final String NAMESPACE = FarmersExchange.MOD_ID;
    private static final ResourceLocation PRESET = id("test");
    private static final ResourceLocation FREE = id("market_test/free");
    private static final ResourceLocation BARTER = id("market_test/barter");
    private static final ResourceLocation LICENSE_PAPER = id("market_test/license_paper");
    private static final ResourceLocation LICENSE_BOOK = id("market_test/license_book");
    private static final int PAYMENT = MarketPayment.PAYMENT_SLOT;
    private static final int BASKET = 1;

    private MarketPaymentGameTests() {
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_hook")
    public static void theChargeHookIsInPlace(GameTestHelper helper) {
        HookStatus.State state = HookStatus.get(HookStatus.FFB_PAYMENT_CHARGE);
        helper.assertTrue(state == HookStatus.State.APPLIED, "payment hook on " + MarketMenu.class.getSimpleName() + ": " + state);
        HookStatus.State click = HookStatus.get(HookStatus.FFB_CLICK);
        helper.assertTrue(click == HookStatus.State.APPLIED, "click hook on " + MarketMenu.class.getSimpleName() + ": " + click);
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_change")
    public static void anyCoinsOfTheValuePayAndTheChangeComesBack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(Items.EMERALD_BLOCK));
        MarketMenu menu = openMarket(helper, player, FREE);
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().isEmpty(), "nothing in the payment slot");
        helper.assertTrue(menu.isReadyToBuy(), "a block of emerald (900) pays 2 emeralds (200)");

        menu.clicked(BASKET, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.WOODEN_HOE), "bought: " + menu.getCarried());
        expectMoney(helper, menu, player, 0, 7, "the block went, 7 emeralds of change came back");
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_order")
    public static void thePaymentSlotPaysFirst(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(Items.EMERALD, 4));
        MarketMenu menu = openMarket(helper, player, FREE);
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().getCount() == 1, "the market moved one emerald into the payment slot: "
                + menu.getSlot(PAYMENT).getItem());

        menu.clicked(BASKET, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.WOODEN_HOE), "bought: " + menu.getCarried());
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().isEmpty(), "the payment slot paid: " + menu.getSlot(PAYMENT).getItem());
        helper.assertTrue(count(player, Items.EMERALD) == 2, "the pocket kept its emeralds: " + count(player, Items.EMERALD));
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_short")
    public static void notEnoughMoneyBuysNothingAndTakesNothing(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(Items.EMERALD, 1));
        MarketMenu menu = openMarket(helper, player, FREE);
        Slot basket = menu.getSlot(BASKET);
        helper.assertTrue(!menu.isReadyToBuy(), "1 emerald for a price of 2");

        for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW)) {
            for (int button : new int[] {0, 1}) {
                menu.clicked(BASKET, button, click, player);
                helper.assertTrue(menu.getCarried().isEmpty(), click + " " + button + " put the item on the cursor");
                helper.assertTrue(basket.getItem().is(Items.WOODEN_HOE), click + " " + button + " emptied the basket");
            }
        }
        helper.assertTrue(player.getInventory().countItem(Items.WOODEN_HOE) == 0, "the hoe reached the inventory");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4)).isEmpty(),
                "something was thrown on the ground");
        expectMoney(helper, menu, player, 0, 1, "nothing must be paid");
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_shift")
    public static void shiftClickRepeatsOnlyWithThePaymentSlot(GameTestHelper helper) {
        // money in the pocket: one purchase, however much there is
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(Items.EMERALD_BLOCK));
        MarketMenu menu = openMarket(helper, player, FREE);
        menu.clicked(BASKET, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(count(player, Items.WOODEN_HOE) == 1, "from the pocket: " + count(player, Items.WOODEN_HOE) + " hoes");
        expectMoney(helper, menu, player, 0, 7, "after one hoe");
        helper.assertTrue(menu.isReadyToBuy(), "the next click can buy again");
        menu.clicked(BASKET, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(count(player, Items.WOODEN_HOE) == 2, "second click: " + count(player, Items.WOODEN_HOE) + " hoes");
        expectMoney(helper, menu, player, 0, 5, "after two hoes");

        // coins in the payment slot: as many as they pay, the pocket is not touched
        Player rich = helper.makeMockPlayer(GameType.SURVIVAL);
        rich.getInventory().add(new ItemStack(Items.EMERALD_BLOCK));
        MarketMenu richMenu = openMarket(helper, rich, FREE);
        richMenu.getSlot(PAYMENT).set(new ItemStack(Items.EMERALD, 7));
        richMenu.clicked(BASKET, 0, ClickType.QUICK_MOVE, rich);
        helper.assertTrue(count(rich, Items.WOODEN_HOE) == 3, "from the payment slot: " + count(rich, Items.WOODEN_HOE) + " hoes");
        expectMoney(helper, richMenu, rich, 1, 1, "7 emeralds pay three hoes, the block stays");
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_shift_bank")
    public static void shiftClickTakesOnePurchaseFromTheBank(GameTestHelper helper) {
        TestBank bank = new TestBank(5000);
        MarketBank before = MarketPayment.bank();
        boolean allowed = FarmersExchangeConfig.payFromBank();
        try {
            MarketPayment.setBank(bank);
            FarmersExchangeConfig.setPayFromBank(true);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            MarketMenu menu = openMarket(helper, player, FREE);
            menu.clicked(BASKET, 0, ClickType.QUICK_MOVE, player);
            helper.assertTrue(count(player, Items.WOODEN_HOE) == 1, "hoes: " + count(player, Items.WOODEN_HOE));
            helper.assertTrue(bank.balance == 4800, "one purchase from the bank: " + bank.balance);
        } finally {
            MarketPayment.setBank(before);
            FarmersExchangeConfig.setPayFromBank(allowed);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_bank")
    public static void theBankPaysWhatTheCoinsDoNotCover(GameTestHelper helper) {
        TestBank bank = new TestBank(1000);
        MarketBank before = MarketPayment.bank();
        boolean allowed = FarmersExchangeConfig.payFromBank();
        try {
            MarketPayment.setBank(bank);
            FarmersExchangeConfig.setPayFromBank(true);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.getInventory().add(new ItemStack(Items.EMERALD, 1));
            MarketMenu menu = openMarket(helper, player, FREE);
            helper.assertTrue(MarketPayment.bankBalanceForClient(player) == 1000, "balance for the client");
            helper.assertTrue(menu.isReadyToBuy(), "1 emerald and the bank pay 2");

            menu.clicked(BASKET, 0, ClickType.PICKUP, player);
            helper.assertTrue(menu.getCarried().is(Items.WOODEN_HOE), "bought: " + menu.getCarried());
            expectMoney(helper, menu, player, 0, 0, "the coins pay first");
            helper.assertTrue(bank.balance == 900, "the bank paid the rest: " + bank.balance);

            // switched off in the config: coins only
            menu.setCarried(ItemStack.EMPTY);
            FarmersExchangeConfig.setPayFromBank(false);
            helper.assertTrue(!menu.isReadyToBuy(), "the bank must not pay when the config says no");
            helper.assertTrue(MarketPayment.bankBalanceForClient(player) == 0, "nothing to tell the client");
        } finally {
            MarketPayment.setBank(before);
            FarmersExchangeConfig.setPayFromBank(allowed);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "payment_barter")
    public static void offersNotPaidInCoinsKeepTheRuleOfTheMarket(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(Items.WHEAT, 10));
        player.getInventory().add(new ItemStack(Items.EMERALD_BLOCK));
        MarketMenu menu = openMarket(helper, player, BARTER);
        helper.assertTrue(MarketPayment.price(menu) < 0, "wheat is not a coin");
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().getCount() == 1, "the market moved one wheat into the payment slot");
        helper.assertTrue(!menu.isReadyToBuy(), "wheat in the pocket does not pay: only the payment slot does");

        // a click with Shift on the offer moves the whole stack
        menu.selectMarketEntry(BARTER, true);
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().getCount() == 10, "10 wheat: " + menu.getSlot(PAYMENT).getItem());
        helper.assertTrue(menu.isReadyToBuy(), "wheat in the payment slot");

        menu.clicked(BASKET, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.STONE_HOE), "bought: " + menu.getCarried());
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().getCount() == 7, "paid 3 wheat: " + menu.getSlot(PAYMENT).getItem());
        expectMoney(helper, menu, player, 1, 0, "the coins are not touched");
        helper.succeed();
    }

    // ------------------------------------------------------------- license items

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "license_item_shift", timeoutTicks = 40)
    public static void aLicenseIsBoughtOnceAndTheItemGoesAway(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(Items.EMERALD_BLOCK));
        MarketMenu menu = openMarket(helper, player, LICENSE_PAPER);
        player.containerMenu = menu;
        helper.assertTrue(menu.isReadyToBuy(), "the farmer license is for sale");

        // shift-click repeats the purchase as long as the market is ready: the license stops it after one
        menu.clicked(BASKET, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(player.getTags().contains(LicenseItemGameTests.FARMER), "the stage comes at once");
        expectMoney(helper, menu, player, 0, 7, "one license paid");
        helper.assertTrue(!menu.isReadyToBuy(), "an owned license cannot be bought again");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(player.getInventory().countItem(Items.PAPER) == 0,
                    "the license item must go: " + player.getInventory().countItem(Items.PAPER));
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "license_item_cursor", timeoutTicks = 40)
    public static void aLicenseOnTheCursorGoesAwayToo(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(Items.EMERALD, 2));
        MarketMenu menu = openMarket(helper, player, LICENSE_BOOK);
        player.containerMenu = menu;
        helper.assertTrue(!menu.isReadyToBuy(), "the company license needs the farmer license first");

        player.addTag(LicenseItemGameTests.FARMER);
        helper.assertTrue(menu.isReadyToBuy(), "with the farmer license");
        menu.clicked(BASKET, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.BOOK), "bought: " + menu.getCarried());
        helper.assertTrue(player.getTags().contains(LicenseItemGameTests.COMPANY), "the stage comes at once");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(menu.getCarried().isEmpty(), "the license item must leave the cursor: " + menu.getCarried());
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ helpers

    /** A bank for the tests, in units: whole emeralds only. */
    private static final class TestBank implements MarketBank {
        long balance;

        TestBank(long balance) {
            this.balance = balance;
        }

        @Override
        public long balance(Player player) {
            return balance;
        }

        @Override
        public long step() {
            return 100;
        }

        @Override
        public boolean withdraw(Player player, long units) {
            if (units > balance || units % 100 != 0) {
                return false;
            }
            balance -= units;
            return true;
        }
    }

    private static MarketMenu openMarket(GameTestHelper helper, Player player, ResourceLocation offer) {
        // The test preset is unknown to the market: the menu takes it the way a server-enabled preset is taken.
        MarketMenu menu = new MarketMenu(0, player.getInventory(), helper.absolutePos(BlockPos.ZERO), Set.of(PRESET), Set.of());
        menu.selectMarketEntry(offer, false);
        helper.assertTrue(menu.getSelectedRecipe() != null && menu.getSelectedRecipe().id().equals(offer), "offer " + offer);
        return menu;
    }

    /** Coins in the inventory and in the payment slot. */
    private static void expectMoney(GameTestHelper helper, MarketMenu menu, Player player, int blocks, int emeralds, String when) {
        ItemStack slot = menu.getSlot(PAYMENT).getItem();
        int haveBlocks = count(player, Items.EMERALD_BLOCK) + (slot.is(Items.EMERALD_BLOCK) ? slot.getCount() : 0);
        int haveEmeralds = count(player, Items.EMERALD) + (slot.is(Items.EMERALD) ? slot.getCount() : 0);
        helper.assertTrue(haveBlocks == blocks && haveEmeralds == emeralds,
                when + ": " + haveBlocks + " blocks and " + haveEmeralds + " emeralds, expected " + blocks + " and " + emeralds);
    }

    private static int count(Player player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path);
    }
}

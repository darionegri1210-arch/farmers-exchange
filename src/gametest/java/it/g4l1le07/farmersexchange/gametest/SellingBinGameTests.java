package it.g4l1le07.farmersexchange.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.wdiscute.sellingbin.bin.Currency;
import com.wdiscute.sellingbin.bin.SellingBinBlockEntity;
import com.wdiscute.sellingbin.registry.SBBlocks;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.api.FarmSubSeason;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.price.CurrencyUnit;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.price.PriceInfo;
import it.g4l1le07.farmersexchange.price.PriceLines;
import it.g4l1le07.farmersexchange.price.PriceSources;
import java.util.Arrays;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A real Selling Bin from wd's Selling Bin, driven the way the game drives it: the two buttons
 * call {@code sell(false)} and {@code sell(true)}, auto-sell calls {@code sell(true)} from the
 * block ticker. Wheat is worth 25 in the test data pack, with a threshold of 64 and a minimum
 * of 0.5.
 *
 * <p>Registered from {@link GameTestRegistration} only when the Selling Bin is installed: this
 * class cannot even be loaded without it.
 */
@PrefixGameTestTemplate(false)
public final class SellingBinGameTests {
    private static final String NAMESPACE = FarmersExchange.MOD_ID;
    /** The bin faces north; its second half is placed one block east. */
    private static final BlockPos BIN = new BlockPos(0, 1, 1);
    private static final int WHEAT_VALUE = 25;

    private SellingBinGameTests() {
    }

    @GameTest(templateNamespace = NAMESPACE, template = "market", batch = "bin_hook")
    public static void theSellHookIsInPlace(GameTestHelper helper) {
        MarketManager.get().resetAll();
        SellingBinBlockEntity bin = placeBin(helper);
        HookStatus.State before = HookStatus.get(HookStatus.SELLING_BIN_SELL);
        helper.assertTrue(before.usable(), "sell hook before the first sale: " + before);

        bin.setItem(0, new ItemStack(Items.WHEAT, 1));
        bin.sell(false);
        HookStatus.State after = HookStatus.get(HookStatus.SELLING_BIN_SELL);
        helper.assertTrue(after == HookStatus.State.APPLIED, "sell hook after a sale: " + after);
        helper.assertTrue(MarketManager.get().view(Items.WHEAT).volume() == 1, "the sale must be recorded");
        MarketManager.get().resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "market", batch = "bin_one")
    public static void sellOnePaysTheQuotedPriceOfEachPiece(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        SellingBinBlockEntity bin = placeBin(helper);
        bin.setItem(0, new ItemStack(Items.WHEAT, 10));

        int[] paid = new int[5];
        for (int i = 0; i < paid.length; i++) {
            long quote = FarmersExchangeAPI.getSellPrice(new ItemStack(Items.WHEAT));
            int before = bin.getProgressAvailable();
            bin.sell(false);
            paid[i] = bin.getProgressAvailable() - before;
            helper.assertTrue(paid[i] == quote, "piece " + i + ": paid " + paid[i] + ", quoted " + quote);
        }
        // exact prices 25, 24.81, 24.62, 24.44, 24.26: the unpaid fraction moves to the next piece
        helper.assertTrue(Arrays.equals(paid, new int[] {25, 24, 25, 24, 25}), "paid " + Arrays.toString(paid));
        helper.assertTrue(bin.getItem(0).getCount() == 5, "wheat left in the bin: " + bin.getItem(0).getCount());
        helper.assertTrue(market.view(Items.WHEAT).volume() == 5, "volume " + market.view(Items.WHEAT).volume());
        market.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "market", batch = "bin_all")
    public static void sellAllLowersThePriceInsideTheStack(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        SellingBinBlockEntity bin = placeBin(helper);
        ItemStack stack = new ItemStack(Items.WHEAT, 64);
        bin.setItem(0, stack.copy());

        long quote = FarmersExchangeAPI.getSellPrice(stack);
        int before = bin.getProgressAvailable();
        bin.sell(true);
        int paid = bin.getProgressAvailable() - before;

        helper.assertTrue(paid == quote, "paid " + paid + ", quoted " + quote);
        // 64 pieces on a threshold of 64: about 85% of 64 x 25
        helper.assertTrue(paid < 64 * WHEAT_VALUE && paid > 1300 && paid < 1400, "paid " + paid);
        helper.assertTrue(bin.getItem(0).isEmpty(), "the bin must be empty");
        helper.assertTrue(market.view(Items.WHEAT).volume() == 64, "volume " + market.view(Items.WHEAT).volume());
        helper.assertTrue(Math.abs(market.multiplier(Items.WHEAT) - 0.75) < 1e-9, "multiplier " + market.multiplier(Items.WHEAT));

        // a second stack right after is worth less
        bin.setItem(0, stack.copy());
        int beforeSecond = bin.getProgressAvailable();
        bin.sell(true);
        int second = bin.getProgressAvailable() - beforeSecond;
        helper.assertTrue(second < paid, "second stack " + second + " must pay less than the first " + paid);
        market.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "market", batch = "bin_auto", timeoutTicks = 600)
    public static void hopperAndAutoSellPayTheSameAsTheQuote(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        SellingBinBlockEntity bin = placeBin(helper);
        bin.instaSell = true;
        ItemStack load = new ItemStack(Items.WHEAT, 20);
        long quote = FarmersExchangeAPI.getSellPrice(load);
        int before = bin.getProgressAvailable();

        helper.setBlock(BIN.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopper = helper.getBlockEntity(BIN.above());
        hopper.setItem(0, load.copy());

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hopper.isEmpty() && bin.getItem(0).isEmpty(), "still selling"))
                .thenExecute(() -> {
                    int paid = bin.getProgressAvailable() - before;
                    helper.assertTrue(paid == quote, "paid " + paid + ", quoted " + quote);
                    helper.assertTrue(paid < 20 * WHEAT_VALUE, "auto-sell must be saturated too: " + paid);
                    helper.assertTrue(market.view(Items.WHEAT).volume() == 20, "volume " + market.view(Items.WHEAT).volume());
                    market.resetAll();
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "market", batch = "bin_preview")
    public static void lookingAtPricesSellsNothing(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        MinecraftServer server = helper.getLevel().getServer();
        SellingBinBlockEntity bin = placeBin(helper);
        ItemStack wheat = new ItemStack(Items.WHEAT, 10);
        bin.setItem(0, wheat.copy());

        // everything the Selling Bin and this mod do with a price without selling
        helper.assertTrue(Currency.calculateValueFromSingleStack(wheat) == WHEAT_VALUE, "tooltip value");
        helper.assertTrue(Currency.calculateValueFromSingleStack(wheat, bin) == WHEAT_VALUE, "bin value");
        helper.assertTrue(bin.canPlaceItemThroughFace(0, wheat, Direction.UP), "a hopper may insert wheat");
        bin.update();
        bin.tick(); // auto-sell is off: must do nothing
        FarmersExchangeAPI.getBasePrice(wheat);
        FarmersExchangeAPI.getUnitSellPrice(wheat);
        FarmersExchangeAPI.getSellPrice(wheat);
        FarmersExchangeAPI.getSaturationMultiplier(wheat);
        market.quote(wheat, WHEAT_VALUE);
        market.view(Items.WHEAT);
        try {
            server.getCommands().getDispatcher().execute("exchange market", new CommandRecorder().source(server, Commands.LEVEL_ALL));
            server.getCommands().getDispatcher().execute("exchange market minecraft:wheat", new CommandRecorder().source(server, Commands.LEVEL_ALL));
        } catch (CommandSyntaxException e) {
            helper.fail("command failed: " + e.getMessage());
        }

        helper.assertTrue(market.view(Items.WHEAT).volume() == 0, "volume " + market.view(Items.WHEAT).volume());
        helper.assertTrue(market.saturated().isEmpty(), "no market may be saturated");
        helper.assertTrue(bin.getItem(0).getCount() == 10 && bin.getProgressAvailable() == 0, "the bin must be untouched");
        helper.succeed();
    }

    // ------------------------------------------------------------- what players read

    /**
     * Coins of the built-in currency pack of the Selling Bin, which the game test server enables:
     * an emerald is worth 100, a block of emerald 900.
     */
    private static void emeraldCoins(GameTestHelper helper) {
        List<CurrencyUnit> coins = PriceSources.coins();
        helper.assertTrue(coins.equals(List.of(new CurrencyUnit(Items.EMERALD, 100), new CurrencyUnit(Items.EMERALD_BLOCK, 900))),
                "coins of the test server: " + coins);
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "bin_stored")
    public static void theStoredValueIsOneLine(GameTestHelper helper) {
        emeraldCoins(helper);
        // what the screen of the bin asks for when the mouse is on its arrow
        List<Component> lines = Currency.getListOfCurrenciesFromValue(Currency.getCurrencies(), 7800, false);
        HookStatus.State state = HookStatus.get(HookStatus.SELLING_BIN_STORED);
        helper.assertTrue(state == HookStatus.State.APPLIED, "stored line hook: " + state);
        List<String> text = lines.stream().map(Component::getString).toList();
        helper.assertTrue(text.equals(List.of("Stored: 78 Emerald")), "stored lines: " + text);
        helper.succeed();
    }

    /**
     * The rule of docs/KUBEJS.md: the pack gives each product out_of_season_multiplier = price out
     * of season / price in season, and the bin pays its whole prices exactly. The four tiers of the
     * pack in the test data (summer products, 100 units = 1 emerald): 1 to 2, 2 to 3, 4 to 6 (with
     * the multiplier of the config, 1.5) and 16 to 25.
     */
    @GameTest(templateNamespace = NAMESPACE, template = "market", batch = "season_prices", timeoutTicks = 400)
    public static void outOfSeasonTheBinPaysThePricesOfThePack(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Item[] items = {Items.COOKIE, Items.BAKED_POTATO, Items.BREAD, Items.PUMPKIN_PIE};
        int[] inSeason = {100, 200, 400, 1600};
        int[] outOfSeason = {200, 300, 600, 2500};
        String[] shown = {"Sells for 2 Emerald each · out of season", "Sells for 3 Emerald each · out of season",
                "Sells for 6 Emerald each · out of season", "Sells for 25 Emerald each · out of season"};
        helper.startSequence()
                .thenExecute(() -> server.getCommands().performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), "season set mid_spring"))
                .thenWaitUntil(() -> helper.assertTrue(FarmersExchangeAPI.getSubSeason() == FarmSubSeason.MID_SPRING, "still not spring"))
                .thenExecute(() -> {
                    emeraldCoins(helper);
                    for (int i = 0; i < items.length; i++) {
                        expectSale(helper, items[i], outOfSeason[i], "out of season");
                        PriceInfo info = ClientMarket.priceInfo(new ItemStack(items[i]), FarmersExchangeAPI.getBasePrice(new ItemStack(items[i])),
                                FarmersExchangeAPI.getSeason());
                        String line = PriceLines.build(info, false, PriceFormat.PLAYERS, null).getFirst().getString();
                        helper.assertTrue(line.equals(shown[i]), items[i] + " tooltip: " + line);
                    }
                    helper.assertTrue(FarmersExchangeAPI.getSeasonMultiplier(new ItemStack(Items.BREAD)) == 1.5, "bread takes the config");
                })
                .thenExecute(() -> server.getCommands().performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), "season set mid_summer"))
                .thenWaitUntil(() -> helper.assertTrue(FarmersExchangeAPI.getSubSeason() == FarmSubSeason.MID_SUMMER, "still not summer"))
                .thenExecute(() -> {
                    for (int i = 0; i < items.length; i++) {
                        expectSale(helper, items[i], inSeason[i], "in season");
                    }
                    helper.assertTrue(FarmersExchangeAPI.getSeasonMultiplier(new ItemStack(Items.BREAD)) == 1, "bread in summer");
                    MarketManager.get().resetAll();
                })
                .thenSucceed();
    }

    /** One piece in a real bin at a fresh market: the bin must store exactly the expected price. */
    private static void expectSale(GameTestHelper helper, Item item, int expected, String when) {
        MarketManager.get().resetAll();
        SellingBinBlockEntity bin = placeBin(helper);
        ItemStack stack = new ItemStack(item);
        helper.assertTrue(FarmersExchangeAPI.getBasePrice(stack) == expected, item + " " + when + ": base price " + FarmersExchangeAPI.getBasePrice(stack));
        bin.setItem(0, stack.copy());
        int before = bin.getProgressAvailable();
        bin.sell(false);
        int paid = bin.getProgressAvailable() - before;
        helper.assertTrue(paid == expected, item + " " + when + ": paid " + paid + ", expected " + expected);
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "price_text")
    public static void pricesAreOneNumberInTheSmallestCoin(GameTestHelper helper) {
        emeraldCoins(helper);
        expectPrice(helper, 4300, "43 Emerald");
        expectPrice(helper, 1234500, "12,345 Emerald");
        expectPrice(helper, 20, "0 Emerald");
        expectPrice(helper, 50, "1 Emerald");
        PriceInfo dropped = new PriceInfo(100, 0.7, PriceInfo.SeasonState.UNKNOWN, List.of(), 1, 70, 1, 2);
        String line = PriceLines.build(dropped, false, PriceFormat.PLAYERS, null).getFirst().getString();
        helper.assertTrue(line.equals("Sells for 1 Emerald each · -30%"), "main line: " + line);
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "price_text")
    public static void theFullPriceIsLeftOutWhenItLooksTheSame(GameTestHelper helper) {
        emeraldCoins(helper);
        // wheat at 2 emeralds, 20% down: sells for 1.6, shown as 2 like the full price
        PriceInfo wheat = new PriceInfo(200, 0.8, PriceInfo.SeasonState.OUT_OF_SEASON, List.of(), 64, 10100, 6.5, 20);
        List<String> lines = PriceLines.build(wheat, true, PriceFormat.PLAYERS, null).stream().map(Component::getString).toList();
        helper.assertTrue(lines.equals(List.of(
                        "Sells for 2 Emerald each · out of season · -20%",
                        "  Market recovers to 95% in 7 days",
                        "  64 pieces: 101 Emerald")),
                "wheat: " + lines);

        // above 95%, and a market that never recovers
        PriceInfo almost = new PriceInfo(200, 0.97, PriceInfo.SeasonState.UNKNOWN, List.of(), 1, 194, 0, 2.5);
        String almostLine = PriceLines.build(almost, true, PriceFormat.PLAYERS, null).get(1).getString();
        helper.assertTrue(almostLine.equals("  Market recovers fully in 3 days"), "almost: " + almostLine);
        PriceInfo never = new PriceInfo(200, 0.8, PriceInfo.SeasonState.UNKNOWN, List.of(), 1, 160, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
        String neverLine = PriceLines.build(never, true, PriceFormat.PLAYERS, null).get(1).getString();
        helper.assertTrue(neverLine.equals("  Market does not recover"), "never: " + neverLine);

        // 8 against 10: the full price says something
        PriceInfo dearer = new PriceInfo(1000, 0.8, PriceInfo.SeasonState.UNKNOWN, List.of(), 1, 800, 6.5, 20);
        String fullLine = PriceLines.build(dearer, true, PriceFormat.PLAYERS, null).get(1).getString();
        helper.assertTrue(fullLine.equals("  Full price 10 Emerald · back to 95% in 7 days"), "full price: " + fullLine);
        helper.succeed();
    }

    private static void expectPrice(GameTestHelper helper, double units, String expected) {
        String shown = PriceFormat.PLAYERS.price(units).getString();
        helper.assertTrue(shown.equals(expected), units + " units: " + shown);
    }

    private static SellingBinBlockEntity placeBin(GameTestHelper helper) {
        helper.setBlock(BIN.below(), Blocks.STONE);
        helper.setBlock(BIN.below().east(), Blocks.STONE);
        helper.setBlock(BIN, SBBlocks.SELLING_BIN.get());
        SellingBinBlockEntity bin = helper.getBlockEntity(BIN);
        helper.assertTrue(bin.isCenter(), "the bin block entity must be the centre of the two-block bin");
        return bin;
    }
}

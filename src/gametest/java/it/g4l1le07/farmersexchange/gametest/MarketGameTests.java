package it.g4l1le07.farmersexchange.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.market.MarketDirectory.Market;
import it.g4l1le07.farmersexchange.market.MarketManager.MarketView;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.market.MarketNames;
import it.g4l1le07.farmersexchange.market.MarketSavedData;
import it.g4l1le07.farmersexchange.market.MarketState;
import it.g4l1le07.farmersexchange.market.SaturationParams;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The market on a real server, without the Selling Bin: sales come in through the public API.
 * The parameters are in {@code data/farmers_exchange/data_maps/item/saturation.json} of the gametest
 * resources. The market is one for the whole server, so every test has its own batch (batches
 * run one after the other) and starts from an empty market.
 */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarketGameTests {
    private static final double EPS = 1e-9;

    private MarketGameTests() {
    }

    @GameTest(template = "empty", batch = "market_data")
    public static void dataMapEntriesBecomeMarkets(GameTestHelper helper) {
        // every field given
        expectParams(helper, Items.WHEAT, 64, 0.5, 0.25);
        // fields left out, or no entry at all: the defaults of the config
        expectParams(helper, Items.SUGAR_CANE, 256, FarmersExchangeConfig.defaultMin(), FarmersExchangeConfig.defaultRecoveryPerDay());
        expectParams(helper, Items.STICK, FarmersExchangeConfig.defaultThreshold(), FarmersExchangeConfig.defaultMin(), FarmersExchangeConfig.defaultRecoveryPerDay());
        // item and tag entries are layered field by field: a field of the item beats the same field
        // of a tag, whichever comes first in the file; what the item leaves out comes from the tag.
        // cactus: item {threshold 10}, then tag {threshold 99, min 0.1}; 0.1 is lifted to the global floor
        expectParams(helper, Items.CACTUS, 10, FarmersExchangeConfig.globalMinMultiplier(), FarmersExchangeConfig.defaultRecoveryPerDay());
        // kelp: tag {threshold 77, recovery 0.1}, then item {threshold 7}
        expectParams(helper, Items.KELP, 7, FarmersExchangeConfig.defaultMin(), 0.1);
        // items only reached through a tag take the tag entry
        expectParams(helper, Items.BAMBOO, 99, FarmersExchangeConfig.globalMinMultiplier(), FarmersExchangeConfig.defaultRecoveryPerDay());
        expectParams(helper, Items.MELON_SLICE, 77, FarmersExchangeConfig.defaultMin(), 0.1);

        MarketManager market = MarketManager.get();
        helper.assertTrue(market.view(Items.GOLD_INGOT).market().params().exempt(), "a minimum of 1 must make the item exempt");

        Market roots = market.view(Items.BEETROOT).market();
        helper.assertTrue(roots.isGroup() && roots.name().equals("roots"), "beetroot market: " + roots.key());
        helper.assertTrue(roots.items().equals(List.of(Items.BEETROOT, Items.CARROT)), "items of the group: " + roots.items());
        helper.assertTrue(market.view(Items.CARROT).market().equals(roots), "carrot must be on the market of beetroot");
        helper.assertTrue(!market.view(Items.WHEAT).market().isGroup(), "wheat is a market of its own");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "market_sale")
    public static void aRecordedSaleLowersThePrice(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        ItemStack cocoa = new ItemStack(Items.COCOA_BEANS, 64); // threshold 32, minimum 0.5

        long quote = market.quote(cocoa, 100);
        long paid = FarmersExchangeAPI.recordSale(cocoa, 100);
        helper.assertTrue(paid == quote, "paid " + paid + ", quoted " + quote);
        helper.assertTrue(paid < 64 * 100 && paid > 32 * 100, "paid " + paid);

        MarketView view = market.view(Items.COCOA_BEANS);
        helper.assertTrue(Math.abs(view.volume() - 64) < EPS, "volume " + view.volume());
        helper.assertTrue(Math.abs(view.multiplier() - 2.0 / 3.0) < EPS, "multiplier " + view.multiplier());
        helper.assertTrue(FarmersExchangeAPI.getSaturationMultiplier(cocoa) == view.multiplier(), "API multiplier");
        helper.assertTrue(view.daysToAlmostFull() > 0 && view.daysToFull() > view.daysToAlmostFull(), "recovery days");
        helper.assertTrue(market.multiplier(Items.WHEAT) == 1, "other products must not move");

        // what players are told: only the saturated product
        Map<Item, Float> sync = market.syncSnapshot();
        helper.assertTrue(sync.size() == 1 && Math.abs(sync.get(Items.COCOA_BEANS) - 2f / 3f) < 1e-6, "sync snapshot " + sync);
        helper.assertTrue(market.saturated().size() == 1, "saturated markets");

        helper.assertTrue(market.reset(Items.COCOA_BEANS), "reset of a saturated market");
        helper.assertTrue(!market.reset(Items.COCOA_BEANS), "second reset has nothing to do");
        helper.assertTrue(market.multiplier(Items.COCOA_BEANS) == 1 && market.syncSnapshot().isEmpty(), "after the reset");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "market_group")
    public static void groupedProductsShareOneMarket(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();

        FarmersExchangeAPI.recordSale(new ItemStack(Items.BEETROOT, 20), 100);

        helper.assertTrue(Math.abs(market.view(Items.CARROT).volume() - 20) < EPS, "carrot volume " + market.view(Items.CARROT).volume());
        helper.assertTrue(market.multiplier(Items.CARROT) < 1 && market.multiplier(Items.CARROT) == market.multiplier(Items.BEETROOT),
                "both products must have dropped together");
        helper.assertTrue(market.syncSnapshot().keySet().equals(java.util.Set.of(Items.BEETROOT, Items.CARROT)), "sync " + market.syncSnapshot());
        helper.assertTrue(market.saturated().size() == 1, "one market for the two products");

        helper.assertTrue(market.reset(Items.CARROT), "reset through the other product");
        helper.assertTrue(market.multiplier(Items.BEETROOT) == 1, "beetroot after the reset");

        // the group goes by the name a data pack gave it (on one entry only), or by its id made readable
        String named = MarketNames.of(market.view(Items.CARROT).market()).getString();
        helper.assertTrue(named.equals("Root vegetables"), "group name: " + named);
        String unnamed = MarketNames.of(market.view(Items.GLOW_BERRIES).market()).getString();
        helper.assertTrue(unnamed.equals("Odd crops"), "group without a name: " + unnamed);
        String single = MarketNames.of(market.view(Items.WHEAT).market()).getString();
        helper.assertTrue(single.equals("Wheat"), "single product: " + single);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "market_exempt")
    public static void exemptAndWorthlessThingsLeaveNoTrace(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();

        helper.assertTrue(FarmersExchangeAPI.recordSale(new ItemStack(Items.GOLD_INGOT, 10), 100) == 1000, "exempt items pay the base price");
        helper.assertTrue(FarmersExchangeAPI.recordSale(new ItemStack(Items.STICK, 5), 0) == 0, "a price of 0 pays nothing");
        helper.assertTrue(FarmersExchangeAPI.recordSale(new ItemStack(Items.STICK, 5), -3) == 0, "a negative price pays nothing");
        helper.assertTrue(FarmersExchangeAPI.recordSale(new ItemStack(Items.STICK, 5)) == 0, "sticks have no base price");
        helper.assertTrue(FarmersExchangeAPI.recordSale(ItemStack.EMPTY, 100) == 0, "an empty stack pays nothing");
        helper.assertTrue(market.saturated().isEmpty() && market.syncSnapshot().isEmpty(), "nothing may be recorded");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "market_recovery", timeoutTicks = 200)
    public static void marketsRecoverWithTheDayTime(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        long start = overworld.getDayTime();
        double[] afterOneDay = new double[1];

        FarmersExchangeAPI.recordSale(new ItemStack(Items.SUGAR_CANE, 256), 100); // threshold 256, 25% a day
        helper.assertTrue(Math.abs(market.view(Items.SUGAR_CANE).volume() - 256) < EPS, "volume after the sale");

        helper.startSequence()
                .thenIdle(2)
                // one day forward: a quarter of the volume is gone
                .thenExecute(() -> overworld.setDayTime(overworld.getDayTime() + 24000))
                .thenIdle(3)
                .thenExecute(() -> {
                    afterOneDay[0] = market.view(Items.SUGAR_CANE).volume();
                    helper.assertTrue(Math.abs(afterOneDay[0] - 192) < 0.1, "volume after one day: " + afterOneDay[0]);
                    helper.assertTrue(Math.abs(market.multiplier(Items.SUGAR_CANE) - 0.786) < 0.001, "multiplier after one day");
                })
                // time set back: nothing happens, in either direction
                .thenExecute(() -> overworld.setDayTime(start))
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(market.view(Items.SUGAR_CANE).volume() == afterOneDay[0],
                        "volume after going back in time: " + market.view(Items.SUGAR_CANE).volume()))
                // a month forward: back to the full price for players, a trace of volume still there
                .thenExecute(() -> overworld.setDayTime(overworld.getDayTime() + 30 * 24000))
                .thenIdle(3)
                .thenExecute(() -> {
                    double volume = market.view(Items.SUGAR_CANE).volume();
                    helper.assertTrue(volume > 0 && volume < 0.1, "volume after a month: " + volume);
                    helper.assertTrue(market.multiplier(Items.SUGAR_CANE) > 0.999, "multiplier after a month");
                    helper.assertTrue(market.saturated().isEmpty() && market.syncSnapshot().isEmpty(),
                            "a recovered market is no longer listed or sent to players");
                })
                // another month: nothing worth remembering is left
                .thenExecute(() -> overworld.setDayTime(overworld.getDayTime() + 30 * 24000))
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(market.view(Items.SUGAR_CANE).volume() == 0 && market.multiplier(Items.SUGAR_CANE) == 1,
                            "the market must be forgotten after two months");
                    overworld.setDayTime(start);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "market_save")
    public static void theMarketSurvivesSavingAndLoading(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        MinecraftServer server = helper.getLevel().getServer();
        FarmersExchangeAPI.recordSale(new ItemStack(Items.WHEAT, 37), 25);
        FarmersExchangeAPI.recordSale(new ItemStack(Items.CARROT, 5), 80);

        MarketSavedData saved = MarketSavedData.get(server);
        helper.assertTrue(saved.isDirty(), "a sale must mark the market for saving");
        CompoundTag tag = saved.save(new CompoundTag(), server.registryAccess());
        MarketState loaded = MarketSavedData.load(tag, server.registryAccess()).state();

        helper.assertTrue(loaded.size() == 2, "markets after loading: " + loaded.size());
        for (String key : List.of("minecraft:wheat", "@roots")) {
            helper.assertTrue(loaded.volume(key) == saved.state().volume(key) && loaded.volume(key) > 0, "volume of " + key);
            helper.assertTrue(loaded.carry(key) == saved.state().carry(key), "carry of " + key);
        }
        SaturationParams wheat = market.view(Items.WHEAT).market().params();
        helper.assertTrue(loaded.quote("minecraft:wheat", 25, 64, wheat) == market.quote(new ItemStack(Items.WHEAT, 64), 25),
                "a loaded market must quote like the saved one");

        // a file from nowhere must not break the world
        helper.assertTrue(MarketSavedData.load(new CompoundTag(), server.registryAccess()).state().isEmpty(), "empty file");
        market.resetAll();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "market_off")
    public static void saturationCanBeSwitchedOff(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        ItemStack wheat = new ItemStack(Items.WHEAT, 64);
        try {
            FarmersExchangeConfig.setSaturationEnabled(false);
            helper.assertTrue(!FarmersExchangeAPI.isSaturationEnabled(), "API must report saturation as off");
            helper.assertTrue(market.quote(wheat, 25) == 1600, "quote with saturation off");
            helper.assertTrue(FarmersExchangeAPI.recordSale(wheat, 25) == 1600, "sale with saturation off");
            helper.assertTrue(market.view(Items.WHEAT).volume() == 0 && market.multiplier(Items.WHEAT) == 1, "nothing may be recorded");
        } finally {
            FarmersExchangeConfig.setSaturationEnabled(true);
        }
        long paid = FarmersExchangeAPI.recordSale(wheat, 25);
        helper.assertTrue(paid < 1600 && paid > 800, "sale with saturation back on: " + paid);
        market.resetAll();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "market_commands")
    public static void marketCommandsAndTheirPermissions(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        MinecraftServer server = helper.getLevel().getServer();
        CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();
        FarmersExchangeAPI.recordSale(new ItemStack(Items.WHEAT, 64), 25);

        try {
            // everybody may look at the market
            CommandRecorder player = new CommandRecorder();
            int listed = dispatcher.execute("exchange market", player.source(server, Commands.LEVEL_ALL));
            helper.assertTrue(listed == 1 && player.output.size() == 2, "list: result " + listed + ", lines " + player.output.size());
            helper.assertTrue(player.output.get(1).getString().contains("Wheat"), "list entry: " + player.output.get(1).getString());

            CommandRecorder detail = new CommandRecorder();
            int shown = dispatcher.execute("exchange market minecraft:wheat", detail.source(server, Commands.LEVEL_ALL));
            if (ModList.get().isLoaded("selling_bin")) {
                // header, base price, season, market, current price, stack, recovery
                helper.assertTrue(shown == 1 && detail.output.size() == 7, "detail: result " + shown + ", lines " + detail.output.size());
                // 64 pieces on a threshold of 64 with a minimum of 0.5: 75%
                helper.assertTrue(detail.output.get(3).getString().contains("75%"), "saturation line: " + detail.output.get(3).getString());
            } else {
                helper.assertTrue(shown == 0 && detail.output.size() == 1, "without a selling mod wheat cannot be sold");
            }

            CommandRecorder unknown = new CommandRecorder();
            helper.assertTrue(dispatcher.execute("exchange market minecraft:stick", unknown.source(server, Commands.LEVEL_ALL)) == 0
                    && unknown.output.size() == 1, "an item that is not sold gets one line of explanation");

            // only operators may reset it
            try {
                dispatcher.execute("exchange market reset all", new CommandRecorder().source(server, Commands.LEVEL_ALL));
                helper.fail("a player without permissions reset the market");
            } catch (CommandSyntaxException expected) {
                helper.assertTrue(market.multiplier(Items.WHEAT) < 1, "the market must be untouched");
            }
            CommandRecorder operator = new CommandRecorder();
            helper.assertTrue(dispatcher.execute("exchange market reset minecraft:wheat", operator.source(server, Commands.LEVEL_GAMEMASTERS)) == 1,
                    "operator reset of one product");
            helper.assertTrue(market.multiplier(Items.WHEAT) == 1, "wheat after the reset");
            helper.assertTrue(dispatcher.execute("exchange market reset minecraft:wheat", operator.source(server, Commands.LEVEL_GAMEMASTERS)) == 0,
                    "nothing left to reset");

            FarmersExchangeAPI.recordSale(new ItemStack(Items.WHEAT, 10), 25);
            FarmersExchangeAPI.recordSale(new ItemStack(Items.CACTUS, 10), 25);
            helper.assertTrue(dispatcher.execute("exchange market reset all", operator.source(server, Commands.LEVEL_GAMEMASTERS)) == 2,
                    "operator reset of everything");
            helper.assertTrue(market.saturated().isEmpty(), "after reset all");

            CommandRecorder empty = new CommandRecorder();
            helper.assertTrue(dispatcher.execute("exchange market", empty.source(server, Commands.LEVEL_ALL)) == 0 && empty.output.size() == 1,
                    "an empty market is one line");
        } catch (CommandSyntaxException e) {
            helper.fail("command failed: " + e.getMessage());
        }
        helper.succeed();
    }

    private static void expectParams(GameTestHelper helper, Item item, double threshold, double min, double recoveryPerDay) {
        SaturationParams params = MarketManager.get().view(item).market().params();
        helper.assertTrue(params.equals(new SaturationParams(threshold, min, recoveryPerDay)),
                item + ": expected " + threshold + "/" + min + "/" + recoveryPerDay + ", got " + params);
    }
}

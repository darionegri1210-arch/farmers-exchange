package it.g4l1le07.farmersexchange.gametest;

import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.aging.AgeInfo;
import it.g4l1le07.farmersexchange.aging.AgingHint;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.api.FarmSubSeason;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.data.SeasonsEntry;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import it.g4l1le07.farmersexchange.market.MarketManager.MarketView;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.network.SyncedMarket;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.price.PriceInfo.SeasonState;
import it.g4l1le07.farmersexchange.price.PriceInfo;
import it.g4l1le07.farmersexchange.price.PriceLines;
import it.g4l1le07.farmersexchange.season.SeasonTracker;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What tooltips and commands tell players. Game tests run without a client, but everything that
 * decides the content of a tooltip is common code: product seasons, the client's view of the
 * market and the lines themselves. The client only adds them to the tooltip.
 *
 * <p>Seasons of the test products are in {@code data/farmers_exchange/data_maps/item/seasons.json}
 * of the gametest resources.
 */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TooltipGameTests {
    private TooltipGameTests() {
    }

    // ------------------------------------------------------------------ seasons data

    @GameTest(template = "empty", batch = "seasons_data")
    public static void productSeasonsComeFromTheDataMap(GameTestHelper helper) {
        expectSeasons(helper, Items.WHEAT, FarmSeason.SUMMER, FarmSeason.AUTUMN);
        // names in any case; calendar order; no repetitions
        expectSeasons(helper, Items.CARROT, FarmSeason.SPRING, FarmSeason.AUTUMN);
        expectSeasons(helper, Items.POTATO, FarmSeason.SPRING);
        expectSeasons(helper, Items.SUGAR_CANE, FarmSeason.SUMMER, FarmSeason.WINTER);
        expectSeasons(helper, Items.STICK);
        helper.assertTrue(FarmersExchangeAPI.getProductSeasons(ItemStack.EMPTY).isEmpty(), "an empty stack has no seasons");

        // broken entries are refused with a message instead of being half read
        helper.assertTrue(SeasonsEntry.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"seasons\": [\"monsoon\"]}"))
                .error().map(error -> error.message().contains("monsoon")).orElse(false), "unknown season accepted");
        helper.assertTrue(SeasonsEntry.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"seasons\": []}")).isError(),
                "empty list accepted");
        helper.assertTrue(SeasonsEntry.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).isError(), "missing field accepted");

        // the price multiplier out of season: optional, above 0
        helper.assertTrue(FarmersExchangeDataMaps.seasonsEntryOf(Items.WHEAT).outOfSeasonMultiplier().equals(java.util.Optional.of(1.0)),
                "wheat: " + FarmersExchangeDataMaps.seasonsEntryOf(Items.WHEAT));
        helper.assertTrue(FarmersExchangeDataMaps.seasonsEntryOf(Items.BREAD).outOfSeasonMultiplier().isEmpty(), "bread takes the config");
        helper.assertTrue(SeasonsEntry.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"seasons\": [\"summer\"], \"out_of_season_multiplier\": 1.5625}")).isSuccess(), "1.5625 refused");
        helper.assertTrue(SeasonsEntry.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"seasons\": [\"summer\"], \"out_of_season_multiplier\": 0}")).isError(), "0 accepted");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "seasons_now", timeoutTicks = 300)
    public static void inSeasonFollowsTheCalendar(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        helper.startSequence()
                .thenExecute(() -> setSeason(server, "mid_summer"))
                .thenWaitUntil(() -> helper.assertTrue(FarmersExchangeAPI.getSubSeason() == FarmSubSeason.MID_SUMMER, "still not summer"))
                .thenExecute(() -> {
                    helper.assertTrue(FarmersExchangeAPI.isInSeason(new ItemStack(Items.WHEAT)), "wheat grows in summer");
                    helper.assertTrue(!FarmersExchangeAPI.isInSeason(new ItemStack(Items.CARROT)), "carrots do not grow in summer");
                    helper.assertTrue(!FarmersExchangeAPI.isInSeason(new ItemStack(Items.STICK)), "a product without data is never in season");
                })
                .thenExecute(() -> setSeason(server, "mid_spring"))
                .thenWaitUntil(() -> helper.assertTrue(FarmersExchangeAPI.getSubSeason() == FarmSubSeason.MID_SPRING, "still not spring"))
                .thenExecute(() -> {
                    helper.assertTrue(!FarmersExchangeAPI.isInSeason(new ItemStack(Items.WHEAT)), "wheat does not grow in spring");
                    helper.assertTrue(FarmersExchangeAPI.isInSeason(new ItemStack(Items.CARROT)), "carrots grow in spring");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "seasons_command", timeoutTicks = 300)
    public static void theMarketCommandSaysWhetherTheProductIsInSeason(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        if (!ModList.get().isLoaded("selling_bin")) {
            helper.succeed(); // without a selling mod the command says wheat cannot be sold
            return;
        }
        helper.startSequence()
                .thenExecute(() -> setSeason(server, "mid_spring"))
                .thenWaitUntil(() -> helper.assertTrue(FarmersExchangeAPI.getSubSeason() == FarmSubSeason.MID_SPRING, "still not spring"))
                .thenExecute(() -> helper.assertTrue(seasonLine(helper, server).equals("Season: Spring, out of season (grows in Summer, Autumn)"),
                        "season line in spring: " + seasonLine(helper, server)))
                .thenExecute(() -> setSeason(server, "early_autumn"))
                .thenWaitUntil(() -> helper.assertTrue(FarmersExchangeAPI.getSubSeason() == FarmSubSeason.EARLY_AUTUMN, "still not autumn"))
                .thenExecute(() -> helper.assertTrue(seasonLine(helper, server).equals("Season: Autumn, in season"),
                        "season line in autumn: " + seasonLine(helper, server)))
                .thenSucceed();
    }

    // ----------------------------------------------------------------- tooltip lines

    @GameTest(template = "empty", batch = "tooltip_lines")
    public static void theMainLineSaysPriceSeasonAndMarket(GameTestHelper helper) {
        PriceInfo saturatedOutOfSeason = new PriceInfo(100, 0.7, SeasonState.OUT_OF_SEASON,
                List.of(FarmSeason.SUMMER, FarmSeason.AUTUMN), 16, 1000, 3.2, 11);
        List<Component> lines = PriceLines.build(saturatedOutOfSeason, false, PriceFormat.ROOT, null);
        helper.assertTrue(lines.size() == 1, "without Shift the tooltip gets one line, got " + lines.size());
        Component main = lines.get(0);
        expectKeys(helper, main, "farmers_exchange.tooltip.sells_for", "farmers_exchange.tooltip.out_of_season", "farmers_exchange.tooltip.drop");
        helper.assertTrue(main.getString().startsWith("Sells for ") && main.getString().endsWith(" each · out of season · -30%"),
                "main line: " + main.getString());
        helper.assertTrue(colorOf(main, "farmers_exchange.tooltip.drop") == ChatFormatting.RED, "a 30% drop must be red");

        PriceInfo mildInSeason = new PriceInfo(100, 0.9, SeasonState.IN_SEASON, List.of(FarmSeason.SPRING), 1, 90, 0, 6);
        Component mild = PriceLines.build(mildInSeason, false, PriceFormat.ROOT, null).get(0);
        expectKeys(helper, mild, "farmers_exchange.tooltip.sells_for", "farmers_exchange.tooltip.in_season", "farmers_exchange.tooltip.drop");
        helper.assertTrue(colorOf(mild, "farmers_exchange.tooltip.drop") == ChatFormatting.YELLOW, "a 10% drop must be yellow");
        helper.assertTrue(colorOf(mild, "farmers_exchange.tooltip.in_season") == ChatFormatting.GREEN, "in season must be green");

        PriceInfo plain = new PriceInfo(100, 1, SeasonState.UNKNOWN, List.of(), 1, 100, 0, 0);
        Component full = PriceLines.build(plain, false, PriceFormat.ROOT, null).get(0);
        expectKeys(helper, full, "farmers_exchange.tooltip.sells_for");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "tooltip_details")
    public static void shiftAddsTheDetails(GameTestHelper helper) {
        // prices high enough for the full price to look different with any coin of the test server
        PriceInfo info = new PriceInfo(10000, 0.7, SeasonState.OUT_OF_SEASON,
                List.of(FarmSeason.SUMMER, FarmSeason.AUTUMN), 16, 100000, 3.2, 11);
        List<Component> lines = PriceLines.build(info, true, PriceFormat.ROOT, Component.literal("Root vegetables"));
        helper.assertTrue(firstKeys(lines).equals(List.of(
                        "farmers_exchange.tooltip.sells_for",
                        "farmers_exchange.tooltip.full",
                        "farmers_exchange.tooltip.stack",
                        "farmers_exchange.tooltip.shared")),
                "detail lines: " + firstKeys(lines));
        String fullPrice = lines.get(1).getString();
        helper.assertTrue(fullPrice.startsWith("  Full price ") && fullPrice.endsWith(" · back to 95% in 4 days"), "full price line: " + fullPrice);
        helper.assertTrue(lines.get(2).getString().startsWith("  16 pieces: "), "stack line: " + lines.get(2).getString());
        helper.assertTrue(lines.get(3).getString().equals("  Market: Root vegetables"), "market line: " + lines.get(3).getString());

        // above 95% the next goal is the full price; without recovery it never comes back
        PriceInfo almost = new PriceInfo(10000, 0.97, SeasonState.UNKNOWN, List.of(), 1, 9700, 0, 2.5);
        helper.assertTrue(lastLine(almost).endsWith(" · full price in 3 days"), "almost recovered: " + lastLine(almost));
        PriceInfo never = new PriceInfo(10000, 0.8, SeasonState.UNKNOWN, List.of(), 1, 8000, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
        helper.assertTrue(lastLine(never).endsWith(" · no recovery"), "no recovery: " + lastLine(never));

        // the seasons are in the main line and in the line of Serene Seasons: never again with Shift
        helper.assertTrue(lines.stream().noneMatch(line -> line.getString().contains("Summer")), "seasons repeated");

        // nothing to add for a single piece at the full price of an unknown product
        PriceInfo plain = new PriceInfo(100, 1, SeasonState.UNKNOWN, List.of(), 1, 100, 0, 0);
        helper.assertTrue(PriceLines.build(plain, true, PriceFormat.ROOT, null).size() == 1, "plain product with Shift");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "tooltip_details")
    public static void shiftAddsThreeLinesAtMost(GameTestHelper helper) {
        AgeInfo twoYears = new AgeInfo(2, 770, 924, new AgingHint(AgingHint.Where.ANYWHERE, 1.5));
        // a saturated stack of wine in a shared market: full price, stack, market; no room for the cellar
        PriceInfo busy = new PriceInfo(847, 0.8, SeasonState.UNKNOWN, List.of(), 16, 10000, 2, 6, twoYears);
        List<Component> lines = PriceLines.build(busy, true, PriceFormat.ROOT, Component.literal("Red wines"));
        helper.assertTrue(lines.size() == 1 + PriceLines.MAX_DETAILS, "lines with Shift: " + lines.size());
        helper.assertTrue(firstKeys(lines).equals(List.of(
                        "farmers_exchange.tooltip.sells_for",
                        "farmers_exchange.tooltip.full",
                        "farmers_exchange.tooltip.stack",
                        "farmers_exchange.tooltip.shared")),
                "busy wine: " + firstKeys(lines));

        // one bottle at the full price: the price of next year, then the cellar
        PriceInfo bottle = new PriceInfo(847, 1, SeasonState.UNKNOWN, List.of(), 1, 847, 0, 0, twoYears);
        List<Component> bottleLines = PriceLines.build(bottle, true, PriceFormat.ROOT, null);
        helper.assertTrue(firstKeys(bottleLines).equals(List.of(
                        "farmers_exchange.tooltip.sells_for",
                        "farmers_exchange.tooltip.next_year",
                        "farmers_exchange.tooltip.cellar")),
                "one bottle: " + firstKeys(bottleLines));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "tooltip_numbers")
    public static void pricesAndPercentagesAreWholeNumbers(GameTestHelper helper) {
        PriceFormat format = PriceFormat.PLAYERS;
        helper.assertTrue(format.percent(0.875).equals("88") && format.percent(0.992).equals("99") && format.percent(0.5).equals("50"),
                "percent: " + format.percent(0.875) + " " + format.percent(0.992));
        helper.assertTrue(format.whole(2759.4).equals("2,759") && format.whole(2759.5).equals("2,760"), "thousands and half up");
        helper.assertTrue(format.whole(0.5).equals("1") && format.whole(2.5).equals("3") && format.whole(0.49).equals("0"), "half up");
        helper.assertTrue(format.whole(1234567).equals("1,234,567"), "big numbers: " + format.whole(1234567));
        // what is not a price keeps its decimals
        helper.assertTrue(format.number(1.5).equals("1.5"), "number: " + format.number(1.5));
        // every price is whole: 38.4 units with a coin of 10 units is "4", never "3.84"
        String shown = format.price(38.4).getString();
        helper.assertTrue(!shown.contains("."), "price with decimals: " + shown);
        helper.assertTrue(PriceFormat.of("").locale().equals(Locale.ROOT) && PriceFormat.of(null).locale().equals(Locale.ROOT), "fallback");
        helper.succeed();
    }

    // ------------------------------------------------------------ client view of prices

    @GameTest(template = "empty", batch = "client_view")
    public static void whatTheClientShowsMatchesWhatTheServerPays(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        market.resetAll();
        try {
            // wheat: threshold 64, minimum 0.5 in the test data
            FarmersExchangeAPI.recordSale(new ItemStack(Items.WHEAT, 64), 25);
            // what a client receives
            SyncedMarket.accept(true, market.syncSnapshot());
            ClientMarket.invalidate();

            MarketView server = market.view(Items.WHEAT);
            helper.assertTrue(Math.abs(ClientMarket.volume(Items.WHEAT) - server.volume()) < 0.01,
                    "volume: client " + ClientMarket.volume(Items.WHEAT) + ", server " + server.volume());
            for (int count : new int[] {1, 16, 64}) {
                ItemStack stack = new ItemStack(Items.WHEAT, count);
                long client = ClientMarket.quote(stack, 25);
                long real = market.quote(stack, 25);
                helper.assertTrue(Math.abs(client - real) <= 1, count + " pieces: client " + client + ", server " + real);
            }

            PriceInfo info = ClientMarket.priceInfo(new ItemStack(Items.WHEAT, 64), 25, FarmSeason.SPRING);
            helper.assertTrue(Math.abs(info.multiplier() - server.multiplier()) < 1e-6, "multiplier " + info.multiplier());
            helper.assertTrue(info.season() == SeasonState.OUT_OF_SEASON, "wheat is out of season in spring");
            helper.assertTrue(info.stackPrice() == ClientMarket.quote(new ItemStack(Items.WHEAT, 64), 25), "stack price");
            helper.assertTrue(Math.abs(info.daysTo95() - server.daysToAlmostFull()) < 0.01,
                    "days to 95%: client " + info.daysTo95() + ", server " + server.daysToAlmostFull());

            // an item the server never mentioned sells at the full price, but a stack still drops while sold
            PriceInfo fresh = ClientMarket.priceInfo(new ItemStack(Items.CACTUS, 64), 25, FarmSeason.SPRING);
            helper.assertTrue(fresh.multiplier() == 1 && !fresh.saturated(), "untouched market");
            helper.assertTrue(fresh.stackPrice() == market.quote(new ItemStack(Items.CACTUS, 64), 25),
                    "untouched stack: client " + fresh.stackPrice() + ", server " + market.quote(new ItemStack(Items.CACTUS, 64), 25));
            helper.assertTrue(fresh.season() == SeasonState.UNKNOWN, "cactus has no season data");
        } finally {
            SyncedMarket.clear();
            market.resetAll();
        }
        helper.succeed();
    }

    // ----------------------------------------------------------------------- helpers

    private static void expectSeasons(GameTestHelper helper, net.minecraft.world.item.Item item, FarmSeason... seasons) {
        List<FarmSeason> found = FarmersExchangeDataMaps.seasonsOf(item);
        helper.assertTrue(found.equals(List.of(seasons)), item + ": " + found);
        helper.assertTrue(FarmersExchangeAPI.getProductSeasons(new ItemStack(item)).equals(found), item + " through the API");
    }

    private static String lastLine(PriceInfo info) {
        List<Component> lines = PriceLines.build(info, true, PriceFormat.ROOT, null);
        return lines.get(lines.size() - 1).getString();
    }

    /** The first translation key of each line. */
    private static List<String> firstKeys(List<Component> lines) {
        List<String> first = new ArrayList<>();
        for (Component line : lines) {
            List<String> keys = keysOf(line);
            first.add(keys.isEmpty() ? "?" : keys.get(0));
        }
        return first;
    }

    private static void expectKeys(GameTestHelper helper, Component line, String... keys) {
        List<String> found = keysOf(line).stream().filter(key -> key.startsWith("farmers_exchange.tooltip.")).toList();
        helper.assertTrue(found.equals(List.of(keys)), "keys of the line: " + found);
    }

    /** Translation keys of a component and its children, depth first. */
    private static List<String> keysOf(Component component) {
        List<String> keys = new ArrayList<>();
        collectKeys(component, keys);
        return keys;
    }

    private static void collectKeys(Component component, List<String> keys) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            keys.add(translatable.getKey());
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component child) {
                    collectKeys(child, keys);
                }
            }
        }
        for (Component sibling : component.getSiblings()) {
            collectKeys(sibling, keys);
        }
    }

    private static ChatFormatting colorOf(Component line, String key) {
        for (Component sibling : line.getSiblings()) {
            if (sibling.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)) {
                TextColor color = sibling.getStyle().getColor();
                for (ChatFormatting format : ChatFormatting.values()) {
                    if (format.isColor() && TextColor.fromLegacyFormat(format).equals(color)) {
                        return format;
                    }
                }
            }
        }
        return null;
    }

    private static String seasonLine(GameTestHelper helper, MinecraftServer server) {
        CommandRecorder recorder = new CommandRecorder();
        try {
            server.getCommands().getDispatcher().execute("exchange market minecraft:wheat", recorder.source(server, Commands.LEVEL_ALL));
        } catch (CommandSyntaxException e) {
            helper.fail("command failed: " + e.getMessage());
        }
        // header, base price, season, ...
        return recorder.output.size() > 2 ? recorder.output.get(2).getString() : "(no season line)";
    }

    private static void setSeason(MinecraftServer server, String subSeason) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "season set " + subSeason);
    }
}

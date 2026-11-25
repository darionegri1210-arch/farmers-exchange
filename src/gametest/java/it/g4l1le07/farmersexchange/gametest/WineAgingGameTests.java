package it.g4l1le07.farmersexchange.gametest;

import com.wdiscute.sellingbin.bin.SellingBinBlockEntity;
import com.wdiscute.sellingbin.registry.SBBlocks;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.aging.AgeInfo;
import it.g4l1le07.farmersexchange.aging.AgingHint;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.price.PriceInfo;
import it.g4l1le07.farmersexchange.price.PriceLines;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.satisfy.vinery.core.wine.WineYears;

/**
 * Real Vinery wine of a given age, sold in a real Selling Bin. Red wine is worth 462 when young in
 * the test data and follows the curve of the modpack this mod was made for (x1.5 of the cost when young,
 * x2.5 at one year, +0.25 a year, ceiling at 5 years). Vinery's default config: 24 days a year,
 * wine ages anywhere, 1.5 times faster in a cellar.
 *
 * <p>Registered from {@link GameTestRegistration} only with Vinery and the Selling Bin: the
 * class names both.
 */
@PrefixGameTestTemplate(false)
public final class WineAgingGameTests {
    private static final String NAMESPACE = FarmersExchange.MOD_ID;
    private static final BlockPos BIN = new BlockPos(0, 1, 1);
    private static final ResourceLocation RED_WINE = ResourceLocation.fromNamespaceAndPath("vinery", "red_wine");
    private static final int YOUNG = 462;

    private WineAgingGameTests() {
    }

    @GameTest(templateNamespace = NAMESPACE, template = "market", batch = "wine_sale")
    public static void wineSellsForItsAge(GameTestHelper helper) {
        MarketManager market = MarketManager.get();
        SellingBinBlockEntity bin = placeBin(helper);
        int[] days = {0, 23, 24, 48, 120, 240};
        int[] years = {0, 0, 1, 2, 5, 10};
        int[] prices = {462, 462, 770, 847, 1078, 1078};
        for (int i = 0; i < days.length; i++) {
            market.resetAll();
            ItemStack wine = wine(helper, days[i]);
            String label = days[i] + " days";
            helper.assertTrue(FarmersExchangeAPI.getAgeYears(wine) == years[i], label + ": age " + FarmersExchangeAPI.getAgeYears(wine));
            helper.assertTrue(FarmersExchangeAPI.getBasePrice(wine) == prices[i], label + ": base price " + FarmersExchangeAPI.getBasePrice(wine));
            long quote = FarmersExchangeAPI.getSellPrice(wine);
            bin.setItem(0, wine.copy());
            int before = bin.getProgressAvailable();
            bin.sell(false);
            int paid = bin.getProgressAvailable() - before;
            helper.assertTrue(paid == prices[i] && paid == quote, label + ": paid " + paid + ", quoted " + quote);
        }

        // saturation still applies, on the aged price: a stack of 16 one-year wines pays less than 16 x 770
        market.resetAll();
        ItemStack stack = wine(helper, 24).copyWithCount(16);
        long quote = FarmersExchangeAPI.getSellPrice(stack);
        bin.setItem(0, stack.copy());
        int before = bin.getProgressAvailable();
        bin.sell(true);
        int paid = bin.getProgressAvailable() - before;
        helper.assertTrue(paid == quote && paid < 16 * 770 && paid > 16 * YOUNG, "16 wines: paid " + paid + ", quoted " + quote);
        market.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "wine_unbrewed")
    public static void wineWithoutAnAgeSellsAtItsBasePrice(GameTestHelper helper) {
        ItemStack wine = new ItemStack(redWine());
        helper.assertTrue(FarmersExchangeAPI.getAgeYears(wine) == -1, "age of a wine never brewed: " + FarmersExchangeAPI.getAgeYears(wine));
        helper.assertTrue(FarmersExchangeAPI.getBasePrice(wine) == YOUNG, "base price: " + FarmersExchangeAPI.getBasePrice(wine));
        helper.assertTrue(info(wine).age() == null, "a wine without age must show none");
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "wine_tooltip")
    public static void tooltipShowsAgeAndPrices(GameTestHelper helper) {
        MarketManager.get().resetAll();

        PriceInfo young = info(wine(helper, 5));
        helper.assertTrue(young.basePrice() == YOUNG, "young price " + young.basePrice());
        expectAge(helper, young.age(), 0, 770);
        List<Component> lines = PriceLines.build(young, true, PriceFormat.ROOT, null);
        helper.assertTrue(lines.size() == 3, "young wine with Shift: " + lines.size() + " lines");
        expectKey(helper, lines.getFirst(), "farmers_exchange.tooltip.age.young");
        expectKey(helper, lines.get(1), "farmers_exchange.tooltip.next_year");
        // Vinery's default config: anywhere, 1.5 times faster in a cellar
        expectKey(helper, lines.get(2), "farmers_exchange.tooltip.cellar");
        helper.assertTrue(young.age().hint().equals(new AgingHint(AgingHint.Where.ANYWHERE, 1.5)), "hint " + young.age().hint());

        PriceInfo twoYears = info(wine(helper, 50));
        helper.assertTrue(twoYears.basePrice() == 847, "two years: " + twoYears.basePrice());
        expectAge(helper, twoYears.age(), 2, 924);
        List<Component> twoLines = PriceLines.build(twoYears, false, PriceFormat.ROOT, null);
        helper.assertTrue(twoLines.size() == 1, "without Shift only the main line: " + twoLines.size());
        expectKey(helper, twoLines.getFirst(), "farmers_exchange.tooltip.age.aged");
        helper.assertTrue(twoLines.getFirst().getString().endsWith(" · aged 2 years"), "main line: " + twoLines.getFirst().getString());

        PriceInfo old = info(wine(helper, 240));
        expectAge(helper, old.age(), 10, -1);
        helper.assertTrue(old.age().atPeak(), "ten years must be at the peak");
        expectKey(helper, PriceLines.build(old, true, PriceFormat.ROOT, null).get(1), "farmers_exchange.tooltip.peak");
        helper.succeed();
    }

    private static void expectAge(GameTestHelper helper, AgeInfo age, int years, int nextYearPrice) {
        helper.assertTrue(age != null, "no age info");
        helper.assertTrue(age.years() == years, "years " + age.years() + ", expected " + years);
        helper.assertTrue(age.youngPrice() == YOUNG, "young price " + age.youngPrice());
        helper.assertTrue(age.nextYearPrice() == nextYearPrice, "next year " + age.nextYearPrice() + ", expected " + nextYearPrice);
    }

    private static PriceInfo info(ItemStack stack) {
        return ClientMarket.priceInfo(stack, FarmersExchangeAPI.getBasePrice(stack), null);
    }

    private static Item redWine() {
        return BuiltInRegistries.ITEM.get(RED_WINE);
    }

    /** A bottle of red wine brewed the given number of days ago. */
    private static ItemStack wine(GameTestHelper helper, int days) {
        ItemStack stack = new ItemStack(redWine());
        WineYears.setWineAgeDays(stack, helper.getLevel(), days);
        return stack;
    }

    private static void expectKey(GameTestHelper helper, Component line, String key) {
        List<String> keys = new ArrayList<>();
        collect(line, keys);
        helper.assertTrue(keys.contains(key), "expected " + key + " in " + keys);
    }

    private static void collect(Component component, List<String> keys) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            keys.add(translatable.getKey());
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component child) {
                    collect(child, keys);
                }
            }
        }
        for (Component sibling : component.getSiblings()) {
            collect(sibling, keys);
        }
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

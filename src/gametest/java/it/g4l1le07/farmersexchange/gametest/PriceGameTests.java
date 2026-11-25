package it.g4l1le07.farmersexchange.gametest;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.market.MarketManager;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Prices through the public API. The test data pack gives wheat a Selling Bin value of 25
 * ({@code data/selling_bin/data_maps/item/selling_bin_value.json} in the gametest resources).
 */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PriceGameTests {
    private PriceGameTests() {
    }

    @GameTest(template = "empty", batch = "price_api")
    public static void basePriceComesFromTheSellingBin(GameTestHelper helper) {
        MarketManager.get().resetAll();
        boolean sellingBin = ModList.get().isLoaded("selling_bin");
        int wheatValue = sellingBin ? 25 : 0;
        ItemStack wheat = new ItemStack(Items.WHEAT, 16);

        int base = FarmersExchangeAPI.getBasePrice(wheat);
        helper.assertTrue(base == wheatValue, "base price of wheat: " + base + ", expected " + wheatValue);

        // nothing sold yet: the next piece gets the full price
        helper.assertTrue(FarmersExchangeAPI.getSaturationMultiplier(wheat) == 1.0, "multiplier of an untouched market");
        double unit = FarmersExchangeAPI.getUnitSellPrice(wheat);
        helper.assertTrue(unit == wheatValue, "unit price of wheat: " + unit);

        // a stack is quoted piece by piece: never more than the base price times the count
        long stack = FarmersExchangeAPI.getSellPrice(wheat);
        helper.assertTrue(stack == MarketManager.get().quote(wheat, wheatValue), "API quote differs from the market quote: " + stack);
        helper.assertTrue(stack <= 16L * wheatValue, "price of 16 wheat: " + stack);
        helper.assertTrue(sellingBin ? stack > 8L * wheatValue : stack == 0, "price of 16 wheat: " + stack);

        helper.assertTrue(FarmersExchangeAPI.getBasePrice(new ItemStack(Items.DIAMOND)) == 0, "diamonds are not sold");
        helper.assertTrue(FarmersExchangeAPI.getBasePrice(ItemStack.EMPTY) == 0, "empty stack has no price");
        helper.assertTrue(FarmersExchangeAPI.getSellPrice(ItemStack.EMPTY) == 0, "empty stack sells for nothing");
        helper.assertTrue(FarmersExchangeAPI.getSaturationMultiplier(ItemStack.EMPTY) == 1.0, "empty stack has no market");
        helper.succeed();
    }
}

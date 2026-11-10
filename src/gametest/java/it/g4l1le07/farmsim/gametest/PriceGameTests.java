package it.g4l1le07.farmsim.gametest;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.api.FarmSimAPI;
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
@GameTestHolder(FarmSimCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PriceGameTests {
    private PriceGameTests() {
    }

    @GameTest(template = "empty")
    public static void basePriceComesFromTheSellingBin(GameTestHelper helper) {
        boolean sellingBin = ModList.get().isLoaded("selling_bin");
        int wheatValue = sellingBin ? 25 : 0;
        ItemStack wheat = new ItemStack(Items.WHEAT, 16);

        int base = FarmSimAPI.getBasePrice(wheat);
        helper.assertTrue(base == wheatValue, "base price of wheat: " + base + ", expected " + wheatValue);

        double unit = FarmSimAPI.getUnitSellPrice(wheat);
        helper.assertTrue(unit == wheatValue, "unit price of wheat: " + unit);

        long stack = FarmSimAPI.getSellPrice(wheat);
        helper.assertTrue(stack == 16L * wheatValue, "price of 16 wheat: " + stack);

        helper.assertTrue(FarmSimAPI.getSaturationMultiplier(wheat) == 1.0, "multiplier without saturation");
        helper.assertTrue(FarmSimAPI.getBasePrice(new ItemStack(Items.DIAMOND)) == 0, "diamonds are not sold");
        helper.assertTrue(FarmSimAPI.getBasePrice(ItemStack.EMPTY) == 0, "empty stack has no price");
        helper.assertTrue(FarmSimAPI.getSellPrice(ItemStack.EMPTY) == 0, "empty stack sells for nothing");
        helper.succeed();
    }
}

package it.g4l1le07.farmersexchange.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.aging.AgePricing;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.data.AgingEntry;
import it.g4l1le07.farmersexchange.market.ClientMarket;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The aging data map with or without the mod that knows ages. In the test data
 * ({@code data/farmers_exchange/data_maps/item/aging.json}) honey bottles take their age from Vinery,
 * which never gives them one, and dragon's breath from a mod that does not exist: both must keep
 * their base price, with Vinery installed or not. Runs in every test setup.
 */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AgingGameTests {
    private static final int HONEY_VALUE = 100;
    private static final int BREATH_VALUE = 50;

    private AgingGameTests() {
    }

    @GameTest(template = "empty", batch = "aging_data")
    public static void agingEntriesAreValidated(GameTestHelper helper) {
        DataResult<AgingEntry> plain = parse("{\"multipliers\": [1.0, 2.0]}");
        helper.assertTrue(plain.isSuccess(), "valid entry refused: " + plain);
        helper.assertTrue(plain.getOrThrow().source().equals(AgingEntry.VINERY), "default source: " + plain.getOrThrow().source());
        helper.assertTrue(plain.getOrThrow().multipliers().equals(List.of(1.0, 2.0)), "multipliers: " + plain.getOrThrow().multipliers());
        helper.assertTrue(parse("{\"source\": \"other\", \"multipliers\": [1]}").getOrThrow().source().equals("other"), "own source");

        helper.assertTrue(parse("{\"multipliers\": []}").isError(), "no multipliers accepted");
        helper.assertTrue(parse("{\"multipliers\": [1.0, -1.0]}").isError(), "negative multiplier accepted");
        helper.assertTrue(parse("{\"multipliers\": [0]}").isError(), "zero multiplier accepted");
        helper.assertTrue(parse("{}").isError(), "missing multipliers accepted");
        String tooMany = String.join(",", Collections.nCopies(AgingEntry.MAX_YEARS + 1, "1"));
        helper.assertTrue(parse("{\"multipliers\": [" + tooMany + "]}").isError(), "more than 100 years accepted");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "aging_fallback")
    public static void itemsWhoseAgeCannotBeReadKeepTheirBasePrice(GameTestHelper helper) {
        boolean sellingBin = ModList.get().isLoaded("selling_bin");
        expectBasePrice(helper, new ItemStack(Items.HONEY_BOTTLE), sellingBin ? HONEY_VALUE : 0);
        expectBasePrice(helper, new ItemStack(Items.DRAGON_BREATH), sellingBin ? BREATH_VALUE : 0);

        // what the server log reports after loading the data
        Map<String, Integer> unusable = AgePricing.unusableEntries();
        helper.assertTrue(Integer.valueOf(1).equals(unusable.get("no_such_mod")), "unusable entries: " + unusable);
        if (ModList.get().isLoaded("vinery")) {
            helper.assertTrue(!unusable.containsKey("vinery"), "Vinery is installed: " + unusable);
        } else {
            // the wine tag is empty without Vinery: only the honey bottle is left
            helper.assertTrue(Integer.valueOf(1).equals(unusable.get("vinery")), "unusable entries: " + unusable);
        }
        helper.succeed();
    }

    private static void expectBasePrice(GameTestHelper helper, ItemStack stack, int price) {
        String item = stack.getItem().toString();
        helper.assertTrue(FarmersExchangeAPI.getAgeYears(stack) == -1, item + " age: " + FarmersExchangeAPI.getAgeYears(stack));
        helper.assertTrue(FarmersExchangeAPI.getAgeMultiplier(stack) == 1, item + " age multiplier: " + FarmersExchangeAPI.getAgeMultiplier(stack));
        helper.assertTrue(FarmersExchangeAPI.getBasePrice(stack) == price, item + " base price: " + FarmersExchangeAPI.getBasePrice(stack));
        helper.assertTrue(ClientMarket.priceInfo(stack, price, null).age() == null, item + " must show no age");
    }

    private static DataResult<AgingEntry> parse(String json) {
        return AgingEntry.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }
}

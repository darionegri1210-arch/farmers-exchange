package it.g4l1le07.farmersexchange.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.data.LicenseGrant;
import it.g4l1le07.farmersexchange.license.LicenseItems;
import it.g4l1le07.farmersexchange.license.MarketLicenses;
import java.util.Optional;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Items that are licenses, without the market: the data map, the reasons for a refusal, the right
 * click. In the test data paper gives the "farmer" license, a book the "company" license, which
 * needs "farmer" first. The market side is in {@link MarketPaymentGameTests}.
 */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LicenseItemGameTests {
    static final String FARMER = "exchange_test_farmer";
    static final String COMPANY = "exchange_test_company";

    private LicenseItemGameTests() {
    }

    @GameTest(template = "empty", batch = "license_items")
    public static void licenseItemsComeFromTheDataMap(GameTestHelper helper) {
        LicenseGrant paper = LicenseItems.grantOf(new ItemStack(Items.PAPER));
        helper.assertTrue(paper != null && paper.stage().equals(FARMER) && paper.requires().isEmpty(), "paper: " + paper);
        LicenseGrant book = LicenseItems.grantOf(new ItemStack(Items.BOOK));
        helper.assertTrue(book != null && book.stage().equals(COMPANY) && book.requires().equals(Optional.of(FARMER)), "book: " + book);
        helper.assertTrue(LicenseItems.grantOf(new ItemStack(Items.WHEAT)) == null, "wheat is no license");

        helper.assertTrue(parse("{\"stage\": \"license_farmer\"}"), "a stage alone");
        helper.assertTrue(parse("{\"stage\": \"license_mechanized\", \"requires\": \"license_farmer\"}"), "with a license first");
        helper.assertTrue(!parse("{\"stage\": \"two words\"}"), "a stage that /tag cannot give");
        helper.assertTrue(!parse("{\"requires\": \"license_farmer\"}"), "no stage");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "license_items")
    public static void theLockSaysWhy(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(MarketLicenses.lock(player, new ItemStack(Items.PAPER)) == null, "paper can be bought");
        expectText(helper, MarketLicenses.lock(player, new ItemStack(Items.BOOK)), "Requires the license: Farmer");
        player.addTag(FARMER);
        expectText(helper, MarketLicenses.lock(player, new ItemStack(Items.PAPER)), "Already owned");
        helper.assertTrue(MarketLicenses.lock(player, new ItemStack(Items.BOOK)) == null, "with the farmer license the book can be bought");
        helper.assertTrue(MarketLicenses.ownedStages(player).equals(Set.of(FARMER)), "owned: " + MarketLicenses.ownedStages(player));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "license_items")
    public static void aRightClickGivesTheLicenseOnce(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, 2));

        PlayerInteractEvent.RightClickItem first = rightClick(player);
        helper.assertTrue(first.isCanceled() && first.getCancellationResult() == InteractionResult.CONSUME,
                "first click: " + first.getCancellationResult());
        helper.assertTrue(player.getTags().contains(FARMER), "the license");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "one paper used up: " + player.getMainHandItem());

        PlayerInteractEvent.RightClickItem second = rightClick(player);
        helper.assertTrue(second.isCanceled() && second.getCancellationResult() == InteractionResult.FAIL,
                "second click: " + second.getCancellationResult());
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "an owned license is not used up: " + player.getMainHandItem());

        // a license that needs another one first
        player.removeTag(FARMER);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOOK));
        helper.assertTrue(rightClick(player).getCancellationResult() == InteractionResult.FAIL, "the book without the farmer license");
        helper.assertTrue(!player.getTags().contains(COMPANY) && player.getMainHandItem().is(Items.BOOK), "nothing given, nothing used");
        player.addTag(FARMER);
        helper.assertTrue(rightClick(player).getCancellationResult() == InteractionResult.CONSUME, "the book with the farmer license");
        helper.assertTrue(player.getTags().contains(COMPANY) && player.getMainHandItem().isEmpty(), "company license given");

        // other items are left alone
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT));
        helper.assertTrue(!rightClick(player).isCanceled(), "wheat is no license");
        helper.succeed();
    }

    private static PlayerInteractEvent.RightClickItem rightClick(Player player) {
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND));
    }

    private static void expectText(GameTestHelper helper, Component text, String expected) {
        String shown = text == null ? "(nothing)" : text.getString();
        helper.assertTrue(shown.equals(expected), "expected '" + expected + "', got '" + shown + "'");
    }

    private static boolean parse(String json) {
        return LicenseGrant.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isSuccess();
    }
}

package it.g4l1le07.farmersexchange.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.compat.ffb.FfbMarketHooks;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.data.MarketLicense;
import it.g4l1le07.farmersexchange.license.MarketLicenses;
import it.g4l1le07.farmersexchange.network.LicenseSyncPayload;
import it.g4l1le07.farmersexchange.network.SyncedLicenses;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.price.PriceSources;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.blay09.mods.farmingforblockheads.FarmingForBlockheads;
import net.blay09.mods.farmingforblockheads.api.Payment;
import net.blay09.mods.farmingforblockheads.menu.MarketMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Licenses on a real market menu of Farming for Blockheads. The test data pack sells three hoes
 * for 2 emeralds each: the diamond hoe needs the "farmer" license (item entry), the golden hoe
 * the "company" license (tag entry), the wooden hoe nothing.
 *
 * <p>Registered from {@link GameTestRegistration} only when Farming for Blockheads is installed:
 * this class cannot even be loaded without it.
 */
@PrefixGameTestTemplate(false)
public final class MarketLicenseGameTests {
    private static final String NAMESPACE = FarmersExchange.MOD_ID;
    private static final ResourceLocation PRESET = id("test");
    private static final ResourceLocation LICENSED = id("market_test/licensed");
    private static final ResourceLocation BY_TAG = id("market_test/by_tag");
    private static final ResourceLocation FREE = id("market_test/free");
    private static final String FARMER = "exchange_test_farmer";
    private static final String COMPANY = "exchange_test_company";
    /** Slots of the market menu: what the player pays with, and the basket with the offer. */
    private static final int PAYMENT = 0;
    private static final int BASKET = 1;

    private MarketLicenseGameTests() {
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "license_data")
    public static void licensesComeFromTheDataMap(GameTestHelper helper) {
        MarketLicense farmer = FarmersExchangeDataMaps.licenseOf(Items.DIAMOND_HOE);
        helper.assertTrue(farmer != null && farmer.stage().equals(FARMER), "diamond hoe: " + farmer);
        helper.assertTrue(farmer.displayName().getString().equals("Farmer"), "the given name: " + farmer.displayName().getString());

        MarketLicense company = FarmersExchangeDataMaps.licenseOf(Items.GOLDEN_HOE);
        helper.assertTrue(company != null && company.stage().equals(COMPANY), "golden hoe, through a tag: " + company);
        helper.assertTrue(company.displayName().getString().equals(COMPANY),
                "without a name and a translation the stage is shown: " + company.displayName().getString());

        helper.assertTrue(FarmersExchangeDataMaps.licenseOf(Items.WOODEN_HOE) == null, "the wooden hoe needs no license");
        helper.assertTrue(MarketLicenses.required(ItemStack.EMPTY) == null, "an empty stack needs no license");

        // what a data pack may write
        helper.assertTrue(parse("{\"stage\": \"licenza_agricoltore\", \"name\": {\"text\": \"Agricoltore\"}}"), "a text component as name");
        helper.assertTrue(parse("{\"stage\": \"licenza_impresa\"}"), "no name");
        helper.assertTrue(!parse("{\"stage\": \"\"}"), "an empty stage");
        helper.assertTrue(!parse("{\"stage\": \"two words\"}"), "a stage that /tag cannot give");
        helper.assertTrue(!parse("{\"name\": \"Agricoltore\"}"), "no stage");
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "license_hook")
    public static void theMarketHookIsInPlace(GameTestHelper helper) {
        // The server start loaded the menu class, which is when the hook goes in.
        HookStatus.State state = HookStatus.get(HookStatus.FFB_MARKET_LICENSE);
        helper.assertTrue(state == HookStatus.State.APPLIED, "license hook on " + MarketMenu.class.getSimpleName() + ": " + state);
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "market_price_text")
    public static void offersPaidInCoinsShowTheirValue(GameTestHelper helper) {
        HookStatus.State state = HookStatus.get(HookStatus.FFB_PAYMENT_TEXT);
        helper.assertTrue(state == HookStatus.State.APPLIED, "price text hook: " + state);
        // with the Selling Bin the coins are emeralds (100) and blocks of emerald (900): two blocks are 18 emeralds
        String blocks = FarmingForBlockheads.getDefaultPaymentComponent(payment(Items.EMERALD_BLOCK, 2)).getString();
        if (!PriceSources.coins().isEmpty()) {
            String expected = PriceFormat.PLAYERS.price(1800).getString();
            helper.assertTrue(blocks.equals(expected), "two blocks of emerald: " + blocks + ", expected " + expected);
        }
        // what is not a coin keeps the text of the market
        Payment wheat = payment(Items.WHEAT, 3);
        helper.assertTrue(FfbMarketHooks.paymentText(wheat) == null, "wheat is not a coin");
        helper.assertTrue(FarmingForBlockheads.getDefaultPaymentComponent(wheat).getContents() instanceof TranslatableContents text
                        && text.getKey().equals("tooltip.farmingforblockheads.payment_item"),
                "the market's own text for wheat");
        helper.succeed();
    }

    private static Payment payment(Item item, int count) {
        return new Payment() {
            @Override
            public Ingredient ingredient() {
                return Ingredient.of(item);
            }

            @Override
            public int count() {
                return count;
            }

            @Override
            public Optional<Component> tooltip() {
                return Optional.empty();
            }
        };
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "license_basket")
    public static void aLockedOfferShowsItsPriceButStaysInTheBasket(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MarketMenu menu = openMarket(helper, player);
        select(menu, LICENSED, 5);
        Slot basket = menu.getSlot(BASKET);
        helper.assertTrue(menu.getSelectedRecipe() != null && menu.getSelectedRecipe().id().equals(LICENSED), "the offer can be selected");
        helper.assertTrue(basket.getItem().is(Items.DIAMOND_HOE), "the basket shows what the offer sells");
        helper.assertTrue(!menu.isReadyToBuy(), "no license, no purchase");
        helper.assertTrue(!basket.mayPickup(player), "the basket must refuse");

        // every way the game has of taking an item out of a slot
        for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW)) {
            for (int button : new int[] {0, 1}) {
                menu.clicked(BASKET, button, click, player);
                helper.assertTrue(menu.getCarried().isEmpty(), click + " " + button + " put the item on the cursor");
                helper.assertTrue(basket.getItem().is(Items.DIAMOND_HOE), click + " " + button + " emptied the basket");
            }
        }
        helper.assertTrue(menu.quickMoveStack(player, BASKET).isEmpty(), "shift-click straight into the menu");
        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND_HOE) == 0, "the hoe reached the inventory");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4)).isEmpty(),
                "the hoe was thrown on the ground");
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().getCount() == 5, "nothing must be paid");

        // the same offer, once the license is there
        player.addTag(FARMER);
        helper.assertTrue(menu.isReadyToBuy(), "with the license the offer can be bought");
        menu.clicked(BASKET, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.DIAMOND_HOE), "bought: " + menu.getCarried());
        helper.assertTrue(menu.getSlot(PAYMENT).getItem().getCount() == 3, "paid 2 emeralds: " + menu.getSlot(PAYMENT).getItem());
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "license_offers")
    public static void eachLicenseOpensItsOwnOffers(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MarketMenu menu = openMarket(helper, player);

        select(menu, FREE, 5);
        helper.assertTrue(menu.isReadyToBuy(), "an offer without a license");

        select(menu, BY_TAG, 5);
        player.addTag(FARMER);
        helper.assertTrue(!menu.isReadyToBuy(), "the farmer license does not open the company offers");
        player.addTag(COMPANY);
        helper.assertTrue(menu.isReadyToBuy(), "the company license, given to the hoe through a tag");
        player.removeTag(COMPANY);
        helper.assertTrue(!menu.isReadyToBuy(), "a license taken away locks again");

        // the market's own rule still holds: a license does not make up for the price
        player.addTag(COMPANY);
        // selecting an offer put the emeralds of the previous one back in the inventory
        player.getInventory().clearContent();
        menu.getSlot(PAYMENT).set(new ItemStack(Items.EMERALD, 1));
        helper.assertTrue(!menu.isReadyToBuy(), "1 emerald for a price of 2");
        helper.succeed();
    }

    @GameTest(templateNamespace = NAMESPACE, template = "empty", batch = "license_sync")
    public static void theClientLearnsWhichLicensesThePlayerOwns(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.addTag(FARMER);
        player.addTag("some_tag_of_another_mod");
        Set<String> owned = MarketLicenses.ownedStages(player);
        helper.assertTrue(owned.equals(Set.of(FARMER)), "only the licenses the market asks for: " + owned);

        LicenseSyncPayload decoded = roundTrip(new LicenseSyncPayload(owned, 4200));
        helper.assertTrue(decoded.owned().equals(owned) && decoded.bankBalance() == 4200, "after the network: " + decoded);
        try {
            SyncedLicenses.clear();
            helper.assertTrue(!SyncedLicenses.known(), "nothing known before the server speaks");
            SyncedLicenses.accept(decoded.owned(), decoded.bankBalance());
            helper.assertTrue(SyncedLicenses.known(), "known once the server spoke");
            helper.assertTrue(SyncedLicenses.bankBalance() == 4200, "bank: " + SyncedLicenses.bankBalance());
            helper.assertTrue(SyncedLicenses.owns(FARMER) && !SyncedLicenses.owns(COMPANY), "what the client knows");
            SyncedLicenses.accept(roundTrip(new LicenseSyncPayload(Set.of())).owned());
            helper.assertTrue(!SyncedLicenses.owns(FARMER) && SyncedLicenses.bankBalance() == 0, "a new packet replaces the old one");
        } finally {
            SyncedLicenses.clear();
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    private static MarketMenu openMarket(GameTestHelper helper, Player player) {
        // The test preset is unknown to the market: the menu takes it the way a server-enabled preset is taken.
        return new MarketMenu(0, player.getInventory(), helper.absolutePos(BlockPos.ZERO), Set.of(PRESET), Set.of());
    }

    /** Selects an offer as a click on it does on the server, then puts emeralds in the payment slot. */
    private static void select(MarketMenu menu, ResourceLocation offer, int emeralds) {
        menu.selectMarketEntry(offer, false);
        menu.getSlot(PAYMENT).set(new ItemStack(Items.EMERALD, emeralds));
    }

    private static boolean parse(String json) {
        return MarketLicense.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isSuccess();
    }

    private static LicenseSyncPayload roundTrip(LicenseSyncPayload payload) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            LicenseSyncPayload.STREAM_CODEC.encode(buffer, payload);
            LicenseSyncPayload decoded = LicenseSyncPayload.STREAM_CODEC.decode(buffer);
            if (buffer.isReadable()) {
                throw new IllegalStateException(buffer.readableBytes() + " bytes left after decoding");
            }
            return decoded;
        } finally {
            buffer.release();
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path);
    }
}

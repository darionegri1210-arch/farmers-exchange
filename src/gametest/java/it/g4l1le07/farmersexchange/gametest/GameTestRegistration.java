package it.g4l1le07.farmersexchange.gametest;

import it.g4l1le07.farmersexchange.FarmersExchange;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Registers the test classes that need an optional mod (the others are found by NeoForge through
 * their {@code @GameTestHolder} annotation), and the data pack of the tests that must load last.
 */
@EventBusSubscriber(modid = FarmersExchange.MOD_ID)
public final class GameTestRegistration {
    /**
     * Pack ids sort after {@code mod/selling_bin:...}: the game test server enables every pack in
     * id order, so this one is applied after the built-in packs of the Selling Bin.
     */
    private static final String LATE_PACK_ID = "zz_farmers_exchange_tests";
    private static final String LATE_PACK_PATH = "exchange_test_packs/late";

    private GameTestRegistration() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded("selling_bin")) {
            event.register(SellingBinGameTests.class);
        }
        if (ModList.get().isLoaded("farmingforblockheads")) {
            event.register(MarketLicenseGameTests.class);
            if (ModList.get().isLoaded("selling_bin")) {
                event.register(MarketPaymentGameTests.class);
            }
        }
        if (ModList.get().isLoaded("vinery") && ModList.get().isLoaded("selling_bin")) {
            event.register(WineAgingGameTests.class);
        }
    }

    /**
     * The game test server enables every available data pack, the optional built-in packs of the
     * Selling Bin too. Two of them would change the values the tests rely on: "Foods" prices the
     * honey bottle, "Vinery Wine" prices wine with the Selling Bin's wine age processor, which fails
     * with Vinery 1.5.6. This pack, applied after them, sets those values back, and prices the four
 * products of the out-of-season test (a built-in pack prices the cookie).
     */
    @SubscribeEvent
    public static void addLatePack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        Path root = ModList.get().getModFileById(FarmersExchange.MOD_ID).getFile().findResource(LATE_PACK_PATH);
        PackLocationInfo location = new PackLocationInfo(LATE_PACK_ID, Component.literal("Farmers' Exchange tests (late)"),
                PackSource.BUILT_IN, Optional.empty());
        Pack pack = Pack.readMetaAndCreate(location, BuiltInPackSource.fromName(info -> new PathPackResources(info, root)),
                PackType.SERVER_DATA, new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack != null) {
            event.addRepositorySource(consumer -> consumer.accept(pack));
        }
    }
}

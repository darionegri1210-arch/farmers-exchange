package it.g4l1le07.farmsim.gametest;

import it.g4l1le07.farmsim.FarmSimCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Registers the test classes that need an optional mod. The others are found by NeoForge through
 * their {@code @GameTestHolder} annotation.
 */
@EventBusSubscriber(modid = FarmSimCore.MOD_ID)
public final class GameTestRegistration {
    private GameTestRegistration() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded("selling_bin")) {
            event.register(SellingBinGameTests.class);
        }
        if (ModList.get().isLoaded("farmingforblockheads")) {
            event.register(MarketLicenseGameTests.class);
        }
    }
}

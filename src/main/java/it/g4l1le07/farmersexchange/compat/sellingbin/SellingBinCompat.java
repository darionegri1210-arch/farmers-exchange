package it.g4l1le07.farmersexchange.compat.sellingbin;

import com.wdiscute.sellingbin.bin.Currency;
import com.wdiscute.sellingbin.bin.SellingBinBlockEntity;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.price.CurrencyUnit;
import it.g4l1le07.farmersexchange.price.PriceSources;
import java.util.List;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * Integration with wd's Selling Bin. Call {@link #init()} only when the mod is loaded: the method
 * bodies below reference its classes.
 */
public final class SellingBinCompat {
    public static final String MOD_ID = "selling_bin";

    private static boolean hookProblemLogged;
    private static boolean storedProblemLogged;

    private SellingBinCompat() {
    }

    public static void init() {
        // Value of one piece: data map base value, processors and the global multiplier of the
        // Selling Bin config. The seasonal price is already inside the data map.
        PriceSources.register(Currency::calculateValueFromSingleStack);
        PriceSources.setCoins(SellingBinCompat::coins);
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, event -> checkSellHook());
        FarmersExchange.LOGGER.info("wd's Selling Bin found: using its sell values as base prices");
    }

    private static List<CurrencyUnit> coins() {
        // Sorted by value, smallest first; a single placeholder with no item when none is defined.
        return Currency.getCurrencies().stream()
                .filter(currency -> currency.item() != Items.AIR && currency.value() > 0)
                .map(currency -> new CurrencyUnit(currency.item(), currency.value()))
                .toList();
    }

    /**
     * Loads the bin class, which is when the sell hook goes in, and reports once if it did not:
     * after an update of the Selling Bin the game must still start, with a clear message.
     */
    private static void checkSellHook() {
        String binClass = SellingBinBlockEntity.class.getName();
        HookStatus.State state = HookStatus.get(HookStatus.SELLING_BIN_SELL);
        if (!state.usable() && !hookProblemLogged) {
            hookProblemLogged = true;
            String version = ModList.get().getModContainerById(MOD_ID)
                    .map(container -> container.getModInfo().getVersion().toString())
                    .orElse("?");
            FarmersExchange.LOGGER.error("Could not hook the sell method of wd's Selling Bin {} ({}: {}). "
                            + "Items sell at their base price: market saturation is inactive until Farmers' Exchange supports this version.",
                    version, binClass, state);
        }
        String currencyClass = Currency.class.getName();
        HookStatus.State stored = HookStatus.get(HookStatus.SELLING_BIN_STORED);
        if (!stored.usable() && !storedProblemLogged) {
            storedProblemLogged = true;
            FarmersExchange.LOGGER.warn("The stored value tooltip of the Selling Bin keeps its own text ({}: {})", currencyClass, stored);
        }
    }
}

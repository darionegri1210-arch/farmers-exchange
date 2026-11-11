package it.g4l1le07.farmsim.compat.sellingbin;

import com.wdiscute.sellingbin.bin.Currency;
import com.wdiscute.sellingbin.bin.SellingBinBlockEntity;
import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.bootstrap.HookStatus;
import it.g4l1le07.farmsim.price.CurrencyUnit;
import it.g4l1le07.farmsim.price.PriceSources;
import java.util.List;
import java.util.Optional;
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

    private SellingBinCompat() {
    }

    public static void init() {
        // Value of one piece: data map base value, processors and the global multiplier of the
        // Selling Bin config. The seasonal price is already inside the data map.
        PriceSources.register(Currency::calculateValueFromSingleStack);
        PriceSources.setCurrencyUnit(SellingBinCompat::smallestCurrency);
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, event -> checkSellHook());
        FarmSimCore.LOGGER.info("wd's Selling Bin found: using its sell values as base prices");
    }

    private static Optional<CurrencyUnit> smallestCurrency() {
        // Sorted by value, smallest first; a single placeholder with no item when none is defined.
        List<Currency> currencies = Currency.getCurrencies();
        if (currencies.isEmpty()) {
            return Optional.empty();
        }
        Currency smallest = currencies.getFirst();
        if (smallest.item() == Items.AIR || smallest.value() <= 0) {
            return Optional.empty();
        }
        return Optional.of(new CurrencyUnit(smallest.item(), smallest.value()));
    }

    /**
     * Loads the bin class, which is when the sell hook goes in, and reports once if it did not:
     * after an update of the Selling Bin the game must still start, with a clear message.
     */
    private static void checkSellHook() {
        String binClass = SellingBinBlockEntity.class.getName();
        HookStatus.State state = HookStatus.get(HookStatus.SELLING_BIN_SELL);
        if (state != HookStatus.State.APPLIED && !hookProblemLogged) {
            hookProblemLogged = true;
            String version = ModList.get().getModContainerById(MOD_ID)
                    .map(container -> container.getModInfo().getVersion().toString())
                    .orElse("?");
            FarmSimCore.LOGGER.error("Could not hook the sell method of wd's Selling Bin {} ({}: {}). "
                            + "Items sell at their base price: market saturation is inactive until FarmSim Core supports this version.",
                    version, binClass, state);
        }
    }
}

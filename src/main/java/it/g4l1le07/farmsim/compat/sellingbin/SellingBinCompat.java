package it.g4l1le07.farmsim.compat.sellingbin;

import com.wdiscute.sellingbin.bin.Currency;
import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.price.PriceSources;

/**
 * Integration with wd's Selling Bin. Call {@link #init()} only when the mod is loaded: the method
 * bodies below reference its classes.
 */
public final class SellingBinCompat {
    public static final String MOD_ID = "selling_bin";

    private SellingBinCompat() {
    }

    public static void init() {
        // Value of one piece: data map base value, processors and the global multiplier of the
        // Selling Bin config. The seasonal price is already inside the data map.
        PriceSources.register(Currency::calculateValueFromSingleStack);
        FarmSimCore.LOGGER.info("wd's Selling Bin found: using its sell values as base prices");
    }
}

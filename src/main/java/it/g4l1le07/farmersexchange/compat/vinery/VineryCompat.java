package it.g4l1le07.farmersexchange.compat.vinery;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.aging.AgePricing;
import it.g4l1le07.farmersexchange.aging.AgeSource;
import it.g4l1le07.farmersexchange.aging.AgingHint;
import it.g4l1le07.farmersexchange.data.AgingEntry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Integration with [Let's Do] Vinery: wine ages for the {@code farmers_exchange:aging} data map. Call
 * {@link #init()} only when Vinery is loaded. Vinery is reached by reflection only (see
 * {@link VineryAgeAccess}), so a Vinery update can never stop the game from starting.
 */
public final class VineryCompat {
    public static final String MOD_ID = "vinery";

    private VineryCompat() {
    }

    public static void init() {
        VineryAgeAccess access = VineryAgeAccess.bind(
                VineryCompat.class.getClassLoader(), VineryAgeAccess.WINE_YEARS, VineryAgeAccess.PLATFORM_HELPER,
                ItemStack.class, Level.class, (message, cause) -> FarmersExchange.LOGGER.error(message, cause));
        String version = ModList.get().getModContainerById(MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("?");
        if (!access.ready()) {
            FarmersExchange.LOGGER.error("Could not read wine ages from Vinery {} ({}). Wines sell at their base price:"
                    + " aging prices are inactive until Farmers' Exchange supports this version.", version, access.problem());
            return;
        }
        if (access.settingsProblem() != null) {
            FarmersExchange.LOGGER.warn("Could not read the aging settings of Vinery {} ({}): tooltips only say that wine ages"
                    + " faster in a cellar.", version, access.settingsProblem());
        }
        AgePricing.register(AgingEntry.VINERY, new AgeSource() {
            @Override
            public int years(ItemStack stack, Level level) {
                return access.years(stack, level);
            }

            @Override
            public AgingHint hint() {
                return access.hint();
            }
        });
        FarmersExchange.LOGGER.info("Vinery {} found: wine prices follow their age (data map farmers_exchange:aging)", version);
    }
}

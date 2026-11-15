package it.g4l1le07.farmsim.compat.vinery;

import it.g4l1le07.farmsim.FarmSimCore;
import it.g4l1le07.farmsim.aging.AgePricing;
import it.g4l1le07.farmsim.aging.AgeSource;
import it.g4l1le07.farmsim.aging.AgingHint;
import it.g4l1le07.farmsim.data.AgingEntry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Integration with [Let's Do] Vinery: wine ages for the {@code farmsim_core:aging} data map. Call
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
                ItemStack.class, Level.class, (message, cause) -> FarmSimCore.LOGGER.error(message, cause));
        String version = ModList.get().getModContainerById(MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("?");
        if (!access.ready()) {
            FarmSimCore.LOGGER.error("Could not read wine ages from Vinery {} ({}). Wines sell at their base price:"
                    + " aging prices are inactive until FarmSim Core supports this version.", version, access.problem());
            return;
        }
        if (access.settingsProblem() != null) {
            FarmSimCore.LOGGER.warn("Could not read the aging settings of Vinery {} ({}): tooltips only say that wine ages"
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
        FarmSimCore.LOGGER.info("Vinery {} found: wine prices follow their age (data map farmsim_core:aging)", version);
    }
}

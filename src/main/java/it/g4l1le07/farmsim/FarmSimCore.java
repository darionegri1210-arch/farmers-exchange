package it.g4l1le07.farmsim;

import com.mojang.logging.LogUtils;
import it.g4l1le07.farmsim.command.FarmSimCommands;
import it.g4l1le07.farmsim.compat.sellingbin.SellingBinCompat;
import it.g4l1le07.farmsim.config.FarmSimConfig;
import it.g4l1le07.farmsim.season.SeasonTracker;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(FarmSimCore.MOD_ID)
public final class FarmSimCore {
    public static final String MOD_ID = "farmsim_core";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FarmSimCore(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, FarmSimConfig.SERVER_SPEC);

        NeoForge.EVENT_BUS.register(SeasonTracker.get());
        NeoForge.EVENT_BUS.addListener(FarmSimCommands::register);

        // Classes under compat.* touch optional mods: only reach them when the mod is there.
        if (ModList.get().isLoaded(SellingBinCompat.MOD_ID)) {
            SellingBinCompat.init();
        }
    }
}

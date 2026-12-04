package it.g4l1le07.farmersexchange.season;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Bone meal growth out of season. With Serene Seasons set to "Can't grow"
 * ({@code out_of_season_crop_behavior = 1}) a crop out of season ignores random ticks and a
 * player's bone meal, but not the growth other code starts by calling
 * {@code BonemealableBlock.performBonemeal} itself. Two ways in:
 *
 * <ul>
 *   <li>everything that goes through {@code BoneMealItem.applyBonemeal} (dispensers, Create's
 *       deployer, any mod using vanilla bone meal) fires NeoForge's {@link BonemealEvent}, which is
 *       refused here;</li>
 *   <li>the mods that call {@code performBonemeal} directly are wrapped one by one (mixins under
 *       {@code mixin.farmandcharm}, {@code meadow}, {@code farmersdelight}, {@code sliceanddice}),
 *       see {@link #GUARDS}.</li>
 * </ul>
 *
 * The rule is the one of Serene Seasons ({@link SereneSeasonsFertility}): crops in season, under
 * greenhouse glass, or without a season tag grow as before.
 */
public final class OutOfSeasonGrowth {
    /** Serene Seasons' "Can't grow": the only setting this guard follows. */
    private static final int CANT_GROW = 1;

    /** A wrapped call to performBonemeal in another mod. */
    private record Guard(String hook, String modId, String targetClass, String name) {
    }

    private static final List<Guard> GUARDS = List.of(
            new Guard(HookStatus.GROWTH_FERTILIZER, "farm_and_charm",
                    "net.satisfy.farm_and_charm.core.item.FertilizerItem", "Farm & Charm fertilizer"),
            new Guard(HookStatus.GROWTH_FERTILIZED_FARMLAND, "farm_and_charm",
                    "net.satisfy.farm_and_charm.core.block.FertilizedFarmlandBlock", "Farm & Charm fertilized farmland"),
            new Guard(HookStatus.GROWTH_FERTILIZED_SOIL, "farm_and_charm",
                    "net.satisfy.farm_and_charm.core.block.FertilizedSoilBlock", "Farm & Charm fertilized soil"),
            new Guard(HookStatus.GROWTH_WATERING_CAN, "meadow",
                    "net.satisfy.meadow.core.item.WateringCanItem", "Meadow watering can"),
            new Guard(HookStatus.GROWTH_WATERING_CAN_AREA, "meadow",
                    "net.satisfy.meadow.core.item.WateringCanItem", "Meadow watering can (under water)"),
            new Guard(HookStatus.GROWTH_RICH_SOIL, "farmersdelight",
                    "vectorwing.farmersdelight.common.block.RichSoilBlock", "Farmer's Delight rich soil"),
            new Guard(HookStatus.GROWTH_SPRINKLER, "sliceanddice",
                    "com.possible_triangle.sliceanddice.block.sprinkler.actions.FertilizerAction$Type", "Slice & Dice sprinkler"));

    private OutOfSeasonGrowth() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BonemealEvent.class, OutOfSeasonGrowth::onBonemeal);
        // Started, not about to start: the server config, with the switch of this guard, is loaded by then.
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> logStatus());
    }

    /**
     * False when this growth must not happen: the guard is on, Serene Seasons says "Can't grow"
     * and the crop is out of season here. Called by the wrapped mods with the crop's position and
     * state, on the server.
     */
    public static boolean mayGrow(Level level, BlockPos pos, BlockState state) {
        if (!FarmersExchangeConfig.outOfSeasonGrowthGuard() || SereneSeasonsFertility.behavior() != CANT_GROW) {
            return true;
        }
        return !SereneSeasonsFertility.outOfSeason(level, pos, state);
    }

    /** Vanilla bone meal: refused like Serene Seasons refuses it to a player. */
    private static void onBonemeal(BonemealEvent event) {
        if (event.isValidBonemealTarget() && !mayGrow(event.getLevel(), event.getPos(), event.getState())) {
            event.setSuccessful(false);
        }
    }

    /**
     * One line at server start, so a mod update that breaks a hook shows at once. The classes are
     * loaded first (not initialized): a mixin goes in only when its target class loads.
     */
    private static void logStatus() {
        int active = 0;
        List<String> missing = new ArrayList<>();
        for (Guard guard : GUARDS) {
            if (ModList.get().isLoaded(guard.modId())) {
                try {
                    Class.forName(guard.targetClass(), false, OutOfSeasonGrowth.class.getClassLoader());
                } catch (ClassNotFoundException | LinkageError e) {
                    // Reported below as not active.
                }
            }
            HookStatus.State state = HookStatus.get(guard.hook());
            if (state.usable()) {
                active++;
            } else {
                missing.add(guard.name() + (state == HookStatus.State.ABSENT ? " (mod not installed)" : " (unsupported version)"));
            }
        }
        String hooks = active + "/" + GUARDS.size() + " hooks active";
        if (!missing.isEmpty()) {
            hooks += "; not guarded: " + String.join(", ", missing);
        }
        String problem = SereneSeasonsFertility.problem();
        if (problem != null) {
            FarmersExchange.LOGGER.warn("Out-of-season growth guard: off, the crop rule of Serene Seasons was not found ({}); {}", problem, hooks);
        } else if (!FarmersExchangeConfig.outOfSeasonGrowthGuard()) {
            FarmersExchange.LOGGER.info("Out-of-season growth guard: off in the config; {}", hooks);
        } else if (missing.stream().anyMatch(line -> line.endsWith("(unsupported version)"))) {
            FarmersExchange.LOGGER.warn("Out-of-season growth guard: {}", hooks);
        } else {
            FarmersExchange.LOGGER.info("Out-of-season growth guard: {} (follows Serene Seasons out_of_season_crop_behavior = 1)", hooks);
        }
    }
}

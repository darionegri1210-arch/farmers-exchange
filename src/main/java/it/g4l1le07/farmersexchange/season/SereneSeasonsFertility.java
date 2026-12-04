package it.g4l1le07.farmersexchange.season;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The rule Serene Seasons applies to crops out of season, taken from its own code: Serene Seasons
 * has no API for it. Checked on 10.1.0.9, where {@code SeasonalCropGrowthHandler} does, for a
 * random tick and for a player's bone meal:
 *
 * <ol>
 *   <li>nothing unless {@code seasonal_crops} is on and the block is a listed crop
 *       ({@code ModFertility.isCrop}, from the season tags of blocks);</li>
 *   <li>nothing if the crop is fertile here and now ({@code ModFertility.isCropFertile}: season,
 *       tropical and infertile biomes, blacklisted biomes and dimensions, underground level);</li>
 *   <li>nothing under greenhouse glass ({@code isGlassAboveBlock}, private: called by reflection
 *       so the rule stays theirs);</li>
 *   <li>otherwise {@code out_of_season_crop_behavior} decides.</li>
 * </ol>
 *
 * Everything is looked up once, by name. If a later Serene Seasons moves any of it, {@link #problem()}
 * says what is missing and the guard stays off instead of crashing.
 */
public final class SereneSeasonsFertility {
    private static final String CONFIG = "sereneseasons.init.ModConfig";
    private static final String FERTILITY_CONFIG = "sereneseasons.config.FertilityConfig";
    private static final String FERTILITY = "sereneseasons.init.ModFertility";
    private static final String GROWTH_HANDLER = "sereneseasons.season.SeasonalCropGrowthHandler";

    private static final Handles HANDLES;
    @Nullable
    private static final String PROBLEM;

    private record Handles(Field fertility, Field seasonalCrops, Field behavior, MethodHandle isCrop,
                           MethodHandle isCropFertile, MethodHandle glassAbove) {
    }

    static {
        Handles handles = null;
        String problem = null;
        try {
            ClassLoader loader = SereneSeasonsFertility.class.getClassLoader();
            Class<?> config = Class.forName(CONFIG, false, loader);
            Class<?> fertilityConfig = Class.forName(FERTILITY_CONFIG, false, loader);
            Class<?> fertility = Class.forName(FERTILITY, false, loader);
            Class<?> handler = Class.forName(GROWTH_HANDLER, false, loader);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Method glass = handler.getDeclaredMethod("isGlassAboveBlock", Level.class, BlockPos.class);
            glass.setAccessible(true);
            handles = new Handles(
                    config.getField("fertility"),
                    fertilityConfig.getField("seasonalCrops"),
                    fertilityConfig.getField("outOfSeasonCropBehavior"),
                    lookup.findStatic(fertility, "isCrop", MethodType.methodType(boolean.class, BlockState.class)),
                    lookup.findStatic(fertility, "isCropFertile",
                            MethodType.methodType(boolean.class, String.class, Level.class, BlockPos.class)),
                    MethodHandles.lookup().unreflect(glass));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            problem = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        HANDLES = handles;
        PROBLEM = problem;
    }

    private SereneSeasonsFertility() {
    }

    /** Null when everything was found; otherwise what is missing in this Serene Seasons. */
    @Nullable
    public static String problem() {
        return PROBLEM;
    }

    /**
     * {@code out_of_season_crop_behavior}, or -1 when seasonal crops are off, the config is not
     * loaded yet or the rule could not be found.
     */
    public static int behavior() {
        if (HANDLES == null) {
            return -1;
        }
        try {
            Object config = HANDLES.fertility().get(null);
            if (config == null || !HANDLES.seasonalCrops().getBoolean(config)) {
                return -1;
            }
            return HANDLES.behavior().getInt(config);
        } catch (IllegalAccessException e) {
            return -1;
        }
    }

    /**
     * True when Serene Seasons would stop this crop from growing here and now: a listed crop, not
     * fertile in this season and place, and not under greenhouse glass. Says nothing about the
     * behavior setting.
     */
    public static boolean outOfSeason(Level level, BlockPos pos, BlockState state) {
        if (HANDLES == null) {
            return false;
        }
        try {
            if (!(boolean) HANDLES.isCrop().invokeExact(state)) {
                return false;
            }
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            if ((boolean) HANDLES.isCropFertile().invokeExact(id, level, pos)) {
                return false;
            }
            return !(boolean) HANDLES.glassAbove().invokeExact(level, pos);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException("Serene Seasons fertility check failed", e);
        }
    }
}

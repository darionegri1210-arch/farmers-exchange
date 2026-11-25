package it.g4l1le07.farmersexchange.compat.vinery;

import it.g4l1le07.farmersexchange.aging.AgingHint;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import org.jetbrains.annotations.Nullable;

/**
 * Reads the age of Vinery wine through its public static methods, found by name when the game
 * starts. No class of this mod refers to a Vinery class: if a Vinery update moves or renames one,
 * nothing fails to load, {@link #problem()} says what is missing and wines keep their base price.
 *
 * <p>Plain Java: the item stack and level types are passed to {@link #bind}, so the lookup can be
 * tested with stand-in classes.
 *
 * <p>Vinery 1.5.6, checked with javap: {@code WineYears.hasWineYear(ItemStack)},
 * {@code WineYears.getWineAgeYears(ItemStack, Level)} (whole years, the number its own tooltip
 * shows) and, for the tooltip hint, the config getters of {@code PlatformHelper}.
 */
public final class VineryAgeAccess {
    public static final String WINE_YEARS = "net.satisfy.vinery.core.wine.WineYears";
    public static final String PLATFORM_HELPER = "net.satisfy.vinery.platform.PlatformHelper";

    /**
     * The aging settings of the Vinery config.
     *
     * @param agingEnabled     {@code enableWineAging}
     * @param onlyInStorage    {@code ageOnlyInStorage}: wine ages only in racks, boxes, shelves and
     *                         placed bottles
     * @param cellarMultiplier {@code cellarAgingMultiplier}: how much faster in storage without sky light
     */
    public record Settings(boolean agingEnabled, boolean onlyInStorage, double cellarMultiplier) {
    }

    @Nullable
    private final MethodHandle hasWineYear;
    @Nullable
    private final MethodHandle wineAgeYears;
    @Nullable
    private final MethodHandle agingEnabled;
    @Nullable
    private final MethodHandle onlyInStorage;
    @Nullable
    private final MethodHandle cellarMultiplier;
    @Nullable
    private final String problem;
    @Nullable
    private final String settingsProblem;
    private final BiConsumer<String, Throwable> errorLog;
    private final AtomicBoolean ageFailureLogged = new AtomicBoolean();
    private final AtomicBoolean settingsFailureLogged = new AtomicBoolean();

    private VineryAgeAccess(@Nullable MethodHandle hasWineYear, @Nullable MethodHandle wineAgeYears, @Nullable String problem,
                            @Nullable MethodHandle agingEnabled, @Nullable MethodHandle onlyInStorage,
                            @Nullable MethodHandle cellarMultiplier, @Nullable String settingsProblem,
                            BiConsumer<String, Throwable> errorLog) {
        this.hasWineYear = hasWineYear;
        this.wineAgeYears = wineAgeYears;
        this.problem = problem;
        this.agingEnabled = agingEnabled;
        this.onlyInStorage = onlyInStorage;
        this.cellarMultiplier = cellarMultiplier;
        this.settingsProblem = settingsProblem;
        this.errorLog = errorLog;
    }

    /**
     * Looks up the methods. Never throws: what cannot be found ends up in {@link #problem()} or
     * {@link #settingsProblem()}.
     *
     * @param errorLog told once if a call into Vinery fails later (message and cause)
     */
    public static VineryAgeAccess bind(ClassLoader loader, String wineYearsClass, String settingsClass,
                                       Class<?> stackType, Class<?> levelType, BiConsumer<String, Throwable> errorLog) {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        MethodHandle hasWineYear = null;
        MethodHandle wineAgeYears = null;
        String problem;
        try {
            Class<?> wineYears = Class.forName(wineYearsClass, false, loader);
            hasWineYear = find(lookup, wineYears, "hasWineYear", MethodType.methodType(boolean.class, stackType))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            wineAgeYears = find(lookup, wineYears, "getWineAgeYears", MethodType.methodType(int.class, stackType, levelType))
                    .asType(MethodType.methodType(int.class, Object.class, Object.class));
            problem = null;
        } catch (ReflectiveOperationException | LinkageError e) {
            problem = describe(wineYearsClass, e);
            hasWineYear = null;
            wineAgeYears = null;
        }

        MethodHandle enabled = null;
        MethodHandle storage = null;
        MethodHandle cellar = null;
        String settingsProblem;
        try {
            Class<?> settings = Class.forName(settingsClass, false, loader);
            enabled = find(lookup, settings, "isWineAgingEnabled", MethodType.methodType(boolean.class));
            storage = find(lookup, settings, "shouldWineAgeOnlyInStorage", MethodType.methodType(boolean.class));
            cellar = find(lookup, settings, "getCellarAgingMultiplier", MethodType.methodType(double.class));
            settingsProblem = null;
        } catch (ReflectiveOperationException | LinkageError e) {
            settingsProblem = describe(settingsClass, e);
            enabled = null;
            storage = null;
            cellar = null;
        }
        return new VineryAgeAccess(hasWineYear, wineAgeYears, problem, enabled, storage, cellar, settingsProblem, errorLog);
    }

    /** True when wine ages can be read. */
    public boolean ready() {
        return problem == null;
    }

    /** Why wine ages cannot be read, or null when they can. */
    @Nullable
    public String problem() {
        return problem;
    }

    /** Why the aging settings cannot be read, or null when they can. */
    @Nullable
    public String settingsProblem() {
        return settingsProblem;
    }

    /**
     * Whole years of the wine, as Vinery shows them; {@code -1} when the stack has no age (not a
     * wine, or a wine never brewed, for example from the creative menu), when the level is not
     * known or when Vinery fails.
     */
    public int years(Object stack, @Nullable Object level) {
        MethodHandle has = hasWineYear;
        MethodHandle age = wineAgeYears;
        if (has == null || age == null || level == null) {
            return -1;
        }
        try {
            if (!(boolean) has.invokeExact(stack)) {
                return -1;
            }
            return Math.max(0, (int) age.invokeExact(stack, level));
        } catch (Throwable e) {
            rethrowFatal(e);
            if (ageFailureLogged.compareAndSet(false, true)) {
                errorLog.accept("Vinery failed while reading the age of a wine: wines sell at their base price."
                        + " Further failures are not logged.", e);
            }
            return -1;
        }
    }

    /** The aging settings of the Vinery config, or null when they cannot be read. */
    @Nullable
    public Settings settings() {
        MethodHandle enabled = agingEnabled;
        MethodHandle storage = onlyInStorage;
        MethodHandle cellar = cellarMultiplier;
        if (enabled == null || storage == null || cellar == null) {
            return null;
        }
        try {
            return new Settings((boolean) enabled.invokeExact(), (boolean) storage.invokeExact(), (double) cellar.invokeExact());
        } catch (Throwable e) {
            rethrowFatal(e);
            if (settingsFailureLogged.compareAndSet(false, true)) {
                errorLog.accept("Could not read the aging settings of Vinery: tooltips only say that wine ages faster in a cellar."
                        + " Further failures are not logged.", e);
            }
            return null;
        }
    }

    /** What players read about aging, for the current Vinery config. */
    public AgingHint hint() {
        return hintFor(settings());
    }

    /** What players read about aging, for the given Vinery config (null: not known). */
    public static AgingHint hintFor(@Nullable Settings settings) {
        if (settings == null) {
            return AgingHint.UNKNOWN;
        }
        if (!settings.agingEnabled()) {
            return new AgingHint(AgingHint.Where.NOWHERE, 1);
        }
        AgingHint.Where where = settings.onlyInStorage() ? AgingHint.Where.STORAGE_ONLY : AgingHint.Where.ANYWHERE;
        return new AgingHint(where, settings.cellarMultiplier());
    }

    private static MethodHandle find(MethodHandles.Lookup lookup, Class<?> owner, String name, MethodType type)
            throws ReflectiveOperationException {
        try {
            return lookup.findStatic(owner, name, type);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new NoSuchMethodException(simpleName(owner.getName()) + "." + name + describe(type) + " not found or not public");
        }
    }

    private static String describe(String className, Throwable e) {
        if (e instanceof ClassNotFoundException) {
            return "class " + className + " not found";
        }
        if (e instanceof NoSuchMethodException && e.getMessage() != null) {
            return "method " + e.getMessage();
        }
        return className + ": " + e;
    }

    /** {@code (ItemStack, Level) -> int}, with simple class names. */
    private static String describe(MethodType type) {
        StringBuilder text = new StringBuilder("(");
        for (int i = 0; i < type.parameterCount(); i++) {
            if (i > 0) {
                text.append(", ");
            }
            text.append(simpleName(type.parameterType(i).getName()));
        }
        return text.append(") -> ").append(type.returnType().getName()).toString();
    }

    private static String simpleName(String className) {
        return className.substring(Math.max(className.lastIndexOf('.'), className.lastIndexOf('$')) + 1);
    }

    /** Out of memory and the like are not Vinery's problem: let them through. */
    private static void rethrowFatal(Throwable e) {
        if (e instanceof VirtualMachineError error) {
            throw error;
        }
    }
}

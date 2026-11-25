package it.g4l1le07.farmersexchange.compat.vinery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.g4l1le07.farmersexchange.aging.AgingHint;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The lookup of Vinery's methods, with stand-in classes in place of Vinery and Minecraft: what
 * happens when Vinery is there, when a class or a method has moved, and when Vinery fails.
 */
public class VineryAgeAccessTest {
    private static final String OWN = VineryAgeAccessTest.class.getName() + "$";

    /** Stands in for ItemStack: the wine, its age in years, whether it was ever brewed. */
    public record Stack(int years, boolean brewed) {
    }

    /** Stands in for Level. */
    public static final class World {
    }

    /** Same shape as Vinery 1.5.6 WineYears. */
    public static final class WineYears {
        public static boolean hasWineYear(Stack stack) {
            return stack.brewed();
        }

        public static int getWineAgeYears(Stack stack, World level) {
            return stack.years();
        }
    }

    /** A Vinery where getWineAgeYears lost its level parameter. */
    public static final class ChangedWineYears {
        public static boolean hasWineYear(Stack stack) {
            return true;
        }

        public static int getWineAgeYears(Stack stack) {
            return stack.years();
        }
    }

    /** A Vinery whose age method breaks. */
    public static final class BrokenWineYears {
        public static boolean hasWineYear(Stack stack) {
            return true;
        }

        public static int getWineAgeYears(Stack stack, World level) {
            throw new IllegalStateException("component missing");
        }
    }

    /** Same shape as Vinery 1.5.6 PlatformHelper, with the pack's config. */
    public static final class PlatformHelper {
        public static boolean isWineAgingEnabled() {
            return true;
        }

        public static boolean shouldWineAgeOnlyInStorage() {
            return false;
        }

        public static double getCellarAgingMultiplier() {
            return 1.5;
        }
    }

    private final List<String> errors = new ArrayList<>();

    private VineryAgeAccess bind(String wineYears, String settings) {
        return VineryAgeAccess.bind(getClass().getClassLoader(), wineYears, settings, Stack.class, World.class,
                (message, cause) -> errors.add(message + " / " + cause));
    }

    @Test
    void readsTheAgeWhenEverythingIsThere() {
        VineryAgeAccess access = bind(OWN + "WineYears", OWN + "PlatformHelper");
        assertTrue(access.ready());
        assertNull(access.problem());
        assertNull(access.settingsProblem());
        assertEquals(0, access.years(new Stack(0, true), new World()));
        assertEquals(3, access.years(new Stack(3, true), new World()));
        assertEquals(new VineryAgeAccess.Settings(true, false, 1.5), access.settings());
        assertEquals(new AgingHint(AgingHint.Where.ANYWHERE, 1.5), access.hint());
        assertTrue(errors.isEmpty(), errors.toString());
    }

    @Test
    void aWineNeverBrewedOrNoLevelHasNoAge() {
        VineryAgeAccess access = bind(OWN + "WineYears", OWN + "PlatformHelper");
        assertEquals(-1, access.years(new Stack(4, false), new World()));
        assertEquals(-1, access.years(new Stack(4, true), null));
    }

    @Test
    void aMissingClassIsReportedAndAgesAreUnknown() {
        VineryAgeAccess access = bind("net.satisfy.vinery.core.wine.MovedAway", OWN + "PlatformHelper");
        assertFalse(access.ready());
        assertEquals("class net.satisfy.vinery.core.wine.MovedAway not found", access.problem());
        assertEquals(-1, access.years(new Stack(2, true), new World()));
        assertTrue(errors.isEmpty(), "nothing to log at call time: the problem is reported once at startup");
    }

    @Test
    void aChangedMethodIsNamedInTheProblem() {
        VineryAgeAccess access = bind(OWN + "ChangedWineYears", OWN + "PlatformHelper");
        assertFalse(access.ready());
        assertNotNull(access.problem());
        assertTrue(access.problem().contains("getWineAgeYears(Stack, World) -> int"), access.problem());
        assertEquals(-1, access.years(new Stack(2, true), new World()));
    }

    @Test
    void aFailureInsideVineryGivesTheBasePriceAndOneLogLine() {
        VineryAgeAccess access = bind(OWN + "BrokenWineYears", OWN + "PlatformHelper");
        assertTrue(access.ready());
        assertEquals(-1, access.years(new Stack(2, true), new World()));
        assertEquals(-1, access.years(new Stack(2, true), new World()));
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.getFirst().contains("component missing"), errors.getFirst());
    }

    @Test
    void missingSettingsOnlyMakeTheHintGeneric() {
        VineryAgeAccess access = bind(OWN + "WineYears", "net.satisfy.vinery.platform.Gone");
        assertTrue(access.ready());
        assertEquals("class net.satisfy.vinery.platform.Gone not found", access.settingsProblem());
        assertNull(access.settings());
        assertEquals(AgingHint.UNKNOWN, access.hint());
        assertEquals(5, access.years(new Stack(5, true), new World()));
    }

    @Test
    void hintsFollowTheVineryConfig() {
        assertEquals(new AgingHint(AgingHint.Where.NOWHERE, 1), VineryAgeAccess.hintFor(new VineryAgeAccess.Settings(false, true, 2)));
        AgingHint storage = VineryAgeAccess.hintFor(new VineryAgeAccess.Settings(true, true, 2));
        assertEquals(new AgingHint(AgingHint.Where.STORAGE_ONLY, 2), storage);
        assertTrue(storage.cellarFaster());
        assertFalse(VineryAgeAccess.hintFor(new VineryAgeAccess.Settings(true, false, 1)).cellarFaster());
        assertFalse(AgingHint.UNKNOWN.cellarFaster());
        assertEquals(AgingHint.UNKNOWN, VineryAgeAccess.hintFor(null));
    }
}

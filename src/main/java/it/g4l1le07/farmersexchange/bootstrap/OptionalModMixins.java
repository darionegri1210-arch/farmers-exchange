package it.g4l1le07.farmersexchange.bootstrap;

import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Maps a mixin class to the optional mod it patches, by sub-package:
 * {@code <mixin package>.sellingbin.*} belongs to wd's Selling Bin, and so on.
 * Mixins directly in the root package, or in a sub-package not listed here, always apply.
 */
final class OptionalModMixins {
    private static final Map<String, String> MOD_BY_SUB_PACKAGE = Map.of(
            "sellingbin", "selling_bin",
            "ffb", "farmingforblockheads",
            "farmandcharm", "farm_and_charm",
            "meadow", "meadow",
            "farmersdelight", "farmersdelight",
            "sliceanddice", "sliceanddice");

    private OptionalModMixins() {
    }

    /** Mod id the mixin needs, or null if it does not depend on an optional mod. */
    @Nullable
    static String requiredMod(String mixinPackage, String mixinClassName) {
        String prefix = mixinPackage.endsWith(".") ? mixinPackage : mixinPackage + ".";
        if (!mixinClassName.startsWith(prefix)) {
            return null;
        }
        String relative = mixinClassName.substring(prefix.length());
        int dot = relative.indexOf('.');
        if (dot < 0) {
            return null;
        }
        return MOD_BY_SUB_PACKAGE.get(relative.substring(0, dot));
    }
}

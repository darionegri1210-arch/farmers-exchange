package it.g4l1le07.farmersexchange.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class OptionalModMixinsTest {
    private static final String PACKAGE = "it.g4l1le07.farmersexchange.mixin";

    @Test
    void subPackageSelectsTheMod() {
        assertEquals("selling_bin",
                OptionalModMixins.requiredMod(PACKAGE, PACKAGE + ".sellingbin.SellingBinBlockEntityMixin"));
        assertEquals("farmingforblockheads",
                OptionalModMixins.requiredMod(PACKAGE, PACKAGE + ".ffb.MarketMenuMixin"));
    }

    @Test
    void nestedPackagesBelongToTheSameMod() {
        assertEquals("selling_bin",
                OptionalModMixins.requiredMod(PACKAGE, PACKAGE + ".sellingbin.client.TooltipMixin"));
    }

    @Test
    void packageMayEndWithADot() {
        assertEquals("selling_bin",
                OptionalModMixins.requiredMod(PACKAGE + ".", PACKAGE + ".sellingbin.SomeMixin"));
    }

    @Test
    void mixinsOutsideAModPackageAlwaysApply() {
        assertNull(OptionalModMixins.requiredMod(PACKAGE, PACKAGE + ".RootMixin"));
        assertNull(OptionalModMixins.requiredMod(PACKAGE, PACKAGE + ".vanilla.ItemStackMixin"));
        assertNull(OptionalModMixins.requiredMod(PACKAGE, "com.example.sellingbin.OtherMixin"));
    }

    @Test
    void similarPackageNameIsNotConfused() {
        // "mixinextra" starts with "mixin" but is another package.
        assertNull(OptionalModMixins.requiredMod(PACKAGE, PACKAGE + "extra.sellingbin.SomeMixin"));
    }
}

package it.g4l1le07.farmersexchange.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client config ({@code config/farmers_exchange-client.toml}): each player's own preferences. */
public final class FarmersExchangeClientConfig {
    /** When the price shows in item tooltips. */
    public enum TooltipMode {
        /** One line always (price, season, market); the details while Shift is held. */
        ALWAYS,
        /** Everything only while Shift is held. */
        SHIFT
    }

    private static final TooltipMode DEFAULT_TOOLTIP_MODE = TooltipMode.ALWAYS;

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<TooltipMode> TOOLTIP_MODE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("tooltip");
        TOOLTIP_MODE = builder
                .comment("When the selling price shows in item tooltips.",
                        "ALWAYS: one line always (price, season, market), the details while Shift is held.",
                        "SHIFT: everything only while Shift is held.")
                .translation("farmers_exchange.configuration.tooltip.mode")
                .defineEnum("mode", DEFAULT_TOOLTIP_MODE);
        builder.pop();
        SPEC = builder.build();
    }

    private FarmersExchangeClientConfig() {
    }

    public static TooltipMode tooltipMode() {
        return SPEC.isLoaded() ? TOOLTIP_MODE.get() : DEFAULT_TOOLTIP_MODE;
    }
}

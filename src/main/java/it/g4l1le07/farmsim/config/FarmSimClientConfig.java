package it.g4l1le07.farmsim.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

/** Client config ({@code config/farmsim_core-client.toml}): each player's own preferences. */
public final class FarmSimClientConfig {
    /** When the price shows in item tooltips. */
    public enum TooltipMode {
        /** One line always (price, season, market); the details while Shift is held. */
        ALWAYS,
        /** Everything only while Shift is held. */
        SHIFT
    }

    /**
     * How prices are written. Temporary: both are kept until the pack author picks one from real
     * screenshots (plan, section 13), then the other goes.
     */
    public enum PriceStyle {
        /** One number with the icon of the smallest coin: "43 (spur)". */
        NUMBER,
        /** Mixed coins with their icons, the biggest first: "5 (crown) 3 (cog) 7 (spur)". */
        COINS
    }

    private static final TooltipMode DEFAULT_TOOLTIP_MODE = TooltipMode.ALWAYS;
    private static final PriceStyle DEFAULT_PRICE_STYLE = PriceStyle.NUMBER;

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<TooltipMode> TOOLTIP_MODE;
    private static final ModConfigSpec.EnumValue<PriceStyle> PRICE_STYLE;
    /**
     * Temporary, with {@link PriceStyle}: when set, wins over the config. The screenshots of the
     * two styles and the game tests switch it without touching the player's file.
     */
    @Nullable
    public static volatile PriceStyle previewStyle;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("tooltip");
        TOOLTIP_MODE = builder
                .comment("When the selling price shows in item tooltips.",
                        "ALWAYS: one line always (price, season, market), the details while Shift is held.",
                        "SHIFT: everything only while Shift is held.")
                .translation("farmsim_core.configuration.tooltip.mode")
                .defineEnum("mode", DEFAULT_TOOLTIP_MODE);
        PRICE_STYLE = builder
                .comment("How prices are written. NUMBER: one number with the coin icon. COINS: mixed coins with their icons.")
                .translation("farmsim_core.configuration.tooltip.price_style")
                .defineEnum("price_style", DEFAULT_PRICE_STYLE);
        builder.pop();
        SPEC = builder.build();
    }

    private FarmSimClientConfig() {
    }

    public static TooltipMode tooltipMode() {
        return SPEC.isLoaded() ? TOOLTIP_MODE.get() : DEFAULT_TOOLTIP_MODE;
    }

    /** The default on a dedicated server, where no client config is loaded. */
    public static PriceStyle priceStyle() {
        PriceStyle preview = previewStyle;
        if (preview != null) {
            return preview;
        }
        return SPEC.isLoaded() ? PRICE_STYLE.get() : DEFAULT_PRICE_STYLE;
    }
}

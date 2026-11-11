package it.g4l1le07.farmsim.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import it.g4l1le07.farmsim.bootstrap.HookStatus;
import it.g4l1le07.farmsim.config.FarmSimConfig;
import it.g4l1le07.farmsim.market.MarketDirectory.Market;
import it.g4l1le07.farmsim.market.MarketManager;
import it.g4l1le07.farmsim.market.MarketManager.MarketView;
import it.g4l1le07.farmsim.price.CurrencyUnit;
import it.g4l1le07.farmsim.price.PriceSources;
import it.g4l1le07.farmsim.season.SeasonSnapshot;
import it.g4l1le07.farmsim.season.SeasonTracker;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The {@code /farmsim} command tree. The root is open to everyone, permissions sit on the branches. */
public final class FarmSimCommands {
    private static final int LIST_LIMIT = 10;
    private static final String ITEM = "item";

    private FarmSimCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("farmsim")
                .then(Commands.literal("season")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(FarmSimCommands::showSeason))
                .then(Commands.literal("market")
                        .executes(FarmSimCommands::listMarkets)
                        .then(Commands.literal("reset")
                                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.literal("all")
                                        .executes(FarmSimCommands::resetAll))
                                .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                        .executes(FarmSimCommands::resetOne)))
                        .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                .executes(FarmSimCommands::showMarket))));
    }

    // ---------------------------------------------------------------------- season

    private static int showSeason(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        SeasonSnapshot season = SeasonTracker.get().read(source.getServer().overworld());
        source.sendSuccess(() -> Component.translatable(
                "commands.farmsim_core.season.info",
                Component.translatable(season.season().translationKey()),
                Component.translatable(season.subSeason().translationKey()),
                season.dayOfSeason(),
                season.seasonDays(),
                days(season.daysUntilNextSeason())), false);
        return Command.SINGLE_SUCCESS;
    }

    // ---------------------------------------------------------------------- market

    private static int listMarkets(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (warnIfInactive(source)) {
            return 0;
        }
        List<MarketView> saturated = MarketManager.get().saturated();
        if (saturated.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.list.empty"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.list.header", saturated.size())
                .withStyle(ChatFormatting.GOLD), false);
        for (MarketView view : saturated.subList(0, Math.min(LIST_LIMIT, saturated.size()))) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.farmsim_core.market.list.entry",
                    marketName(view.market()),
                    percent(view.multiplier()),
                    duration(view.daysToAlmostFull())), false);
        }
        if (saturated.size() > LIST_LIMIT) {
            source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.list.more", saturated.size() - LIST_LIMIT)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return saturated.size();
    }

    private static int showMarket(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Item item = ItemArgument.getItem(context, ITEM).getItem();
        ItemStack stack = new ItemStack(item);
        Component name = stack.getHoverName();

        int basePrice = PriceSources.basePrice(stack);
        if (basePrice <= 0) {
            source.sendFailure(Component.translatable("commands.farmsim_core.market.not_sold", name));
            return 0;
        }
        MarketView view = MarketManager.get().view(item);
        SeasonSnapshot season = SeasonTracker.get().read(source.getServer().overworld());

        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.header", name)
                .withStyle(ChatFormatting.GOLD), false);
        if (view.market().isGroup()) {
            source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.group", marketName(view.market())), false);
        }
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.base", price(basePrice)), false);
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.season",
                Component.translatable(season.season().translationKey())), false);
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.saturation",
                percent(view.multiplier()), number(view.volume())), false);
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.final",
                price(basePrice * view.multiplier())), false);
        source.sendSuccess(() -> recovery(view), false);
        warnIfInactive(source);
        return Command.SINGLE_SUCCESS;
    }

    private static int resetOne(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Item item = ItemArgument.getItem(context, ITEM).getItem();
        Component name = new ItemStack(item).getHoverName();
        if (!MarketManager.get().reset(item)) {
            source.sendFailure(Component.translatable("commands.farmsim_core.market.reset.nothing", name));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.reset.one", name), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int resetAll(CommandContext<CommandSourceStack> context) {
        int count = MarketManager.get().resetAll();
        context.getSource().sendSuccess(() -> Component.translatable("commands.farmsim_core.market.reset.all", count), true);
        return count;
    }

    /** Says why prices do not move, if they cannot. Returns true when saturation is switched off. */
    private static boolean warnIfInactive(CommandSourceStack source) {
        if (!FarmSimConfig.saturationEnabled()) {
            source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.disabled")
                    .withStyle(ChatFormatting.YELLOW), false);
            return true;
        }
        HookStatus.State hook = HookStatus.get(HookStatus.SELLING_BIN_SELL);
        if (hook == HookStatus.State.UNSUPPORTED || hook == HookStatus.State.NOT_APPLIED) {
            source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.hook_missing")
                    .withStyle(ChatFormatting.RED), false);
        }
        return false;
    }

    // ------------------------------------------------------------------ formatting

    private static Component recovery(MarketView view) {
        if (view.multiplier() >= 1) {
            return Component.translatable("commands.farmsim_core.market.recovery.full");
        }
        if (Double.isInfinite(view.daysToFull())) {
            return Component.translatable("commands.farmsim_core.market.recovery.never");
        }
        return Component.translatable("commands.farmsim_core.market.recovery",
                duration(view.daysToAlmostFull()), duration(view.daysToFull()));
    }

    /** A market by the name of what sells on it: one item, or the items of a group. */
    private static Component marketName(Market market) {
        List<Item> items = market.items();
        if (items.isEmpty()) {
            return Component.literal(market.name());
        }
        MutableComponent name = Component.empty().append(new ItemStack(items.getFirst()).getHoverName());
        for (int i = 1; i < Math.min(items.size(), 3); i++) {
            name.append(", ").append(new ItemStack(items.get(i)).getHoverName());
        }
        if (items.size() > 3) {
            name.append(", ...");
        }
        return name;
    }

    /** A price in coins of the selling mod when it has any, as a plain number otherwise. */
    private static Component price(double units) {
        Optional<CurrencyUnit> unit = PriceSources.currencyUnit();
        if (unit.isEmpty()) {
            return Component.literal(number(units));
        }
        return Component.translatable("farmsim_core.price",
                number(units / unit.get().value()), unit.get().item().getDescription());
    }

    private static String percent(double multiplier) {
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(multiplier * 100);
    }

    private static String number(double value) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
    }

    /** In-game days from now, rounded up: "now", "in 1 day", "in 5 days", "never". */
    private static Component duration(double days) {
        if (Double.isInfinite(days) || Double.isNaN(days)) {
            return Component.translatable("farmsim_core.duration.never");
        }
        if (days <= 0) {
            return Component.translatable("farmsim_core.duration.now");
        }
        int count = (int) Math.min(Math.ceil(days), Integer.MAX_VALUE);
        return Component.translatable(count == 1 ? "farmsim_core.in_days.one" : "farmsim_core.in_days.other", count);
    }

    private static Component days(int count) {
        return Component.translatable(count == 1 ? "farmsim_core.days.one" : "farmsim_core.days.other", count);
    }
}

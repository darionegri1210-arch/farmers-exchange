package it.g4l1le07.farmersexchange.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.bootstrap.HookStatus;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.data.FarmersExchangeDataMaps;
import it.g4l1le07.farmersexchange.market.MarketManager.MarketView;
import it.g4l1le07.farmersexchange.market.MarketManager;
import it.g4l1le07.farmersexchange.market.MarketNames;
import it.g4l1le07.farmersexchange.market.SaturationModel;
import it.g4l1le07.farmersexchange.price.PriceFormat;
import it.g4l1le07.farmersexchange.price.PriceLines;
import it.g4l1le07.farmersexchange.price.PriceSources;
import it.g4l1le07.farmersexchange.season.SeasonSnapshot;
import it.g4l1le07.farmersexchange.season.SeasonTracker;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The {@code /exchange} command tree. The root is open to everyone, permissions sit on the branches. */
public final class FarmersExchangeCommands {
    private static final int LIST_LIMIT = 10;
    private static final String ITEM = "item";

    private FarmersExchangeCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exchange")
                .then(Commands.literal("season")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(FarmersExchangeCommands::showSeason))
                .then(Commands.literal("market")
                        .executes(FarmersExchangeCommands::listMarkets)
                        .then(Commands.literal("reset")
                                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.literal("all")
                                        .executes(FarmersExchangeCommands::resetAll))
                                .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                        .executes(FarmersExchangeCommands::resetOne)))
                        .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                .executes(FarmersExchangeCommands::showMarket))));
    }

    // ---------------------------------------------------------------------- season

    private static int showSeason(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        SeasonSnapshot season = SeasonTracker.get().read(source.getServer().overworld());
        source.sendSuccess(() -> Component.translatable(
                "commands.farmers_exchange.season.info",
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
            source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.list.empty"), false);
            return 0;
        }
        PriceFormat format = formatFor(source);
        source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.list.header", saturated.size())
                .withStyle(ChatFormatting.GOLD), false);
        for (MarketView view : saturated.subList(0, Math.min(LIST_LIMIT, saturated.size()))) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.farmers_exchange.market.list.entry",
                    MarketNames.of(view.market()),
                    format.percent(view.multiplier()),
                    recoveryPhrase(view)), false);
        }
        if (saturated.size() > LIST_LIMIT) {
            source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.list.more", saturated.size() - LIST_LIMIT)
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
            source.sendFailure(Component.translatable("commands.farmers_exchange.market.not_sold", name));
            return 0;
        }
        PriceFormat format = formatFor(source);
        MarketManager market = MarketManager.get();
        MarketView view = market.view(item);
        FarmSeason season = SeasonTracker.get().read(source.getServer().overworld()).season();
        int stackSize = stack.getMaxStackSize();
        long stackPrice = market.quote(stack.copyWithCount(stackSize), basePrice);

        source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.header", name)
                .withStyle(ChatFormatting.GOLD), false);
        if (MarketNames.isShared(view.market())) {
            source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.group",
                    MarketNames.of(view.market())), false);
        }
        source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.base", format.price(basePrice)), false);
        source.sendSuccess(() -> seasonLine(item, season), false);
        source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.saturation",
                format.percent(view.multiplier()), format.whole(view.volume())), false);
        source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.final",
                format.price(basePrice * view.multiplier())), false);
        if (stackSize > 1) {
            source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.stack",
                    stackSize, format.price(stackPrice)), false);
        }
        source.sendSuccess(() -> recovery(view), false);
        warnIfInactive(source);
        return Command.SINGLE_SUCCESS;
    }

    private static int resetOne(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Item item = ItemArgument.getItem(context, ITEM).getItem();
        Component name = new ItemStack(item).getHoverName();
        if (!MarketManager.get().reset(item)) {
            source.sendFailure(Component.translatable("commands.farmers_exchange.market.reset.nothing", name));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.reset.one", name), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int resetAll(CommandContext<CommandSourceStack> context) {
        int count = MarketManager.get().resetAll();
        context.getSource().sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.reset.all", count), true);
        return count;
    }

    /**
     * Says why prices do not move, if they cannot, and whether the market licenses are off.
     * Returns true when saturation is switched off.
     */
    private static boolean warnIfInactive(CommandSourceStack source) {
        // Licenses do not depend on saturation: this warning comes first.
        HookStatus.State licenses = HookStatus.get(HookStatus.FFB_MARKET_LICENSE);
        if (licenses == HookStatus.State.UNSUPPORTED || licenses == HookStatus.State.NOT_APPLIED) {
            source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.license_hook_missing")
                    .withStyle(ChatFormatting.RED), false);
        }
        if (!FarmersExchangeConfig.saturationEnabled()) {
            source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.disabled")
                    .withStyle(ChatFormatting.YELLOW), false);
            return true;
        }
        HookStatus.State hook = HookStatus.get(HookStatus.SELLING_BIN_SELL);
        if (hook == HookStatus.State.UNSUPPORTED || hook == HookStatus.State.NOT_APPLIED) {
            source.sendSuccess(() -> Component.translatable("commands.farmers_exchange.market.hook_missing")
                    .withStyle(ChatFormatting.RED), false);
        }
        return false;
    }

    // ------------------------------------------------------------------ formatting

    /** Current season, and whether the product grows in it when a data pack says so. */
    private static Component seasonLine(Item item, FarmSeason season) {
        Component seasonName = Component.translatable(season.translationKey());
        List<FarmSeason> seasons = FarmersExchangeDataMaps.seasonsOf(item);
        if (seasons.isEmpty()) {
            return Component.translatable("commands.farmers_exchange.market.season", seasonName);
        }
        if (seasons.contains(season)) {
            return Component.translatable("commands.farmers_exchange.market.season.in", seasonName);
        }
        return Component.translatable("commands.farmers_exchange.market.season.out", seasonName, PriceLines.seasonList(seasons));
    }

    /** "back to 95% in 3 days" below 95%, then "full price in 5 days"; "no recovery" when it never does. */
    private static Component recoveryPhrase(MarketView view) {
        if (Double.isInfinite(view.daysToFull())) {
            return Component.translatable("farmers_exchange.recovery.never");
        }
        if (view.multiplier() < SaturationModel.ALMOST_FULL) {
            return Component.translatable("farmers_exchange.recovery.to_almost", PriceFormat.inDays(view.daysToAlmostFull()));
        }
        return Component.translatable("farmers_exchange.recovery.to_full", PriceFormat.inDays(view.daysToFull()));
    }

    private static Component recovery(MarketView view) {
        if (view.multiplier() >= SaturationModel.FULL) {
            return Component.translatable("commands.farmers_exchange.market.recovery.full");
        }
        if (Double.isInfinite(view.daysToFull())) {
            return Component.translatable("commands.farmers_exchange.market.recovery.never");
        }
        return Component.translatable("commands.farmers_exchange.market.recovery",
                PriceFormat.inDays(view.daysToAlmostFull()), PriceFormat.inDays(view.daysToFull()));
    }

    /** Numbers in the English format of the texts, for players and the console alike. */
    private static PriceFormat formatFor(CommandSourceStack source) {
        return PriceFormat.PLAYERS;
    }

    private static Component days(int count) {
        return Component.translatable(count == 1 ? "farmers_exchange.days.one" : "farmers_exchange.days.other", count);
    }
}

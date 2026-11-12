package it.g4l1le07.farmsim.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import it.g4l1le07.farmsim.bootstrap.HookStatus;
import it.g4l1le07.farmsim.config.FarmSimConfig;
import it.g4l1le07.farmsim.market.MarketDirectory.Market;
import it.g4l1le07.farmsim.market.MarketManager;
import it.g4l1le07.farmsim.market.MarketManager.MarketView;
import it.g4l1le07.farmsim.market.SaturationModel;
import it.g4l1le07.farmsim.price.CurrencyUnit;
import it.g4l1le07.farmsim.price.PriceSources;
import it.g4l1le07.farmsim.season.SeasonSnapshot;
import it.g4l1le07.farmsim.season.SeasonTracker;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The {@code /farmsim} command tree. The root is open to everyone, permissions sit on the branches. */
public final class FarmSimCommands {
    private static final int LIST_LIMIT = 10;
    private static final int NAMES_SHOWN = 3;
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
        Numbers numbers = Numbers.of(source);
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.list.header", saturated.size())
                .withStyle(ChatFormatting.GOLD), false);
        for (MarketView view : saturated.subList(0, Math.min(LIST_LIMIT, saturated.size()))) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.farmsim_core.market.list.entry",
                    marketName(view.market()),
                    numbers.percent(view.multiplier()),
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
        Numbers numbers = Numbers.of(source);
        MarketManager market = MarketManager.get();
        MarketView view = market.view(item);
        SeasonSnapshot season = SeasonTracker.get().read(source.getServer().overworld());
        int stackSize = stack.getMaxStackSize();
        long stackPrice = market.quote(stack.copyWithCount(stackSize), basePrice);

        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.header", name)
                .withStyle(ChatFormatting.GOLD), false);
        if (view.market().items().size() > 1) {
            source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.group",
                    otherProducts(view.market(), item)), false);
        }
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.base", numbers.price(basePrice)), false);
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.season",
                Component.translatable(season.season().translationKey())), false);
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.saturation",
                numbers.percent(view.multiplier()), numbers.number(view.volume())), false);
        source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.final",
                numbers.price(basePrice * view.multiplier())), false);
        if (stackSize > 1) {
            source.sendSuccess(() -> Component.translatable("commands.farmsim_core.market.stack",
                    stackSize, numbers.price(stackPrice)), false);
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
        if (view.multiplier() >= SaturationModel.FULL) {
            return Component.translatable("commands.farmsim_core.market.recovery.full");
        }
        if (Double.isInfinite(view.daysToFull())) {
            return Component.translatable("commands.farmsim_core.market.recovery.never");
        }
        return Component.translatable("commands.farmsim_core.market.recovery",
                duration(view.daysToAlmostFull()), duration(view.daysToFull()));
    }

    /**
     * A market by the names of what sells on it. Products of a group often share a name (two
     * mods, one tomato): each name is shown once, with the mods behind it when it stands for
     * more than one item.
     */
    private static Component marketName(Market market) {
        List<Item> items = market.items();
        if (items.isEmpty()) {
            return Component.literal(market.name());
        }
        Map<String, List<Item>> byName = new LinkedHashMap<>();
        for (Item item : items) {
            byName.computeIfAbsent(new ItemStack(item).getHoverName().getString(), text -> new ArrayList<>()).add(item);
        }
        MutableComponent text = Component.empty();
        int shown = 0;
        for (List<Item> sameName : byName.values()) {
            if (shown == NAMES_SHOWN) {
                text.append(", ...");
                break;
            }
            if (shown > 0) {
                text.append(", ");
            }
            text.append(new ItemStack(sameName.getFirst()).getHoverName());
            if (sameName.size() > 1) {
                text.append(sameName.stream().map(FarmSimCommands::modName).collect(Collectors.joining(", ", " (", ")")));
            }
            shown++;
        }
        return text;
    }

    /** The other products of a shared market, each with its mod: "Tomato (Farm & Charm)". */
    private static Component otherProducts(Market market, Item shown) {
        MutableComponent text = Component.empty();
        boolean first = true;
        for (Item item : market.items()) {
            if (item == shown) {
                continue;
            }
            if (!first) {
                text.append(", ");
            }
            text.append(new ItemStack(item).getHoverName()).append(" (" + modName(item) + ")");
            first = false;
        }
        return text;
    }

    private static String modName(Item item) {
        String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return ModList.get().getModContainerById(namespace)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse(namespace);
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

    /**
     * Numbers written the way the reader expects them: "87,5" for a player whose game is in
     * Italian, "87.5" in English and on the server console. The text around them is translated
     * by the client; the numbers are formatted here, so they follow the player's language.
     */
    private record Numbers(Locale locale) {
        static Numbers of(CommandSourceStack source) {
            ServerPlayer player = source.getPlayer();
            if (player == null) {
                return new Numbers(Locale.ROOT);
            }
            return new Numbers(Locale.forLanguageTag(player.clientInformation().language().replace('_', '-')));
        }

        String percent(double multiplier) {
            return format("0.#", multiplier * 100);
        }

        String number(double value) {
            return format("0.##", value);
        }

        /** A price in coins of the selling mod when it has any, as a plain number otherwise. */
        Component price(double units) {
            Optional<CurrencyUnit> unit = PriceSources.currencyUnit();
            if (unit.isEmpty()) {
                return Component.literal(number(units));
            }
            return Component.translatable("farmsim_core.price", number(units / unit.get().value()), unit.get().item().getDescription());
        }

        private String format(String pattern, double value) {
            return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale)).format(value);
        }
    }
}

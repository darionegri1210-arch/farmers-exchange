package it.g4l1le07.farmsim.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import it.g4l1le07.farmsim.season.SeasonSnapshot;
import it.g4l1le07.farmsim.season.SeasonTracker;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The {@code /farmsim} command tree. The root is open to everyone, permissions sit on the branches. */
public final class FarmSimCommands {
    private FarmSimCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("farmsim")
                .then(Commands.literal("season")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(FarmSimCommands::showSeason)));
    }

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

    private static Component days(int count) {
        return Component.translatable(count == 1 ? "farmsim_core.days.one" : "farmsim_core.days.other", count);
    }
}

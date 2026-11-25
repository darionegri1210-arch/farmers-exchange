package it.g4l1le07.farmersexchange.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.api.FarmSeason;
import it.g4l1le07.farmersexchange.api.FarmSubSeason;
import it.g4l1le07.farmersexchange.api.FarmersExchangeAPI;
import it.g4l1le07.farmersexchange.api.event.FarmSeasonChangedEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs against the real Serene Seasons: seasons are changed with its own command. */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SeasonGameTests {
    private SeasonGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void seasonChangeIsTrackedAndAnnounced(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<FarmSeasonChangedEvent> events = new CopyOnWriteArrayList<>();
        Consumer<FarmSeasonChangedEvent> listener = events::add;
        NeoForge.EVENT_BUS.addListener(FarmSeasonChangedEvent.class, listener);

        helper.startSequence()
                // Known starting point, whatever the world started with.
                .thenExecute(() -> setSeason(server, "mid_spring"))
                .thenWaitUntil(() -> helper.assertTrue(
                        FarmersExchangeAPI.getSubSeason() == FarmSubSeason.MID_SPRING, "tracker never saw mid spring"))

                // Season change: spring -> summer.
                .thenExecute(() -> {
                    events.clear();
                    setSeason(server, "early_summer");
                })
                .thenWaitUntil(() -> helper.assertTrue(!events.isEmpty(), "no event after spring -> summer"))
                .thenExecute(() -> {
                    helper.assertTrue(events.size() == 1, "expected one event, got " + events.size());
                    FarmSeasonChangedEvent event = events.get(0);
                    helper.assertTrue(event.getServer() == server, "wrong server in event");
                    helper.assertTrue(event.getOldSubSeason() == FarmSubSeason.MID_SPRING, "old sub-season " + event.getOldSubSeason());
                    helper.assertTrue(event.getNewSubSeason() == FarmSubSeason.EARLY_SUMMER, "new sub-season " + event.getNewSubSeason());
                    helper.assertTrue(event.getOldSeason() == FarmSeason.SPRING, "old season " + event.getOldSeason());
                    helper.assertTrue(event.getNewSeason() == FarmSeason.SUMMER, "new season " + event.getNewSeason());
                    helper.assertTrue(event.isSeasonChange(), "spring -> summer must be a season change");

                    helper.assertTrue(FarmersExchangeAPI.isSeasonKnown(), "season must be known while a server runs");
                    helper.assertTrue(FarmersExchangeAPI.getSeason() == FarmSeason.SUMMER, "API season " + FarmersExchangeAPI.getSeason());
                    helper.assertTrue("SUMMER".equals(FarmersExchangeAPI.getSeasonName()), "API season name " + FarmersExchangeAPI.getSeasonName());
                    helper.assertTrue(FarmersExchangeAPI.getSubSeason(server.overworld()) == FarmSubSeason.EARLY_SUMMER, "API level read");
                })

                // Sub-season change inside the same season.
                .thenExecute(() -> {
                    events.clear();
                    setSeason(server, "mid_summer");
                })
                .thenWaitUntil(() -> helper.assertTrue(!events.isEmpty(), "no event after early -> mid summer"))
                .thenExecute(() -> {
                    FarmSeasonChangedEvent event = events.get(0);
                    helper.assertTrue(event.getNewSubSeason() == FarmSubSeason.MID_SUMMER, "new sub-season " + event.getNewSubSeason());
                    helper.assertTrue(!event.isSeasonChange(), "early -> mid summer is not a season change");
                })

                // Setting the same sub-season again must stay silent.
                .thenExecute(() -> {
                    events.clear();
                    setSeason(server, "mid_summer");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(events.isEmpty(), "event fired without a change");
                    NeoForge.EVENT_BUS.unregister(listener);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void seasonCommandIsForOperatorsOnly(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();
        List<Component> output = new ArrayList<>();
        CommandSource recorder = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                output.add(message);
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack base = server.createCommandSourceStack().withSource(recorder);

        try {
            dispatcher.execute("exchange season", base.withPermission(Commands.LEVEL_ALL));
            helper.fail("a player without permissions ran /exchange season");
        } catch (CommandSyntaxException expected) {
            helper.assertTrue(output.isEmpty(), "output for a refused command");
        }

        try {
            int result = dispatcher.execute("exchange season", base.withPermission(Commands.LEVEL_GAMEMASTERS));
            helper.assertTrue(result == 1, "command result " + result);
        } catch (CommandSyntaxException e) {
            helper.fail("an operator could not run /exchange season: " + e.getMessage());
        }
        helper.assertTrue(output.size() == 1, "expected one line of output, got " + output.size());
        Component line = output.get(0);
        helper.assertTrue(line.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("commands.farmers_exchange.season.info")
                && contents.getArgs().length == 5, "unexpected message: " + line);
        // The dedicated server must have our en_us translations too.
        helper.assertTrue(line.getString().startsWith("Season: "), "untranslated on the server: " + line.getString());
        helper.succeed();
    }

    private static void setSeason(MinecraftServer server, String subSeason) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), "season set " + subSeason);
    }
}

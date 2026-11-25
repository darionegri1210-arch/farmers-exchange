package it.g4l1le07.farmersexchange.compat.kubejs;

import it.g4l1le07.farmersexchange.FarmersExchange;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/**
 * Gives a stage the way KubeJS does, so that its stage events fire and FTB Quests notices.
 * Reached by reflection, checked against KubeJS 2101.7.2: every player implements
 * {@code dev.latvian.mods.kubejs.core.PlayerKJS}, whose {@code kjs$getStages()} gives the
 * {@code Stages} of the player; {@code Stages.add(String)} adds the player tag, tells the clients
 * and posts the stage event. Without KubeJS, or if that changes, the stage is added as a plain
 * player tag: the same license, without the event.
 */
public final class KubeJsStages {
    private static volatile Access access;
    private static volatile boolean resolved;
    private static volatile boolean failureLogged;

    private KubeJsStages() {
    }

    private record Access(Class<?> playerKjs, MethodHandle getStages, MethodHandle add) {
    }

    /** Gives the stage to the player; true when it was new. */
    public static boolean add(Player player, String stage) {
        Access current = access();
        if (current != null && current.playerKjs().isInstance(player)) {
            try {
                Object stages = current.getStages().invoke(player);
                return (boolean) current.add().invoke(stages, stage);
            } catch (Throwable e) {
                if (!failureLogged) {
                    failureLogged = true;
                    FarmersExchange.LOGGER.error("Could not give a KubeJS stage: licenses are given as plain player tags", e);
                }
            }
        }
        return player.addTag(stage);
    }

    private static Access access() {
        if (!resolved) {
            resolved = true;
            if (ModList.get().isLoaded("kubejs")) {
                try {
                    Class<?> playerKjs = Class.forName("dev.latvian.mods.kubejs.core.PlayerKJS");
                    Class<?> stages = Class.forName("dev.latvian.mods.kubejs.stages.Stages");
                    MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                    access = new Access(playerKjs,
                            lookup.findVirtual(playerKjs, "kjs$getStages", MethodType.methodType(stages)),
                            lookup.findVirtual(stages, "add", MethodType.methodType(boolean.class, String.class)));
                } catch (ReflectiveOperationException | LinkageError e) {
                    FarmersExchange.LOGGER.error("KubeJS stages not reachable: licenses are given as plain player tags", e);
                }
            }
        }
        return access;
    }
}

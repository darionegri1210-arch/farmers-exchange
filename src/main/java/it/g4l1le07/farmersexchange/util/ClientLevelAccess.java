package it.g4l1le07.farmersexchange.util;

import java.util.function.Supplier;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Lets common code ask for the client level without referencing client classes. The supplier is
 * installed by the client entry point and stays empty on a dedicated server.
 */
public final class ClientLevelAccess {
    private static volatile Supplier<@Nullable Level> supplier = () -> null;

    private ClientLevelAccess() {
    }

    public static void install(Supplier<@Nullable Level> clientLevel) {
        supplier = clientLevel;
    }

    /** The level the local player is in, or null (dedicated server, menus). */
    @Nullable
    public static Level get() {
        return supplier.get();
    }
}

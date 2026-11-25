package it.g4l1le07.farmersexchange.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/** A command source that keeps what a command answered, at a chosen permission level. */
final class CommandRecorder implements CommandSource {
    final List<Component> output = new ArrayList<>();

    /** A source with this recorder as output and the given permission level. */
    CommandSourceStack source(MinecraftServer server, int permissionLevel) {
        return server.createCommandSourceStack().withSource(this).withPermission(permissionLevel);
    }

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
}

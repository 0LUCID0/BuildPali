package dev.buildpali;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

/** Registering the command tree needs no game: it must not throw and must add root commands. */
class CommandRegistrationSmokeTest {
    @Test
    void registersRootCommands() {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        ModCommandRegister.register(dispatcher);
        assertFalse(dispatcher.getRoot().getChildren().isEmpty(), "no root commands registered");
    }
}

package dev.buildpali;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.ModCommandRegister;

public class CommandRegistrationSmokeTest {
    public static void main(String[] args) {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        // This should register commands without throwing
        ModCommandRegister.register(dispatcher);
        System.out.println("Registered root commands: " + dispatcher.getRoot().getChildren().size());
    }
}


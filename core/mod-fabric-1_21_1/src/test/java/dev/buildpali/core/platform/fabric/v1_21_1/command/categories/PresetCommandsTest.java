package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins that only the preset list and info subcommands run for a source without permission; changing ones need it.
 */
class PresetCommandsTest {
    @Test
    void onlyReadCommandsAcceptASourceWithoutPermission() {
        var dispatcher = new CommandDispatcher<ServerCommandSource>();
        var custom = CommandManager.literal("custom");
        PresetCommands.register(custom, dispatcher);
        var preset = dispatcher.register(custom).getChild("preset");
        for (String command : List.of("import", "export", "on", "off", "delete")) {
            assertFalse(preset.getChild(command).canUse(null), command);
        }
        assertTrue(preset.getChild("list").canUse(null));
        assertTrue(preset.getChild("info").canUse(null));
    }
}

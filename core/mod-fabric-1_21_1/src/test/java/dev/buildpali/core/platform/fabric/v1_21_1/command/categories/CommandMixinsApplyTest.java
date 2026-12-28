package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The hooks that fill and complete $names are really in Minecraft's command classes (a missed target would leave them out). */
class CommandMixinsApplyTest {

    private static boolean hooked(String type, String hook) throws Exception {
        return Arrays.stream(Class.forName(type).getDeclaredMethods()).anyMatch(m -> m.getName().contains(hook));
    }

    @Test
    void commandsAreFilledBeforeTheyRun() throws Exception {
        assertTrue(hooked("net.minecraft.server.command.CommandManager", "buildpali$beforeCommand"));
        assertTrue(hooked("net.minecraft.server.command.CommandManager", "buildpali$afterCommand"));
    }

    @Test
    void completionAsksForVariables() throws Exception {
        assertTrue(hooked("net.minecraft.server.network.ServerPlayNetworkHandler", "buildpali$completeVariables"));
    }
}

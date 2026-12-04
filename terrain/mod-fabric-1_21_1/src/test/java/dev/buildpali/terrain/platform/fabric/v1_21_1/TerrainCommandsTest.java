package dev.buildpali.terrain.platform.fabric.v1_21_1;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that /bp terrain, its brush (radius, intensity) and generate subcommands, and the optional seed argument are registered. */
class TerrainCommandsTest {

    @Test
    void registersBpTerrainSubcommandsAndOptionalSeedArgument() {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        TerrainCommands.registerTerrainCommands(dispatcher, null, null);

        CommandNode<ServerCommandSource> bp = dispatcher.getRoot().getChild("bp");
        assertNotNull(bp, "/bp root literal must be registered");

        CommandNode<ServerCommandSource> terrain = bp.getChild("terrain");
        assertNotNull(terrain, "/bp terrain literal must be registered");
        assertNotNull(terrain.getCommand(), "/bp terrain bare command must execute help delegation");

        CommandNode<ServerCommandSource> brush = terrain.getChild("brush");
        assertNotNull(brush, "/bp terrain brush must be registered");
        CommandNode<ServerCommandSource> brushType = brush.getChild("type");
        assertNotNull(brushType);
        assertNotNull(brushType.getChild("radius"));
        assertNotNull(brushType.getChild("radius").getChild("intensity"));

        CommandNode<ServerCommandSource> generate = terrain.getChild("generate");
        assertNotNull(generate, "/bp terrain generate must be registered");
        CommandNode<ServerCommandSource> genType = generate.getChild("type");
        assertNotNull(genType);
        assertNotNull(genType.getChild("radius"));
        assertNotNull(genType.getChild("radius").getChild("seed"),
                "/bp terrain generate <type> <radius> <seed> must be registered");

        CommandNode<ServerCommandSource> apply = terrain.getChild("apply");
        assertNotNull(apply, "/bp terrain apply must be registered");
        assertNotNull(apply.getCommand());
    }
}

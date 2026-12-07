package dev.buildpali.terrain.platform.fabric.v1_21_1;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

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
        assertNotNull(apply.getChild("opts"), "/bp terrain apply [opts] must be registered");
    }

    @Test
    void parsesAtOptionWhileKeepingTypedRadiusAndSeedOrder() {
        CommandDispatcher<ServerCommandSource> raw = new CommandDispatcher<>();
        TerrainCommands.registerTerrainCommands(raw, null, null);
        // Strip permission requirement so headless dispatcher parses commands with null source
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        var openBp = CommandManager.literal("bp").build();
        var openTerrain = CommandManager.literal("terrain").build();
        for (CommandNode<ServerCommandSource> child : raw.getRoot().getChild("bp").getChild("terrain").getChildren()) {
            openTerrain.addChild(child);
        }
        openBp.addChild(openTerrain);
        dispatcher.getRoot().addChild(openBp);

        assertNodes(dispatcher, "bp terrain apply at=10,64,20",
                List.of("bp", "terrain", "apply", "opts"));
        assertNodes(dispatcher, "bp terrain generate perlin at=10,64,20",
                List.of("bp", "terrain", "generate", "type", "opts"));
        assertNodes(dispatcher, "bp terrain generate perlin 16 at=10,64,20",
                List.of("bp", "terrain", "generate", "type", "radius", "opts"));
        assertNodes(dispatcher, "bp terrain generate perlin 16 42 at=10,64,20",
                List.of("bp", "terrain", "generate", "type", "radius", "seed", "opts"));
        assertNodes(dispatcher, "bp terrain generate perlin 16 42",
                List.of("bp", "terrain", "generate", "type", "radius", "seed"));
    }

    private static void assertNodes(CommandDispatcher<ServerCommandSource> dispatcher, String cmd, List<String> expected) {
        ParseResults<ServerCommandSource> parsed = dispatcher.parse(cmd, null);
        assertTrue(parsed.getExceptions().isEmpty(), () -> "Parse errors for '" + cmd + "': " + parsed.getExceptions());
        assertFalse(parsed.getReader().canRead(), () -> "Unconsumed trailing text for '" + cmd + "'");
        assertNotNull(parsed.getContext().getCommand(), () -> "No executable command for '" + cmd + "'");
        List<String> actual = parsed.getContext().getNodes().stream()
                .map(ParsedCommandNode::getNode)
                .map(CommandNode::getName)
                .collect(Collectors.toList());
        assertEquals(expected, actual, () -> "Unexpected parse nodes for '" + cmd + "'");
    }
}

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

/** Pins that the terrain module adds /bp generate terrain (with its optional seed and at=) behind the generate gate. */
class TerrainCommandsTest {

    @Test
    void registersGenerateTerrainBehindTheGenerateGate() {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        TerrainCommands.registerTerrainCommands(dispatcher, null, null);

        CommandNode<ServerCommandSource> generate = dispatcher.getRoot().getChild("bp").getChild("generate");
        assertNotNull(generate, "/bp generate must be registered");
        assertNotNull(generate.getRequirement(), "the generate gate is set even when this module registers first");
        assertNull(dispatcher.getRoot().getChild("bp").getChild("terrain"), "no /bp terrain category");

        CommandNode<ServerCommandSource> type = generate.getChild("terrain").getChild("type");
        assertNotNull(type);
        assertNotNull(type.getChild("radius").getChild("seed"), "/bp generate terrain <type> <radius> <seed>");
        assertNull(generate.getChild("terrain").getChild("brush"));
    }

    @Test
    void parsesAtOptionWhileKeepingTypedRadiusAndSeedOrder() {
        CommandDispatcher<ServerCommandSource> raw = new CommandDispatcher<>();
        TerrainCommands.registerTerrainCommands(raw, null, null);
        // Strip the permission requirement so a headless dispatcher parses with a null source
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        var openBp = CommandManager.literal("bp").build();
        var openGenerate = CommandManager.literal("generate").build();
        for (CommandNode<ServerCommandSource> child : raw.getRoot().getChild("bp").getChild("generate").getChildren()) {
            openGenerate.addChild(child);
        }
        openBp.addChild(openGenerate);
        dispatcher.getRoot().addChild(openBp);

        assertNodes(dispatcher, "bp generate terrain perlin at=10,64,20",
                List.of("bp", "generate", "terrain", "type", "opts"));
        assertNodes(dispatcher, "bp generate terrain perlin 16 at=10,64,20",
                List.of("bp", "generate", "terrain", "type", "radius", "opts"));
        assertNodes(dispatcher, "bp generate terrain perlin 16 42 at=10,64,20",
                List.of("bp", "generate", "terrain", "type", "radius", "seed", "opts"));
        assertNodes(dispatcher, "bp generate terrain perlin 16 42",
                List.of("bp", "generate", "terrain", "type", "radius", "seed"));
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

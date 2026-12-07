package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that registering typed optional arguments (e.g. density, thickness, iterations,
 * axis, height, scale) before {@code OptionsArgument.slot} ensures Brigadier routes values to
 * the typed argument rather than swallowing them into the greedy {@code opts} child, while
 * {@code name=value} options (like {@code at=}, {@code box=}, {@code mask=}, {@code -h})
 * still route cleanly to {@code opts} and legacy positional coordinate overrides are rejected
 * by option parsing rather than accepted as positional coordinates.
 */
class OptionsSiblingOrderingTest {

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    @BeforeAll
    static void registerTree() {
        CommandDispatcher<ServerCommandSource> raw = new CommandDispatcher<>();
        LiteralArgumentBuilder<ServerCommandSource> bpRoot = CommandManager.literal("bp");
        EditCommands.register(bpRoot, raw);
        ShapeCommands.register(bpRoot, raw);
        UtilCommands.register(bpRoot, raw);
        GenCommands.register(bpRoot, raw);
        LiteralCommandNode<ServerCommandSource> builtBp = bpRoot.build();

        dispatcher = new CommandDispatcher<>();
        LiteralCommandNode<ServerCommandSource> openBp = CommandManager.literal("bp").build();
        for (CommandNode<ServerCommandSource> category : builtBp.getChildren()) {
            LiteralCommandNode<ServerCommandSource> openCat = CommandManager.literal(category.getName()).build();
            for (CommandNode<ServerCommandSource> child : category.getChildren()) {
                openCat.addChild(child);
            }
            openBp.addChild(openCat);
        }
        dispatcher.getRoot().addChild(openBp);
    }

    private static List<String> parsedNodeNames(String command) {
        ParseResults<ServerCommandSource> parsed = dispatcher.parse(command, null);
        assertTrue(parsed.getExceptions().isEmpty(), () -> "Parse exceptions for '" + command + "': " + parsed.getExceptions());
        assertFalse(parsed.getReader().canRead(), () -> "Unconsumed trailing input '" + parsed.getReader().getRemaining() + "' for '" + command + "'");
        assertNotNull(parsed.getContext().getCommand(), () -> "Incomplete command for '" + command + "'");
        return parsed.getContext().getNodes().stream()
            .map(ParsedCommandNode::getNode)
            .map(CommandNode::getName)
            .collect(Collectors.toList());
    }

    private static void assertLegacyCoordsRejected(String command, Map<String, CommandOptions.Kind> declared) {
        ParseResults<ServerCommandSource> parsed = dispatcher.parse(command, null);
        List<String> nodes = parsed.getContext().getNodes().stream()
            .map(ParsedCommandNode::getNode)
            .map(CommandNode::getName)
            .collect(Collectors.toList());
        assertTrue(nodes.contains(OptionsArgument.NAME),
            () -> "Expected legacy coords to fall into opts slot rather than positional nodes for '" + command + "', got " + nodes);
        String optsRaw = parsed.getContext().getLastChild().getArguments().get(OptionsArgument.NAME).getResult().toString();
        assertThrows(OptionException.class,
            () -> CommandOptions.parse(optsRaw, declared, new FlagDictionary(), null),
            () -> "Expected CommandOptions.parse to reject legacy coords '" + optsRaw + "' for '" + command + "'");
    }

    @Test
    void editFloraRoutesNumbersToDensityAndMasksToOpts() {
        assertEquals(List.of("bp", "edit", "flora", "density"), parsedNodeNames("bp edit flora 100"));
        assertEquals(List.of("bp", "edit", "flora", "opts"), parsedNodeNames("bp edit flora mask=stone"));
        assertEquals(List.of("bp", "edit", "flora", "density", "opts"), parsedNodeNames("bp edit flora 100 mask=stone"));
    }

    @Test
    void editBoxAndTypedArgsRouteToOptsWhileRejectingPositionalSixInts() {
        assertEquals(List.of("bp", "edit", "hollow", "thickness"), parsedNodeNames("bp edit hollow 2"));
        assertEquals(List.of("bp", "edit", "hollow", "opts"), parsedNodeNames("bp edit hollow mask=stone"));
        assertEquals(List.of("bp", "edit", "hollow", "thickness", "opts"), parsedNodeNames("bp edit hollow 2 mask=stone"));

        assertEquals(List.of("bp", "edit", "smooth", "iterations"), parsedNodeNames("bp edit smooth 2"));
        assertEquals(List.of("bp", "edit", "smooth", "opts"), parsedNodeNames("bp edit smooth mask=dirt"));

        assertEquals(
            List.of("bp", "edit", "set", "pattern", "opts"),
            parsedNodeNames("bp edit set stone box=1,2,3..4,5,6"));
        assertEquals(
            List.of("bp", "edit", "set", "pattern", "opts"),
            parsedNodeNames("bp edit set stone mask=dirt box=1,2,3..4,5,6"));
        assertLegacyCoordsRejected("bp edit set stone 1 2 3 4 5 6", OptionsArgument.EDIT);
    }

    @Test
    void shapeSphereAndCircleRouteAtOptionWhileKeepingFlagsAndAxis() {
        assertEquals(
            List.of("bp", "shape", "sphere", "block", "radius", "opts"),
            parsedNodeNames("bp shape sphere stone 5 at=0,64,0"));
        assertEquals(
            List.of("bp", "shape", "sphere", "block", "radius", "opts"),
            parsedNodeNames("bp shape sphere stone 5 -h"));
        assertEquals(
            List.of("bp", "shape", "sphere", "block", "radius", "opts"),
            parsedNodeNames("bp shape sphere stone 5 at=0,64,0 -h mask=air"));
        assertLegacyCoordsRejected("bp shape sphere stone 5 0 64 0", OptionsArgument.SHAPE);

        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "opts"),
            parsedNodeNames("bp shape circle stone 5 at=0,64,0"));
        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "axis"),
            parsedNodeNames("bp shape circle stone 5 x"));
        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "axis", "opts"),
            parsedNodeNames("bp shape circle stone 5 x at=0,64,0 -h"));
        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "opts"),
            parsedNodeNames("bp shape circle stone 5 -h"));
        assertLegacyCoordsRejected("bp shape circle stone 5 0 64 0", OptionsArgument.SHAPE);
    }

    @Test
    void nearAndGenRouteTypedArgsBeforeAtOption() {
        assertEquals(
            List.of("bp", "near", "removeabove", "size", "height", "opts"),
            parsedNodeNames("bp near removeabove 4 12 at=0,64,0"));
        assertEquals(
            List.of("bp", "near", "removeabove", "size", "opts"),
            parsedNodeNames("bp near removeabove 4 at=0,64,0"));
        assertEquals(
            List.of("bp", "near", "drain", "radius", "opts"),
            parsedNodeNames("bp near drain 5 at=0,64,0"));
        assertLegacyCoordsRejected("bp near drain 5 0 64 0", OptionsArgument.AT);

        assertEquals(
            List.of("bp", "gen", "heightmap", "file", "pattern", "maxHeight", "opts"),
            parsedNodeNames("bp gen heightmap test stone 100 at=0,64,0"));
        assertEquals(
            List.of("bp", "gen", "heightmap", "file", "pattern", "opts"),
            parsedNodeNames("bp gen heightmap test stone at=0,64,0"));
        assertEquals(
            List.of("bp", "gen", "recipe", "arch", "span", "pattern", "opts"),
            parsedNodeNames("bp gen recipe arch 5 stone facing=east at=0,64,0"));
        assertLegacyCoordsRejected("bp gen tree oak 0 64 0",
            OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "salt", CommandOptions.Kind.VALUE));
    }
}
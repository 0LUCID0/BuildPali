package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that registering typed optional arguments (e.g. density, thickness, iterations,
 * coordinates) before {@code OptionsArgument.slot} ensures Brigadier routes numbers to the typed
 * argument rather than swallowing them into the greedy {@code opts} child, while option words
 * still fall through to {@code opts}.
 */
class OptionsSiblingOrderingTest {

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    @BeforeAll
    static void registerTree() {
        CommandDispatcher<ServerCommandSource> raw = new CommandDispatcher<>();
        LiteralArgumentBuilder<ServerCommandSource> bpRoot = CommandManager.literal("bp");
        EditCommands.register(bpRoot, raw);
        ShapeCommands.register(bpRoot, raw);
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

    @Test
    void editFloraRoutesNumbersToDensityAndMasksToOpts() {
        assertEquals(List.of("bp", "edit", "flora", "density"), parsedNodeNames("bp edit flora 100"));
        assertEquals(List.of("bp", "edit", "flora", "opts"), parsedNodeNames("bp edit flora mask=stone"));
        assertEquals(List.of("bp", "edit", "flora", "density", "opts"), parsedNodeNames("bp edit flora 100 mask=stone"));
    }

    @Test
    void editHollowSmoothAndCoordsPreferTypedArgsOverOpts() {
        assertEquals(List.of("bp", "edit", "hollow", "thickness"), parsedNodeNames("bp edit hollow 2"));
        assertEquals(List.of("bp", "edit", "hollow", "opts"), parsedNodeNames("bp edit hollow mask=stone"));
        assertEquals(List.of("bp", "edit", "hollow", "thickness", "opts"), parsedNodeNames("bp edit hollow 2 mask=stone"));

        assertEquals(List.of("bp", "edit", "smooth", "iterations"), parsedNodeNames("bp edit smooth 2"));
        assertEquals(List.of("bp", "edit", "smooth", "opts"), parsedNodeNames("bp edit smooth mask=dirt"));

        assertEquals(
            List.of("bp", "edit", "set", "pattern", "x1", "y1", "z1", "x2", "y2", "z2"),
            parsedNodeNames("bp edit set stone 1 2 3 4 5 6"));
        assertEquals(
            List.of("bp", "edit", "set", "pattern", "opts"),
            parsedNodeNames("bp edit set stone mask=dirt"));
        assertEquals(
            List.of("bp", "edit", "set", "pattern", "x1", "y1", "z1", "x2", "y2", "z2", "opts"),
            parsedNodeNames("bp edit set stone 1 2 3 4 5 6 mask=dirt"));
    }

    @Test
    void shapeSphereAndCirclePreferCoordsOverOptsWhileKeepingFlagsAndAxis() {
        assertEquals(
            List.of("bp", "shape", "sphere", "block", "radius", "x", "y", "z"),
            parsedNodeNames("bp shape sphere stone 5 0 64 0"));
        assertEquals(
            List.of("bp", "shape", "sphere", "block", "radius", "opts"),
            parsedNodeNames("bp shape sphere stone 5 -h"));
        assertEquals(
            List.of("bp", "shape", "sphere", "block", "radius", "opts"),
            parsedNodeNames("bp shape sphere stone 5 mask=air"));
        assertEquals(
            List.of("bp", "shape", "sphere", "block", "radius", "x", "y", "z", "opts"),
            parsedNodeNames("bp shape sphere stone 5 0 64 0 -h mask=air"));

        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "cx", "cy", "cz"),
            parsedNodeNames("bp shape circle stone 5 0 64 0"));
        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "x"),
            parsedNodeNames("bp shape circle stone 5 x"));
        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "x", "cx", "cy", "cz", "opts"),
            parsedNodeNames("bp shape circle stone 5 x 0 64 0 -h"));
        assertEquals(
            List.of("bp", "shape", "circle", "block", "radius", "opts"),
            parsedNodeNames("bp shape circle stone 5 -h"));
    }
}

package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.api.command.syntax.ClosestName;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.SysConfig;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that typed optional arguments route ahead of {@code OptionsArgument.slot}, legacy forms are rejected, and moved commands parse at their canonical paths.
 *
 * <p>Parts:
 * <ul>
 *   <li>Family routing and point/shape/option ordering tests</li>
 *   <li>Unified command-path and retired-path checks across categories</li>
 *   <li>Root typo suggestion and {@code SysConfig} player-key checks</li>
 * </ul>
 */
class OptionsSiblingOrderingTest {

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    @BeforeAll
    static void registerTree() {
        dispatcher = TestCommandTree.open();
    }

    @Test
    void namedCommandFamiliesResolveToTheirOwnActions() {
        assertEquals(List.of("bp", "history", "undo", "selection"), parsedNodeNames("bp history undo selection"));
        assertEquals(List.of("bp", "history", "snapshot", "use", "name"), parsedNodeNames("bp history snapshot use 2"));
        assertEquals(List.of("bp", "near", "remove", "block", "mask", "radius"), parsedNodeNames("bp near remove block stone 4"));
        assertEquals(List.of("bp", "near", "remove", "block", "mask", "radius", "opts"), parsedNodeNames("bp near remove block #leaves,stone 4 mask=!air"));
        assertEquals(List.of("bp", "world", "biome", "list", "page"), parsedNodeNames("bp world biome list 2"));
        assertEquals(List.of("bp", "edit", "noise", "type", "opts"), parsedNodeNames("bp edit noise simplex rng=splitmix64 seed=-42"));
        assertEquals(List.of("bp", "edit", "noise", "type", "scale", "opts"), parsedNodeNames("bp edit noise value 0.25 seed=0 at=pos2"));
        assertCannotExecute("bp generate noise simplex seed=42");
        assertCannotExecute("bp generate layers 0..1 stone");
        assertNull(dispatcher.getRoot().getChild("bp").getChild("edit").getChild("layers"), "edit layers became the height() pattern");
        assertEquals(List.of("bp", "edit", "set", "pattern", "opts"),
            parsedNodeNames("bp edit set height(-4..-1,minecraft:stone,0..2,scatter(0.5,dirt)) mask=air box=pos1..pos2"));
        assertEquals(List.of("bp", "edit", "surface", "pattern", "opts"), parsedNodeNames("bp edit surface grass_block depth=3"));
        assertNull(dispatcher.getRoot().getChild("bp").getChild("edit").getChild("layer"), "edit layer became edit surface depth=");
        assertCannotExecute("bp world biome set plains");
        assertEquals(List.of("bp", "edit", "biome", "set", "biome"), parsedNodeNames("bp edit biome set plains"));
        assertEquals(List.of("bp", "world", "biome", "info"), parsedNodeNames("bp world biome info"));
    }

    @Test
    void brushOnlyTerrainOperationsHaveNearCommands() {
        assertEquals(List.of("bp", "near", "raise", "radius", "amount", "opts"), parsedNodeNames("bp near raise 5 2 at=pos1"));
        assertEquals(List.of("bp", "near", "raise", "radius", "opts"), parsedNodeNames("bp near raise 5 mask=grass_block"));
        assertEquals(List.of("bp", "near", "lower", "radius"), parsedNodeNames("bp near lower 5"));
        assertEquals(List.of("bp", "near", "flatten", "radius", "depth"), parsedNodeNames("bp near flatten 6 4"));
        for (String op : List.of("erode", "fillgaps", "gravity", "pull"))
            assertEquals(List.of("bp", "near", op, "radius", "opts"), parsedNodeNames("bp near " + op + " 4 at=aim"), op);
        assertEquals(List.of("bp", "near", "scatter", "pattern", "radius", "density"), parsedNodeNames("bp near scatter stone 4 0.3"));
        assertEquals(List.of("bp", "near", "scatter", "pattern", "radius", "density", "opts"), parsedNodeNames("bp near scatter dirt 4 0.125 cells=all edge=4 mask=grass_block"));
        assertEquals(List.of("bp", "near", "scatter", "pattern", "radius", "opts"), parsedNodeNames("bp near scatter dirt 4 cells=all"));
        assertEquals(List.of("bp", "edit", "scatter", "pattern", "opts"), parsedNodeNames("bp edit scatter dirt cells=all"));
        assertEquals(List.of("bp", "tool", "brush", "scatter", "pattern", "radius", "opts"), parsedNodeNames("bp tool brush scatter dirt 4 edge=2"));
        assertEquals(List.of("bp", "tool", "brush", "scatter", "pattern", "radius", "density", "opts"), parsedNodeNames("bp tool brush scatter stone 5 0.5 cells=all edge=5"));
        assertEquals(List.of("bp", "near", "layer", "pattern", "radius"), parsedNodeNames("bp near layer grass_block 6"));
        assertEquals(List.of("bp", "near", "morph", "radius", "erode_faces", "erode_iterations", "grow_faces", "grow_iterations"),
            parsedNodeNames("bp near morph 5 3 1 3 1"));
        assertEquals(List.of("bp", "edit", "raise", "amount", "opts"), parsedNodeNames("bp edit raise 3 edge=2 mask=grass_block"));
        assertEquals(List.of("bp", "edit", "lower", "amount"), parsedNodeNames("bp edit lower 2"));
        assertCannotExecute("bp edit raise 0");
        assertEquals(List.of("bp", "edit", "flatten", "y", "opts"), parsedNodeNames("bp edit flatten -12 edge=3"));
        assertEquals(List.of("bp", "edit", "erode", "opts"), parsedNodeNames("bp edit erode edge=2"));
        assertEquals(List.of("bp", "edit", "erode", "iterations"), parsedNodeNames("bp edit erode 3"));
        assertEquals(List.of("bp", "edit", "scatter", "pattern", "density", "opts"), parsedNodeNames("bp edit scatter poppy 0.2 edge=4"));
        assertEquals(List.of("bp", "edit", "surface", "pattern", "opts"), parsedNodeNames("bp edit surface sand depth=3 mask=grass_block"));
        assertEquals(List.of("bp", "edit", "morph", "erode_faces", "erode_iterations", "grow_faces", "grow_iterations"),
            parsedNodeNames("bp edit morph 4 1 3 1"));
        assertEquals(List.of("bp", "edit", "fillgaps", "opts"), parsedNodeNames("bp edit fillgaps mask=stone"));
        assertCannotExecute("bp near raise 0");
    }

    @Test
    void selectionCornersTakeOnePoint() {
        for (int i = 1; i <= 2; i++) {
            String point = "pos" + i;
            String command = "bp selection " + point;
            assertEquals(List.of("bp", "selection", point), parsedNodeNames(command));
            for (String p : List.of("-2 64 8", "~ ~1 ~", "^ ^ ^2", "me", "aim", "pos1", "pos2"))
                assertEquals(List.of("bp", "selection", point, "point"), parsedNodeNames(command + " " + p), p);
            assertCannotExecute(command + " ray");
            assertCannotExecute("bp selection hpos" + i);
            assertCannotExecute(command + " -r");
        }
    }

    @Test
    void everyShapeAcceptsAPatternAsItsFirstArgument() {
        for (String spec : List.of("sphere 2", "cylinder 2 3", "cone 2 3", "pyramid 3", "torus 3 1",
                "dome 2", "circle 2", "ellipsoid 2 3 4", "cuboid 2 3 4")) {
            String[] args = spec.split(" ", 2);
            assertEquals("pattern", parsedNodeNames("bp generate " + args[0] + " stone,dirt " + args[1]).get(3));
        }
    }

    private static void assertCannotExecute(String command) {
        ParseResults<ServerCommandSource> parsed = dispatcher.parse(command, null);
        boolean rejected = !parsed.getExceptions().isEmpty()
            || parsed.getReader().canRead()
            || parsed.getContext().getCommand() == null;
        assertTrue(rejected, () -> "Expected command to be rejected: '" + command + "' (nodes="
            + parsed.getContext().getNodes().stream().map(n -> n.getNode().getName()).collect(Collectors.toList()) + ")");
    }

    private static void assertOptionsRejected(String command, Map<String, CommandOptions.Kind> declared) {
        ParseResults<ServerCommandSource> parsed = dispatcher.parse(command, null);
        if (!parsed.getExceptions().isEmpty() || parsed.getReader().canRead() || parsed.getContext().getCommand() == null) {
            return;
        }
        String optsRaw = parsed.getContext().getLastChild().getArguments().get(OptionsArgument.NAME).getResult().toString();
        assertThrows(OptionException.class,
            () -> CommandOptions.parse(optsRaw, declared, new FlagDictionary(), null),
            () -> "Expected CommandOptions.parse to reject '" + optsRaw + "' for '" + command + "'");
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
        assertEquals(List.of("bp", "edit", "flora", "density"), parsedNodeNames("bp edit flora 1"));
        assertEquals(List.of("bp", "edit", "flora", "opts"), parsedNodeNames("bp edit flora mask=stone"));
        assertEquals(List.of("bp", "edit", "flora", "density", "opts"), parsedNodeNames("bp edit flora 1 mask=stone"));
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
    void selectionGeneratorsLiveUnderEditWithMaskAndBox() {
        assertEquals(List.of("bp", "edit", "ore", "pattern", "size", "count", "opts"),
            parsedNodeNames("bp edit ore coal_ore 4 8 mask=stone box=0,0,0..9,9,9"));
        assertEquals(List.of("bp", "edit", "ore", "pattern", "size"),
            parsedNodeNames("bp edit ore coal_ore 4"));
        assertEquals(List.of("bp", "edit", "ores", "opts"),
            parsedNodeNames("bp edit ores ground=stone|dirt box=0,0,0..9,9,9"));
        assertEquals(List.of("bp", "edit", "caves", "density", "opts"),
            parsedNodeNames("bp edit caves 0.7 seed=42 mask=stone"));
        assertEquals(List.of("bp", "edit", "caves"), parsedNodeNames("bp edit caves"));
        for (String gone : new String[]{"bp generate generate stone y<0", "bp generate ore coal_ore 4", "bp generate ores", "bp generate caves"}) {
            ParseResults<ServerCommandSource> parsed = dispatcher.parse(gone, null);
            assertTrue(parsed.getContext().getCommand() == null || parsed.getReader().canRead()
                    || !parsed.getExceptions().isEmpty(), () -> "'" + gone + "' should no longer reach a command");
        }
    }

    @Test
    void shapesTakeDirScaleAndPyramidHeight() {
        assertEquals(List.of("bp", "generate", "cylinder", "pattern", "radius", "height", "opts"),
            parsedNodeNames("bp generate cylinder stone 3 10 dir=east scale=1,2,1"));
        assertEquals(List.of("bp", "generate", "pyramid", "pattern", "size", "opts"),
            parsedNodeNames("bp generate pyramid stone 9 height=4 dir=down -h"));
        assertEquals(List.of("bp", "generate", "torus", "pattern", "major_radius", "minor_radius", "opts"),
            parsedNodeNames("bp generate torus stone 8 2 dir=north"));
    }

    @Test
    void shapeSphereAndCircleRouteAtOptionWhileKeepingFlagsAndAxis() {
        assertEquals(
            List.of("bp", "generate", "sphere", "pattern", "radius", "opts"),
            parsedNodeNames("bp generate sphere stone 5 at=0,64,0"));
        assertEquals(
            List.of("bp", "generate", "sphere", "pattern", "radius", "opts"),
            parsedNodeNames("bp generate sphere stone 5 -h"));
        assertEquals(
            List.of("bp", "generate", "sphere", "pattern", "radius", "opts"),
            parsedNodeNames("bp generate sphere stone 5 at=0,64,0 -h mask=air"));
        assertLegacyCoordsRejected("bp generate sphere stone 5 0 64 0", OptionsArgument.SHAPE);

        assertEquals(
            List.of("bp", "generate", "circle", "pattern", "radius", "opts"),
            parsedNodeNames("bp generate circle stone 5 at=0,64,0"));
        assertEquals(
            List.of("bp", "generate", "circle", "pattern", "radius", "axis"),
            parsedNodeNames("bp generate circle stone 5 x"));
        assertEquals(
            List.of("bp", "generate", "circle", "pattern", "radius", "axis", "opts"),
            parsedNodeNames("bp generate circle stone 5 x at=0,64,0 -h"));
        assertEquals(
            List.of("bp", "generate", "circle", "pattern", "radius", "opts"),
            parsedNodeNames("bp generate circle stone 5 -h"));
        assertLegacyCoordsRejected("bp generate circle stone 5 0 64 0", OptionsArgument.SHAPE);
    }

    @Test
    void nearAndGenRouteTypedArgsBeforeAtOption() {
        assertEquals(
            List.of("bp", "near", "remove", "above", "radius", "height", "opts"),
            parsedNodeNames("bp near remove above 4 12 at=0,64,0"));
        assertEquals(
            List.of("bp", "near", "remove", "above", "radius", "opts"),
            parsedNodeNames("bp near remove above 4 at=0,64,0"));
        assertEquals(
            List.of("bp", "near", "drain", "radius", "opts"),
            parsedNodeNames("bp near drain 5 at=0,64,0"));
        assertLegacyCoordsRejected("bp near drain 5 0 64 0", OptionsArgument.AT_MASK);

        assertEquals(
            List.of("bp", "generate", "heightmap", "file", "pattern", "height", "opts"),
            parsedNodeNames("bp generate heightmap test stone 100 at=0,64,0"));
        assertEquals(
            List.of("bp", "generate", "heightmap", "file", "pattern", "opts"),
            parsedNodeNames("bp generate heightmap test stone at=0,64,0"));
        assertLegacyCoordsRejected("bp generate tree oak 0 64 0",
            OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "seed", CommandOptions.Kind.VALUE));
    }

    @Test
    void unifiedCommandPathsAndOptionsParseCleanly() {
        assertEquals(List.of("bp", "mask", "transform", "transform"), parsedNodeNames("bp mask transform offset(0,1,0)"));
        assertEquals(List.of("bp", "mask", "texture", "blocks"), parsedNodeNames("bp mask texture stone"));
        assertEquals(List.of("bp", "tool", "source", "mask"), parsedNodeNames("bp tool source stone"));
        assertEquals(List.of("bp", "custom", "brush", "save", "name"), parsedNodeNames("bp custom brush save demo"));
        assertEquals(List.of("bp", "custom", "brush", "load", "name"), parsedNodeNames("bp custom brush load demo"));
        assertEquals(List.of("bp", "custom", "brush", "list"), parsedNodeNames("bp custom brush list"));

        assertEquals(List.of("bp", "selection", "cylinder", "radius", "height", "opts"),
            parsedNodeNames("bp selection cylinder 5 10 at=0,64,0"));
        assertEquals(List.of("bp", "selection", "sphere", "radius", "opts"),
            parsedNodeNames("bp selection sphere 5 at=0,64,0"));
        assertEquals(List.of("bp", "selection", "ellipsoid", "rx", "ry", "rz", "opts"),
            parsedNodeNames("bp selection ellipsoid 3 4 5 at=0,64,0"));
        assertCannotExecute("bp selection cylinder 0 64 0 5 10");
        assertCannotExecute("bp selection sphere 0 64 0 5");
        assertLegacyCoordsRejected("bp selection cylinder 5 10 0 64 0", OptionsArgument.AT);
        assertLegacyCoordsRejected("bp selection sphere 5 0 64 0", OptionsArgument.AT);

        assertEquals(List.of("bp", "schematic", "materials", "name"), parsedNodeNames("bp schematic materials demo"));
        assertEquals(List.of("bp", "schematic", "info", "name"), parsedNodeNames("bp schematic info demo"));
        assertEquals(List.of("bp", "schematic", "save", "name", "opts"), parsedNodeNames("bp schematic save demo from=object"));
        assertEquals(List.of("bp", "schematic", "paste", "name", "opts"), parsedNodeNames("bp schematic paste demo hidden=true"));
        assertEquals(List.of("bp", "clipboard", "copy", "opts"), parsedNodeNames("bp clipboard copy lazy=true"));
        assertEquals(List.of("bp", "clipboard", "rotate", "angle", "axis"), parsedNodeNames("bp clipboard rotate 90 x"));
        assertEquals(List.of("bp", "edit", "generate", "pattern", "expression", "opts"),
            parsedNodeNames("bp edit generate stone x*x+z*z<9 mask=air box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "tool", "brush", "deform", "expression", "radius"),
            parsedNodeNames("bp tool brush deform y-=1 5"));
        assertEquals(List.of("bp", "tool", "brush", "deform", "expression"),
            parsedNodeNames("bp tool brush deform y-=1"));
        assertEquals(List.of("bp", "tool", "brush", "layer", "pattern", "radius", "opts"),
            parsedNodeNames("bp tool brush layer grass_block 5 mid=dirt base=stone"));
        assertEquals(List.of("bp", "tool", "brush", "layer", "pattern", "opts"),
            parsedNodeNames("bp tool brush layer grass_block mid=dirt"));
        assertEquals(List.of("bp", "tool", "size", "radius"), parsedNodeNames("bp tool size 10"));
        assertEquals(List.of("bp", "tool", "mask", "mask"), parsedNodeNames("bp tool mask air"));
        assertEquals(List.of("bp", "tool", "transform", "transform"), parsedNodeNames("bp tool transform none"));
        assertEquals(List.of("bp", "tool", "scroll", "action"), parsedNodeNames("bp tool scroll size"));
        assertEquals(List.of("bp", "tool", "apply"), parsedNodeNames("bp tool apply"));
        assertEquals(List.of("bp", "tool", "unbind"), parsedNodeNames("bp tool unbind"));
        assertEquals(List.of("bp", "tool", "target", "offset", "offset"), parsedNodeNames("bp tool target offset 2"));
        assertEquals(List.of("bp", "tool", "target", "mode", "offset"), parsedNodeNames("bp tool target block 2"));
        assertEquals(List.of("bp", "tool", "bind", "replace", "pattern"), parsedNodeNames("bp tool bind replace stone"));
        assertEquals(List.of("bp", "tool", "bind", "deletetree"), parsedNodeNames("bp tool bind deletetree"));
        assertEquals(List.of("bp", "tool", "bind", "feature", "id"), parsedNodeNames("bp tool bind feature minecraft:oak"));
        assertEquals(List.of("bp", "tool", "bind", "structure", "id"), parsedNodeNames("bp tool bind structure minecraft:igloo"));
        assertEquals(List.of("bp", "tool", "bind", "flood", "pattern", "radius"), parsedNodeNames("bp tool bind flood stone 8"));
        assertEquals(List.of("bp", "tool", "bind", "superpickaxe", "area", "radius"), parsedNodeNames("bp tool bind superpickaxe area 4"));

        assertEquals(List.of("bp", "object", "scan", "radius", "opts"), parsedNodeNames("bp object scan 8 at=0,64,0"));
        assertEquals(List.of("bp", "object", "repeat", "count"), parsedNodeNames("bp object repeat 2"));
        assertEquals(List.of("bp", "object", "clear"), parsedNodeNames("bp object clear"));

        assertEquals(List.of("bp", "custom", "alias", "list"), parsedNodeNames("bp custom alias list"));
        assertEquals(List.of("bp", "custom", "alias", "list", "all"), parsedNodeNames("bp custom alias list all"));
        assertEquals(List.of("bp", "custom", "alias", "delete", "name"), parsedNodeNames("bp custom alias delete foo"));
        assertEquals(List.of("bp", "custom", "alias", "global", "add", "name"), parsedNodeNames("bp custom alias global add foo"));
        assertEquals(List.of("bp", "custom", "alias", "global", "delete", "name"), parsedNodeNames("bp custom alias global delete foo"));
        assertEquals(List.of("bp", "custom", "alias", "global", "list"), parsedNodeNames("bp custom alias global list"));
        assertEquals(List.of("bp", "custom", "alias", "root", "add", "name"), parsedNodeNames("bp custom alias root add foo"));
        assertEquals(List.of("bp", "custom", "alias", "root", "delete", "name"), parsedNodeNames("bp custom alias root delete foo"));
        assertEquals(List.of("bp", "custom", "alias", "root", "list"), parsedNodeNames("bp custom alias root list"));

        assertEquals(List.of("bp", "custom", "macro", "root", "add", "name"), parsedNodeNames("bp custom macro root add foo"));
        assertEquals(List.of("bp", "custom", "macro", "root", "delete", "name"), parsedNodeNames("bp custom macro root delete foo"));
        assertEquals(List.of("bp", "custom", "arguments", "delete", "name"), parsedNodeNames("bp custom arguments delete foo"));
        assertEquals(List.of("bp", "custom", "arguments", "global", "delete", "name"), parsedNodeNames("bp custom arguments global delete foo"));
        assertEquals(List.of("bp", "custom", "flag", "delete", "letter"), parsedNodeNames("bp custom flag delete f"));
        assertEquals(List.of("bp", "custom", "preset", "delete", "pack"), parsedNodeNames("bp custom preset delete foo"));
        assertEquals(List.of("bp", "world", "chunk", "info"), parsedNodeNames("bp world chunk info"));
        assertEquals(List.of("bp", "world", "chunk", "pregenerate", "radius"), parsedNodeNames("bp world chunk pregenerate 8"));
        assertEquals(List.of("bp", "world", "chunk", "pregenerate", "status"), parsedNodeNames("bp world chunk pregenerate status"));
        assertEquals(List.of("bp", "world", "chunk", "pregenerate", "stop"), parsedNodeNames("bp world chunk pregenerate stop"));
        assertEquals(List.of("bp", "system", "configuration", "key", "value"),
            parsedNodeNames("bp system configuration performance.lighting delayed"));
        assertEquals(List.of("bp", "selection", "region", "save", "name"), parsedNodeNames("bp selection region save foo"));
        assertEquals(List.of("bp", "selection", "region", "list"), parsedNodeNames("bp selection region list"));
        assertEquals(List.of("bp", "selection", "region", "delete", "name"), parsedNodeNames("bp selection region delete foo"));
        assertEquals(List.of("bp", "selection", "region", "clear"), parsedNodeNames("bp selection region clear"));
        assertEquals(List.of("bp", "selection", "chunks"), parsedNodeNames("bp selection chunks"));
        assertEquals(List.of("bp", "selection", "expand", "max"), parsedNodeNames("bp selection expand max"));
        assertEquals(List.of("bp", "selection", "expand", "max", "up"), parsedNodeNames("bp selection expand max up"));
        assertEquals(List.of("bp", "selection", "expand", "max", "down"), parsedNodeNames("bp selection expand max down"));
        assertEquals(List.of("bp", "selection", "expand", "max", "vertical"), parsedNodeNames("bp selection expand max vertical"));
        assertEquals(List.of("bp", "selection", "refine", "box"), parsedNodeNames("bp selection refine box"));
        assertEquals(List.of("bp", "selection", "refine", "convex"), parsedNodeNames("bp selection refine convex"));

        assertEquals(List.of("bp", "near", "sculpt", "slopepaint", "radius"),
            parsedNodeNames("bp near sculpt slopepaint 10"));
        assertEquals(List.of("bp", "near", "sculpt", "raise", "opts"),
            parsedNodeNames("bp near sculpt raise at=0,64,0 mask=grass_block"));
        assertEquals(List.of("bp", "near", "sculpt", "raise", "radius", "opts"),
            parsedNodeNames("bp near sculpt raise 8 at=0,64,0"));
        assertEquals(List.of("bp", "near", "sculpt", "raise", "radius", "strength", "opts"),
            parsedNodeNames("bp near sculpt raise 8 4.0 mask=stone"));
        assertEquals(List.of("bp", "near", "sculpt", "raise", "radius", "strength", "falloff", "opts"),
            parsedNodeNames("bp near sculpt raise 8 4.0 cosine at=0,64,0"));
        assertEquals(List.of("bp", "near", "sculpt", "raise", "radius", "strength", "falloff", "pattern", "opts"),
            parsedNodeNames("bp near sculpt raise 8 4.0 cosine stone at=0,64,0 mask=dirt"));

        assertEquals(List.of("bp", "history", "clipboard", "list"), parsedNodeNames("bp history clipboard list"));
        assertEquals(List.of("bp", "history", "undo", "clipboard"), parsedNodeNames("bp history undo clipboard"));
        assertEquals(List.of("bp", "history", "clipboard", "use", "index"), parsedNodeNames("bp history clipboard use 1"));
        assertEquals(List.of("bp", "history", "undo", "count"), parsedNodeNames("bp history undo 5"));
        assertEquals(List.of("bp", "history", "undo", "block", "count"), parsedNodeNames("bp history undo block 3"));
        assertEquals(List.of("bp", "history", "undo", "clipboard", "count"), parsedNodeNames("bp history undo clipboard 2"));
        assertEquals(List.of("bp", "history", "undo", "tool"), parsedNodeNames("bp history undo tool"));
        assertEquals(List.of("bp", "history", "redo", "all", "count"), parsedNodeNames("bp history redo all 2"));
        assertEquals(List.of("bp", "history", "clear", "block"), parsedNodeNames("bp history clear block"));
        assertEquals(List.of("bp", "history", "clear", "selection"), parsedNodeNames("bp history clear selection"));
        assertEquals(List.of("bp", "history", "clear", "clipboard"), parsedNodeNames("bp history clear clipboard"));
        assertEquals(List.of("bp", "history", "clear", "tool"), parsedNodeNames("bp history clear tool"));
        assertEquals(List.of("bp", "history", "tool"), parsedNodeNames("bp history tool"));
        assertEquals(List.of("bp", "history", "selection"), parsedNodeNames("bp history selection"));
        assertEquals(List.of("bp", "history", "snapshot", "save", "name"), parsedNodeNames("bp history snapshot save foo"));
        assertEquals(List.of("bp", "history", "snapshot", "restore", "name"), parsedNodeNames("bp history snapshot restore foo"));
        assertEquals(List.of("bp", "history", "snapshot", "list"), parsedNodeNames("bp history snapshot list"));
        assertEquals(List.of("bp", "history", "snapshot", "delete", "name"), parsedNodeNames("bp history snapshot delete foo"));
        assertEquals(List.of("bp", "history", "snapshot", "use", "name"), parsedNodeNames("bp history snapshot use foo"));
        assertEquals(List.of("bp", "history", "rollback", "player", "minutes", "radius", "opts"), parsedNodeNames("bp history rollback steve 60 5 at=0,64,0"));
        assertEquals(List.of("bp", "history", "rollback", "player", "opts"), parsedNodeNames("bp history rollback steve inselection=true"));
        assertEquals(List.of("bp", "history", "rerun", "player", "minutes", "radius", "opts"), parsedNodeNames("bp history rerun steve 60 5 at=0,64,0"));
        assertEquals(List.of("bp", "history", "rerun", "player", "opts"), parsedNodeNames("bp history rerun steve inselection=true"));
        assertEquals(List.of("bp", "history", "find", "minutes", "radius", "opts"), parsedNodeNames("bp history find 30 16 at=0,64,0"));
        assertEquals(List.of("bp", "history", "find", "minutes", "opts"), parsedNodeNames("bp history find 5 at=0,64,0"));

        assertEquals(List.of("bp", "near", "fill", "pattern", "radius", "opts"), parsedNodeNames("bp near fill stone 5 at=0,64,0"));
        assertEquals(List.of("bp", "near", "fill", "pattern", "radius", "opts"), parsedNodeNames("bp near fill stone 5 recursive at=0,64,0 mask=air"));
        assertEquals(List.of("bp", "near", "fix", "water", "radius", "opts"), parsedNodeNames("bp near fix water 6 at=0,64,0 mask=water"));
        assertEquals(List.of("bp", "near", "fix", "lava", "radius"), parsedNodeNames("bp near fix lava 6"));
        assertEquals(List.of("bp", "near", "fix", "liquid", "radius", "opts"), parsedNodeNames("bp near fix liquid 6 mask=notair()"));
        assertEquals(List.of("bp", "near", "drain", "radius", "opts"), parsedNodeNames("bp near drain 8 mask=water"));
        assertEquals(List.of("bp", "near", "extinguish", "radius", "opts"), parsedNodeNames("bp near extinguish 10 at=0,64,0 mask=fire"));
        assertEquals(List.of("bp", "near", "flora", "radius", "density", "opts"), parsedNodeNames("bp near flora 5 0.1 at=0,64,0 mask=air"));
        assertEquals(List.of("bp", "near", "forest", "type", "radius", "density", "opts"), parsedNodeNames("bp near forest oak 5 0.1 at=0,64,0 mask=air"));
        assertEquals(List.of("bp", "near", "pumpkins", "radius", "density", "opts"), parsedNodeNames("bp near pumpkins 5 0.1 at=0,64,0 mask=air"));
        assertEquals(List.of("bp", "near", "dress", "terrain", "radius", "opts"), parsedNodeNames("bp near dress terrain 8 mask=grass_block"));
        assertEquals(List.of("bp", "near", "layer", "pattern", "radius", "opts"), parsedNodeNames("bp near layer grass_block 6 mid=dirt base=stone at=0,64,0"));
        assertEquals(List.of("bp", "near", "remove", "above", "radius", "height", "opts"), parsedNodeNames("bp near remove above 4 12 mask=leaves"));
        assertEquals(List.of("bp", "near", "remove", "below", "radius", "opts"), parsedNodeNames("bp near remove below 4 at=0,64,0"));
        assertEquals(List.of("bp", "near", "remove", "mobs"), parsedNodeNames("bp near remove mobs"));
        assertEquals(List.of("bp", "near", "remove", "mobs", "radius", "opts"), parsedNodeNames("bp near remove mobs 10 -r at=0,64,0"));
        assertEquals(List.of("bp", "near", "remove", "entity", "type"), parsedNodeNames("bp near remove entity items"));
        assertEquals(List.of("bp", "near", "remove", "entity", "type", "opts"), parsedNodeNames("bp near remove entity items at=0,64,0"));
        assertEquals(List.of("bp", "near", "remove", "entity", "type", "radius", "opts"), parsedNodeNames("bp near remove entity items 10 at=0,64,0"));

        assertEquals(List.of("bp", "object", "scan", "radius", "opts"), parsedNodeNames("bp object scan 10 at=0,64,0"));
        assertEquals(List.of("bp", "object", "rotate", "angle", "axis"), parsedNodeNames("bp object rotate 90 x"));
        assertEquals(List.of("bp", "object", "flip"), parsedNodeNames("bp object flip"));
        assertEquals(List.of("bp", "object", "flip", "axis"), parsedNodeNames("bp object flip north"));
        assertEquals(List.of("bp", "object", "replace", "from", "to"), parsedNodeNames("bp object replace stone dirt"));

        assertEquals(List.of("bp", "entity", "place", "block", "block", "opts"), parsedNodeNames("bp entity place block oak_stairs[facing=east] at=0,64,0 scale=0.5"));
        assertEquals(List.of("bp", "entity", "place", "text", "line1", "opts"), parsedNodeNames("bp entity place text \"a b\" scale=2"));
        assertEquals(List.of("bp", "entity", "place", "text", "line1", "line2", "opts"), parsedNodeNames("bp entity place text \"a b\" \"c\" alignment=left"));
        assertEquals(List.of("bp", "entity", "place", "armorstand", "opts"), parsedNodeNames("bp entity place armorstand arms=true head=0,30,0"));
        assertEquals(List.of("bp", "entity", "set", "item", "targets", "item"), parsedNodeNames("bp entity set item Steve minecraft:stick"));
        assertEquals(List.of("bp", "entity", "move", "targets", "dx", "dy", "dz"), parsedNodeNames("bp entity move 0-0-0-0-1 0.5 0 -1.25"));
        assertEquals(List.of("bp", "entity", "rotate", "targets", "angle", "axis"), parsedNodeNames("bp entity rotate Steve 22.5 x"));
        assertEquals(List.of("bp", "entity", "scale", "targets", "x", "y", "z"), parsedNodeNames("bp entity scale Steve 1 2 1"));
        assertEquals(List.of("bp", "entity", "clone", "targets"), parsedNodeNames("bp entity clone Steve"));
        assertEquals(List.of("bp", "entity", "edit", "targets", "opts"), parsedNodeNames("bp entity edit Steve billboard=center brightness=15"));

        assertEquals(List.of("bp", "edit", "rotate", "angle", "axis", "opts"), parsedNodeNames("bp edit rotate 90 x box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "flip", "axis", "opts"), parsedNodeNames("bp edit flip east box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "flip", "opts"), parsedNodeNames("bp edit flip box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "move", "amount", "dir", "opts"), parsedNodeNames("bp edit move 5 north box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "move", "amount", "opts"), parsedNodeNames("bp edit move 5 -s"));
        assertEquals(List.of("bp", "edit", "move", "amount", "opts"), parsedNodeNames("bp edit move 5 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "stack", "count", "dir", "opts"), parsedNodeNames("bp edit stack 3 east box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "stack", "count", "opts"), parsedNodeNames("bp edit stack 3 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "clone", "amount", "dir", "opts"), parsedNodeNames("bp edit clone 2 up box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "clone", "amount", "opts"), parsedNodeNames("bp edit clone 2 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "extrude", "amount", "dir", "opts"), parsedNodeNames("bp edit extrude 2 north box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "extrude", "amount", "opts"), parsedNodeNames("bp edit extrude 2 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "selection", "expand", "amount", "dir"), parsedNodeNames("bp selection expand 5 north"));
        assertEquals(List.of("bp", "selection", "contract", "amount", "dir"), parsedNodeNames("bp selection contract 5 up"));
        assertEquals(List.of("bp", "selection", "shift", "amount", "dir"), parsedNodeNames("bp selection shift 5 me"));
        assertEquals(List.of("bp", "selection", "wand", "mode", "type"), parsedNodeNames("bp selection wand mode chunk"));
        assertEquals(List.of("bp", "clipboard", "flip"), parsedNodeNames("bp clipboard flip"));
        assertEquals(List.of("bp", "clipboard", "flip", "axis"), parsedNodeNames("bp clipboard flip north"));
        assertEquals(List.of("bp", "clipboard", "flip", "axis"), parsedNodeNames("bp clipboard flip x"));
        assertEquals(List.of("bp", "object", "flip", "axis"), parsedNodeNames("bp object flip z"));
        assertEquals(List.of("bp", "near", "replace", "from", "to", "radius", "opts"),
            parsedNodeNames("bp near replace notair() stone 5 at=1,64,2"));
        assertNull(dispatcher.getRoot().getChild("bp").getChild("near").getChild("replacenear"));
        assertEquals(List.of("bp", "edit", "forest", "type", "density", "opts"), parsedNodeNames("bp edit forest oak 0.1 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "snowsmooth", "iterations", "stack", "opts"), parsedNodeNames("bp edit snowsmooth 2 4 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "update", "physics", "opts"), parsedNodeNames("bp edit update physics box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "light", "relight", "opts"), parsedNodeNames("bp edit light relight box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "light", "block", "level", "opts"), parsedNodeNames("bp edit light block 12 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "light", "sky", "level", "opts"), parsedNodeNames("bp edit light sky 15 box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "light", "clear", "opts"), parsedNodeNames("bp edit light clear box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "regenerate", "opts"), parsedNodeNames("bp edit regenerate box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "remap", "from", "to", "opts"), parsedNodeNames("bp edit remap oak spruce box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "remap", "material", "from", "to", "opts"), parsedNodeNames("bp edit remap material oak spruce box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "remap", "form", "from", "to", "opts"), parsedNodeNames("bp edit remap form slab full box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "deform", "expression", "opts"),
            parsedNodeNames("bp edit deform y-=2 raw=true origin=true box=0,64,0..4,68,4"));
        assertEquals(List.of("bp", "edit", "deform", "expression", "opts"),
            parsedNodeNames("bp edit deform \"y+=sin(x/5)*3\" -o mask=stone"));
    }

    @Test
    void removedLegacyPathsAndLegacyDeformFlagsAreRejected() {
        assertCannotExecute("bp mask gtransform none");
        assertCannotExecute("bp mask gtexture none");
        assertCannotExecute("bp tool none");
        assertCannotExecute("bp tool inspect");
        assertCannotExecute("bp tool farwand");
        assertCannotExecute("bp tool replace stone");
        assertCannotExecute("bp tool tree oak");
        assertCannotExecute("bp tool flood stone 5");
        assertCannotExecute("bp tool featureplacer minecraft:oak");
        assertCannotExecute("bp tool structureplacer minecraft:igloo");
        assertCannotExecute("bp tool superpickaxe single");
        assertCannotExecute("bp tool targetoffset 2");
        assertCannotExecute("bp tool brush size 5");
        assertCannotExecute("bp tool brush mask air");
        assertCannotExecute("bp tool brush source stone");
        assertCannotExecute("bp tool brush smask stone");
        assertCannotExecute("bp tool brush transform none");
        assertCannotExecute("bp tool brush scroll size");
        assertCannotExecute("bp tool brush primary sphere stone 5");
        assertCannotExecute("bp tool brush secondary sphere stone 5");
        assertCannotExecute("bp tool brush apply");
        assertCannotExecute("bp tool brush history undo");
        assertCannotExecute("bp tool brush saved");
        assertCannotExecute("bp tool brush erosion 3");
        assertCannotExecute("bp edit erosion");
        assertCannotExecute("bp near erosion 4");
        assertCannotExecute("bp near fixwater 4");
        assertCannotExecute("bp near fixlava 4");
        assertCannotExecute("bp near butcher 10");
        assertCannotExecute("bp near removeabove 4");
        assertCannotExecute("bp near removebelow 4");
        assertCannotExecute("bp selection size");
        assertCannotExecute("bp selection listchunks");
        assertOptionsRejected("bp selection expand vertical", SelCommands.NAMED_DIRS);
        assertCannotExecute("bp selection refine boundingbox");
        assertCannotExecute("bp selection refine hull");
        assertCannotExecute("bp selection cyl 0 64 0 5 10");
        assertCannotExecute("bp selection store foo");
        assertCannotExecute("bp selection regions");
        assertCannotExecute("bp selection delregion foo");
        assertCannotExecute("bp selection clearregions");
        assertCannotExecute("bp history block undo");
        assertCannotExecute("bp history block redo");
        assertCannotExecute("bp history block clear");
        assertCannotExecute("bp history selection undo");
        assertCannotExecute("bp history selection redo");
        assertCannotExecute("bp history selection clear");
        assertCannotExecute("bp selection undo");
        assertCannotExecute("bp selection redo");
        assertCannotExecute("bp history clip");
        assertCannotExecute("bp history clip list");
        assertCannotExecute("bp history clip undo");
        assertCannotExecute("bp history clip redo");
        assertCannotExecute("bp history clip clear");
        assertCannotExecute("bp history clip use 0");
        assertCannotExecute("bp history clipboard undo");
        assertCannotExecute("bp history clipboard redo");
        assertCannotExecute("bp history clipboard clear");
        assertCannotExecute("bp history brush");
        assertCannotExecute("bp history brush undo");
        assertCannotExecute("bp history brush redo");
        assertCannotExecute("bp history brush clear");
        assertCannotExecute("bp history undo brush");
        assertCannotExecute("bp history undo sel");
        assertCannotExecute("bp history redo sel");
        assertCannotExecute("bp clipboard history list");
        assertCannotExecute("bp history branches");
        assertCannotExecute("bp history switch 1");
        assertCannotExecute("bp history clearall");
        assertCannotExecute("bp history snapshot select 2");
        assertCannotExecute("bp object select foo");
        assertCannotExecute("bp system preset enable foo");
        assertCannotExecute("bp history snapshots");
        assertCannotExecute("bp history delsnap foo");
        assertCannotExecute("bp history restore foo");
        assertCannotExecute("bp history snap list");
        assertCannotExecute("bp schematic snapshot");
        assertCannotExecute("bp schematic restore");
        assertCannotExecute("bp clipboard slots");
        assertCannotExecute("bp tool repl stone");
        assertCannotExecute("bp tool deltree");
        assertCannotExecute("bp object archives");
        assertCannotExecute("bp object archiveinfo demo");
        assertCannotExecute("bp object delarchive demo");
        assertCannotExecute("bp system alias remove foo");
        assertCannotExecute("bp system alias listall");
        assertCannotExecute("bp system alias listglobal");
        assertCannotExecute("bp system alias listroot");
        assertCannotExecute("bp system alias unglobal foo");
        assertCannotExecute("bp system alias unroot foo");
        assertCannotExecute("bp system macro unroot foo");
        assertCannotExecute("bp system arguments remove foo");
        assertCannotExecute("bp system arguments global remove foo");
        assertCannotExecute("bp system flag remove f");
        assertCannotExecute("bp system preset remove foo");
        assertCannotExecute("bp world setblocklight 12");
        assertCannotExecute("bp world setskylight 12");
        assertCannotExecute("bp world removelighting");
        assertCannotExecute("bp world chunkinfo");
        assertCannotExecute("bp world pregenerate");
        assertCannotExecute("bp edit relight");
        assertCannotExecute("bp clipboard save demo");
        assertCannotExecute("bp clipboard load demo");
        assertCannotExecute("bp clipboard list");
        assertCannotExecute("bp clipboard delete demo");
        assertCannotExecute("bp clipboard lazycopy");
        assertCannotExecute("bp object archive list");
        assertCannotExecute("bp object recipe repeat 2");
        assertCannotExecute("bp object deselect");
        assertCannotExecute("bp system menu");
        assertCannotExecute("bp system toggleplace");
        assertCannotExecute("bp system fast");
        assertCannotExecute("bp system physics");
        assertCannotExecute("bp system performance");
        assertCannotExecute("bp system limit");
        assertCannotExecute("bp system timeout");
        assertCannotExecute("bp system placement");
        assertCannotExecute("bp system alias list");
        assertCannotExecute("bp system macro list");
        assertCannotExecute("bp system arguments list");
        assertCannotExecute("bp system flag list");
        assertCannotExecute("bp system preset list");
        assertCannotExecute("bp tool brush list");
        assertCannotExecute("bp tool brush save demo");
        assertCannotExecute("bp tool brush load demo");

        Map<String, CommandOptions.Kind> deformDeclared = OptionsArgument.declare(
            "raw", CommandOptions.Kind.BOOLEAN,
            "origin", CommandOptions.Kind.BOOLEAN,
            "mask", CommandOptions.Kind.VALUE,
            "box", CommandOptions.Kind.VALUE);
        assertOptionsRejected("bp edit deform -r y-=2", deformDeclared);
        assertOptionsRejected("bp edit deform y-=2 -r", deformDeclared);

        assertOptionsRejected("bp selection expand 5 sideways", SelCommands.NAMED_DIRS);
        assertCannotExecute("bp clipboard flip sideways");
        assertCannotExecute("bp object flip sideways");
        Map<String, CommandOptions.Kind> moveDeclared = OptionsArgument.declare(
            "moveselection", CommandOptions.Kind.BOOLEAN,
            "skipair", CommandOptions.Kind.BOOLEAN,
            "mask", CommandOptions.Kind.VALUE,
            "box", CommandOptions.Kind.VALUE);
        assertOptionsRejected("bp edit move 5 x", moveDeclared);
        assertOptionsRejected("bp edit move 5 sideways", moveDeclared);
        assertOptionsRejected("bp edit extrude 2 sideways", OptionsArgument.BOX);
        assertOptionsRejected("bp edit flip sideways", OptionsArgument.BOX);
    }

    @Test
    void rootCategoryTypoSuggestsNearestAndSysConfigListsPlayerKeys() {
        assertEquals("edit", ClosestName.of("edti", List.of("selection", "edit", "clipboard", "custom", "system")));
        assertEquals("clipboard", ClosestName.of("clipboad", List.of("selection", "edit", "clipboard", "custom", "system")));
        assertNull(ClosestName.of("zzzzzzzzzz", List.of("selection", "edit", "clipboard", "custom", "system")));
        assertTrue(SysConfig.keys().containsAll(List.of(
            "fast", "limit", "output", "output.alias_expand", "output.coalesce",
            "output.error_hints", "output.progress", "output.result",
            "performance", "performance.lighting", "physics", "placement", "timeout")));
    }

    @Test
    void generateMazeRoutesTypedRoomAndWallAheadOfOptions() {
        assertEquals(List.of("bp", "generate", "maze", "pattern", "width", "depth"),
            parsedNodeNames("bp generate maze stone 25 25"));
        assertEquals(List.of("bp", "generate", "maze", "pattern", "width", "depth", "opts"),
            parsedNodeNames("bp generate maze stone 25 25 shape=circle at=10,64,20"));
        assertEquals(List.of("bp", "generate", "maze", "pattern", "width", "depth", "room"),
            parsedNodeNames("bp generate maze stone 25 25 3"));
        assertEquals(List.of("bp", "generate", "maze", "pattern", "width", "depth", "room", "opts"),
            parsedNodeNames("bp generate maze stone 25 25 3 shape=half dir=east"));
        assertEquals(List.of("bp", "generate", "maze", "pattern", "width", "depth", "room", "thickness"),
            parsedNodeNames("bp generate maze stone 25 25 3 2"));
        assertEquals(List.of("bp", "generate", "maze", "pattern", "width", "depth", "room", "thickness", "opts"),
            parsedNodeNames("bp generate maze stone 25 25 3 2 levels=2 height=4 mask=!air"));
    }
}

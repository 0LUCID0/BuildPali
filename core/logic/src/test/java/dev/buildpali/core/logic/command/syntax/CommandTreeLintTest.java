package dev.buildpali.core.logic.command.syntax;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves each command tree rule catches its own kind of break and leaves a clean tree alone.
 */
class CommandTreeLintTest {

    private static final List<String> CLEAN = Arrays.asList(
        "bp edit set <pattern>",
        "bp shape sphere <pattern> <radius>",
        "bp sel cyl <cx> <cy> <cz> <radius> <height>",
        "bp nav jumpto <x> <y> <z>",
        "bp help <path>");

    @Test
    void cleanTreeHasNoBreaks() {
        Map<String, String> aliases = new HashMap<>();
        aliases.put("set", "bp edit set");
        aliases.put("jumpto", "/bp nav jumpto");
        assertEquals(Collections.<String>emptyList(), CommandTreeLint.check(CLEAN, aliases));
    }

    @Test
    void catchAllCategoryIsABreak() {
        assertEquals(Arrays.asList("catch-all: bp util"),
            CommandTreeLint.check(Arrays.asList("bp util calc <expression>", "bp util perf"), Collections.<String, String>emptyMap()));
    }

    @Test
    void literalFlagsWordsAfterArgumentsAndFreeTextOptionsAreBreaks() {
        List<String> out = CommandTreeLint.check(Arrays.asList(
            "bp clip paste -a -o",
            "bp shape sphere <pattern> <radius> hollow",
            "bp util butcher <radius> <flags>"), Collections.<String, String>emptyMap());
        assertTrue(out.contains("option: bp clip paste -a"), out.toString());
        assertTrue(out.contains("option: bp clip paste -a -o"), out.toString());
        assertTrue(out.contains("option: bp shape sphere <pattern> <radius> hollow"), out.toString());
        assertTrue(out.contains("free-text: bp util butcher <radius> <flags>"), out.toString());
    }

    @Test
    void sameCommandsUnderTwoPathsAreABreakOnlyWhenTheSubtreeIsLarge() {
        List<String> paths = new ArrayList<>();
        for (int i = 0; i < CommandTreeLint.MIRROR_MIN_PATHS; i++) {
            paths.add("bp brush b" + i + " <radius>");
            paths.add("bp tool brush b" + i + " <radius>");
        }
        assertEquals(Arrays.asList("mirror-subtree: bp brush = bp tool brush"), CommandTreeLint.check(paths, Collections.<String, String>emptyMap()));

        List<String> small = CommandTreeLint.check(Arrays.asList("bp sel pos1 <x>", "bp sel pos2 <x>"), Collections.<String, String>emptyMap());
        assertEquals(Collections.<String>emptyList(), small, "two look-alike commands are not a mirrored subtree");
    }

    @Test
    void shortAndFullNameUnderOneParentIsASynonym() {
        List<String> out = CommandTreeLint.check(Arrays.asList(
            "bp shape cyl <pattern>",
            "bp shape cylinder <pattern>",
            "bp edit faces <pattern>",
            "bp edit outline <pattern>",
            "bp edit update",
            "bp edit fixblocks",
            "bp sel cyl <cx>"), Collections.<String, String>emptyMap());
        assertEquals(Arrays.asList(
            "synonym: bp edit fixblocks = update",
            "synonym: bp edit outline = faces",
            "synonym: bp shape cyl = cylinder"), out, "sel cyl alone is not a synonym");
    }

    @Test
    void mirrorCommandsAreBreaks() {
        List<String> out = CommandTreeLint.check(Arrays.asList("bp sys help <args>", "bp sys limit <args>", "bp sys limit <blocks>"), Collections.<String, String>emptyMap());
        assertEquals(Arrays.asList("mirror: bp sys limit <args>", "mirror: bp sys help"), out);
    }

    @Test
    void aliasesMustReachAPath() {
        Map<String, String> aliases = new HashMap<>();
        aliases.put("hsphere", "bp shape hsphere");
        aliases.put("count", "bp sel count");
        aliases.put("sphere", "bp shape sphere");
        aliases.put("wall", "bp edit set {block:block=stone}");
        aliases.put("other", "say hi");
        List<String> out = CommandTreeLint.check(CLEAN, aliases);
        assertEquals(Arrays.asList("alias: count -> bp sel count", "alias: hsphere -> bp shape hsphere"), out);
    }
}

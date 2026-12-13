package dev.buildpali.core.logic.command.syntax;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves each command tree rule catches its own kind of break and leaves a clean tree alone.
 */
class CommandTreeLintTest {

    private static final List<String> CLEAN = Arrays.asList(
        "bp edit set <pattern>",
        "bp generate sphere <pattern> <radius>",
        "bp selection cylinder <radius> <height> <opts>",
        "bp navigate jumpto <x> <y> <z>",
        "bp help <path>");

    @Test
    void cleanTreeHasNoBreaks() {
        Map<String, String> aliases = new HashMap<>();
        aliases.put("set", "bp edit set");
        aliases.put("jumpto", "/bp navigate jumpto");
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
            "bp clipboard paste -a -o",
            "bp generate sphere <pattern> <radius> hollow",
            "bp util butcher <radius> <flags>"), Collections.<String, String>emptyMap());
        assertTrue(out.contains("option: bp clipboard paste -a"), out.toString());
        assertTrue(out.contains("option: bp clipboard paste -a -o"), out.toString());
        assertTrue(out.contains("option: bp generate sphere <pattern> <radius> hollow"), out.toString());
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

        List<String> small = CommandTreeLint.check(Arrays.asList("bp selection pos1 <x>", "bp selection pos2 <x>"), Collections.<String, String>emptyMap());
        assertEquals(Collections.<String>emptyList(), small, "two look-alike commands are not a mirrored subtree");
    }

    @Test
    void shortAndFullNameUnderOneParentIsASynonym() {
        List<String> out = CommandTreeLint.check(Arrays.asList(
            "bp generate cyl <pattern>",
            "bp generate cylinder <pattern>",
            "bp edit faces <pattern>",
            "bp edit outline <pattern>",
            "bp edit update",
            "bp edit fixblocks",
            "bp mask transform <steps>",
            "bp mask gtransform <steps>",
            "bp mask texture <blocks>",
            "bp mask gtexture <blocks>",
            "bp tool brush source <mask>",
            "bp tool brush smask <mask>",
            "bp history branch",
            "bp history branches",
            "bp selection cyl <cx>"), Collections.<String, String>emptyMap());
        List<String> synonymBreaks = out.stream()
            .filter(s -> s.startsWith("synonym: "))
            .collect(Collectors.toList());
        assertEquals(Arrays.asList(
            "synonym: bp edit fixblocks = update",
            "synonym: bp edit outline = faces",
            "synonym: bp generate cyl = cylinder",
            "synonym: bp history branch = branches",
            "synonym: bp mask gtexture = texture",
            "synonym: bp mask gtransform = transform",
            "synonym: bp tool brush smask = source"), synonymBreaks, "selection cyl alone is not a synonym");
    }

    @Test
    void nonLowercaseAlnumLiteralsAreBreaks() {
        List<String> out = CommandTreeLint.check(Arrays.asList(
            "bp ai analyzeTree",
            "bp ai module run-until <id> <goal>",
            "bp foo bar_baz",
            "bp selection pos1 <x> <y> <z>",
            "bp ai analyzetree",
            "bp ai module rununtil <id> <goal>"), Collections.<String, String>emptyMap());
        assertEquals(Arrays.asList(
            "naming: bp ai analyzeTree",
            "naming: bp ai module run-until",
            "naming: bp foo bar_baz"), out);
    }

    @Test
    void retiredLiteralsAreBreaks() {
        List<String> out = CommandTreeLint.check(Arrays.asList(
            "bp object delarchive <name>",
            "bp system alias unglobal <name>",
            "bp tool deltree",
            "bp clipboard slots",
            "bp mask gtransform <steps>"), Collections.<String, String>emptyMap());
        assertEquals(Arrays.asList(
            "retired: bp clipboard slots",
            "retired: bp mask gtransform",
            "retired: bp object delarchive",
            "retired: bp system alias unglobal",
            "retired: bp tool deltree"), out);
    }

    @Test
    void mirrorCommandsAreBreaks() {
        List<String> out = CommandTreeLint.check(Arrays.asList("bp system help <args>", "bp system limit <args>", "bp system limit <blocks>"), Collections.<String, String>emptyMap());
        assertEquals(Arrays.asList("mirror: bp system limit <args>", "mirror: bp system help"), out);
    }

    @Test
    void aliasesMustReachAPath() {
        Map<String, String> aliases = new HashMap<>();
        aliases.put("hsphere", "bp generate hsphere");
        aliases.put("count", "bp selection count");
        aliases.put("sphere", "bp generate sphere");
        aliases.put("wall", "bp edit set {block:block=stone}");
        aliases.put("other", "say hi");
        List<String> out = CommandTreeLint.check(CLEAN, aliases);
        assertEquals(Arrays.asList("alias: count -> bp selection count", "alias: hsphere -> bp generate hsphere"), out);
    }
}

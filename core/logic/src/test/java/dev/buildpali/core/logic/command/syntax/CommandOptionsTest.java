package dev.buildpali.core.logic.command.syntax;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves options read the same in any order or bundle, flags mean one thing everywhere, and player flags cannot take
 * a built-in letter.
 */
class CommandOptionsTest {

    private static Map<String, CommandOptions.Kind> clip() {
        Map<String, CommandOptions.Kind> d = new LinkedHashMap<>();
        d.put("entities", CommandOptions.Kind.BOOLEAN);
        d.put("biomes", CommandOptions.Kind.BOOLEAN);
        return d;
    }

    private static Map<String, CommandOptions.Kind> maze() {
        Map<String, CommandOptions.Kind> d = new LinkedHashMap<>();
        d.put("algo", CommandOptions.Kind.VALUE);
        d.put("shape", CommandOptions.Kind.VALUE);
        d.put("entrances", CommandOptions.Kind.VALUE);
        d.put("hollow", CommandOptions.Kind.BOOLEAN);
        return d;
    }

    private static String read(String text, Map<String, CommandOptions.Kind> d) throws OptionException {
        return CommandOptions.parse(text, d, new FlagDictionary(), null).canonical();
    }

    @Test
    void bundleAndOrderDoNotMatter() throws OptionException {
        String expected = "entities=true biomes=true";
        assertEquals(expected, read("-eb", clip()));
        assertEquals(expected, read("-be", clip()));
        assertEquals(expected, read("-e -b", clip()));
        assertEquals(expected, read("biomes=true -e", clip()));
    }

    @Test
    void flagIsShortForItsFullForm() throws OptionException {
        CommandOptions o = CommandOptions.parse("-e", clip(), new FlagDictionary(), null);
        assertTrue(o.flag("entities"));
        assertFalse(o.flag("biomes"));
        assertEquals(read("entities=true", clip()), read("-e", clip()));
    }

    @Test
    void valueOptionsKeepTheirText() throws OptionException {
        CommandOptions o = CommandOptions.parse("entrances=n,s algo=prim", maze(), new FlagDictionary(), null);
        assertEquals("prim", o.value("algo", "dfs"));
        assertEquals("n,s", o.value("entrances", ""));
        assertEquals("rect", o.value("shape", "rect"));
        assertEquals("algo=prim entrances=n,s", o.canonical(), "declaration order");
    }

    @Test
    void wrongWordsAreRefusedWithTheWordAtFault() {
        assertEquals("unknown_name", assertThrows(OptionException.class, () -> read("seed=4", maze())).key());
        OptionException flag = assertThrows(OptionException.class, () -> read("-e", maze()));
        assertEquals("unknown_name", flag.key());
        assertEquals("-e (entities)", flag.word(), "a flag the command has no option for names both");
        assertEquals("unknown_flag", assertThrows(OptionException.class, () -> read("-z", maze())).key());
        assertEquals("not_an_option", assertThrows(OptionException.class, () -> read("hollow", maze())).key());
        assertEquals("not_boolean", assertThrows(OptionException.class, () -> read("hollow=yes", maze())).key());
        assertEquals("twice", assertThrows(OptionException.class, () -> read("algo=prim algo=dfs", maze())).key());
    }

    @Test
    void emptyTextIsNoOptions() throws OptionException {
        assertEquals("", read("", maze()));
        assertEquals("", read(null, maze()));
    }

    @Test
    void playerFlagsExpandLikeBuiltInOnes() throws OptionException {
        FlagDictionary flags = new FlagDictionary();
        flags.define("p1", 'm', "algo=prim shape=circle");
        CommandOptions o = CommandOptions.parse("-mh", maze(), flags, "p1");
        assertEquals("algo=prim shape=circle hollow=true", o.canonical());
        assertEquals("unknown_flag", assertThrows(OptionException.class,
            () -> CommandOptions.parse("-m", maze(), flags, "p2")).key(), "another player's flag does not apply");
    }

    @Test
    void playerFlagsCannotTakeABuiltInLetterOrBeEmpty() {
        FlagDictionary flags = new FlagDictionary();
        assertEquals("built_in", assertThrows(OptionException.class, () -> flags.define("p1", 'h', "algo=prim")).key());
        assertEquals("bad_letter", assertThrows(OptionException.class, () -> flags.define("p1", 'M', "algo=prim")).key());
        assertEquals("not_an_option", assertThrows(OptionException.class, () -> flags.define("p1", 'm', "prim")).key());
        assertEquals("not_an_option", assertThrows(OptionException.class, () -> flags.define("p1", 'm', " ")).key());
    }

    @Test
    void removedPlayerFlagNoLongerApplies() throws OptionException {
        FlagDictionary flags = new FlagDictionary();
        flags.define("p1", 'm', "algo=prim");
        assertTrue(flags.remove("p1", 'm'));
        assertFalse(flags.remove("p1", 'm'));
        assertEquals("unknown_flag", assertThrows(OptionException.class,
            () -> CommandOptions.parse("-m", maze(), flags, "p1")).key());
    }

    @Test
    void maskOptionKeepsSpacesInsideBrackets() throws OptionException {
        Map<String, CommandOptions.Kind> d = new LinkedHashMap<>();
        d.put("hollow", CommandOptions.Kind.BOOLEAN);
        d.put("mask", CommandOptions.Kind.VALUE);

        CommandOptions o1 = CommandOptions.parse("mask=touching(stone, 1..3) hollow=true", d, new FlagDictionary(), null);
        assertEquals("touching(stone, 1..3)", o1.value("mask", null));
        assertTrue(o1.flag("hollow"));

        CommandOptions o2 = CommandOptions.parse("mask=(stone | dirt) -h", d, new FlagDictionary(), null);
        assertEquals("(stone | dirt)", o2.value("mask", null));
        assertTrue(o2.flag("hollow"));
    }

    @Test
    void pasteFlagsOriginAndMoveSelectionExpandCleanly() throws OptionException {
        Map<String, CommandOptions.Kind> paste = new LinkedHashMap<>();
        paste.put("skipair", CommandOptions.Kind.BOOLEAN);
        paste.put("origin", CommandOptions.Kind.BOOLEAN);
        paste.put("moveselection", CommandOptions.Kind.BOOLEAN);

        CommandOptions opts = CommandOptions.parse("-os -a", paste, new FlagDictionary(), null);
        assertTrue(opts.flag("origin"));
        assertTrue(opts.flag("moveselection"));
        assertTrue(opts.flag("skipair"));
        assertEquals("skipair=true origin=true moveselection=true", opts.canonical());
    }

    @Test
    void lastWordStartAndSpecifiedNamesRespectParenthesesAndFlags() {
        assertEquals(0, CommandOptions.lastWordStart(""));
        assertEquals(0, CommandOptions.lastWordStart("mask=touching(stone, 1..3)"));
        assertEquals(27, CommandOptions.lastWordStart("mask=touching(stone, 1..3) ho"));
        assertEquals(12, CommandOptions.lastWordStart("hollow=true "));

        FlagDictionary flags = new FlagDictionary();
        Set<String> fromFlagAndPair = CommandOptions.specifiedNames("-h mask=touching(stone, 1..3) bo", flags, null);
        assertEquals(new LinkedHashSet<>(Arrays.asList("hollow", "mask")), fromFlagAndPair);

        Set<String> fromBundle = CommandOptions.specifiedNames("-eb", flags, null);
        assertEquals(new LinkedHashSet<>(Arrays.asList("entities", "biomes")), fromBundle);
    }
}

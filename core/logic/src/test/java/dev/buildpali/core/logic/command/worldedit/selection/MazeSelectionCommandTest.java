package dev.buildpali.core.logic.command.worldedit.selection;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** The maze command line: options in any order, block places with negative coordinates, the aim point last. */
class MazeSelectionCommandTest {

    private static final Pattern P = Pattern.compile(new MazeSelectionCommand().getPatternString());

    @Test
    void optionsInAnyOrderWithBlockPlacesAndAnAimPoint() {
        Matcher m = P.matcher("maze oak_leaves[persistent=true] 2 1 -e -12/-40,in -s quarter -a kruskal 10 64 -7");
        assertTrue(m.matches());
        Map<Character, String> o = MazeSelectionCommand.options(m.group(4));
        assertEquals("-12/-40,in", o.get('e'));
        assertEquals("quarter", o.get('s'));
        assertEquals("kruskal", o.get('a'));
        assertEquals("10", m.group(5));
        assertEquals("-7", m.group(7));

        Matcher plain = P.matcher("maze stone 3 1 -a dfs");
        assertTrue(plain.matches());
        assertNull(MazeSelectionCommand.options(plain.group(4)).get('e'));
        assertNull(plain.group(5), "no aim point");
    }

    @Test
    void refusesWhatIsNotAnOption() {
        assertFalse(P.matcher("maze stone 3 1 -x foo").matches(), "an unknown flag");
        assertFalse(P.matcher("maze stone 3 1 -e").matches(), "a flag without its value");
        assertFalse(P.matcher("maze stone 3 1 -e n;s").matches(), "a character no place uses");
    }
}

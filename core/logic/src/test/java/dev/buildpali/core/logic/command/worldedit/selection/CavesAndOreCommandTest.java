package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.shape.PyramidShapeCommand;
import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that edit caves carves more as its density rises and repeats with a seed, and what ore and pyramid lines accept.
 */
class CavesAndOreCommandTest {

    private static int carved(long seed, double density) {
        int n = 0;
        for (int x = 0; x < 40; x++) {
            for (int y = 0; y < 30; y++) {
                for (int z = 0; z < 40; z++) {
                    if (CavesSelectionCommand.carves(x, y, z, seed, density)) n++;
                }
            }
        }
        return n;
    }

    @Test
    void higherDensityCarvesMore() {
        int low = carved(7L, 0.2), mid = carved(7L, 0.5), high = carved(7L, 1.0);
        assertTrue(low < mid && mid < high, "carved " + low + " < " + mid + " < " + high);
        assertTrue(high > 0, "density 1.0 must carve something (it carved nothing before)");
    }

    @Test
    void sameSeedSameCaves() {
        assertEquals(carved(1234L, 0.5), carved(1234L, 0.5));
        assertNotEquals(carved(1234L, 0.5), carved(99L, 0.5));
    }

    @Test
    void cavesLineTakesDensityAndSeed() {
        Pattern p = Pattern.compile(new CavesSelectionCommand().getPatternString());
        Matcher m = p.matcher("caves 0.40 -42");
        assertTrue(m.matches());
        assertEquals("0.40", m.group(1));
        assertEquals("-42", m.group(2));
        assertTrue(p.matcher("caves").matches());
        assertTrue(p.matcher("caves 0.5").matches());
    }

    @Test
    void oreLineTakesAPattern() {
        Pattern p = Pattern.compile(new OreSelectionCommand().getPatternString());
        Matcher m = p.matcher("ore weight(3,coal_ore)|iron_ore 4 8");
        assertTrue(m.matches());
        assertEquals("weight(3,coal_ore)|iron_ore", m.group(1));
        assertTrue(p.matcher("ore coal_ore 4").matches());
    }

    @Test
    void pyramidLineTakesHeight() {
        Pattern p = Pattern.compile(new PyramidShapeCommand().getPatternString());
        Matcher m = p.matcher("shape pyramid stone 9 1 64 1 h height=4".replace("shape ", ""));
        assertTrue(m.matches());
        assertEquals("h", m.group(6));
        assertEquals("4", m.group(7));
        Matcher plain = p.matcher("pyramid stone 9");
        assertTrue(plain.matches());
        assertNull(plain.group(7));
    }
}

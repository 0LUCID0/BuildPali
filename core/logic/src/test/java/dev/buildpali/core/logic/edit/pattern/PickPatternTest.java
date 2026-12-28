package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Proves pick() chooses one entry by weight for a whole edit, repeats it for the same seed, and prints what it parses. */
class PickPatternTest {

    private static Pattern parse(String text) {
        return PatternParser.parse(text, SimpleBlock::of);
    }

    private static String at(Pattern p, long seed, int x, int y, int z) {
        return p.apply(SessionPatternContext.of(null, null, seed), BlockPos3i.of(x, y, z), SimpleBlock.of("minecraft:air")).getId();
    }

    @Test
    void everyCellOfAnEditGetsTheSameEntry() {
        Pattern p = parse("pick(minecraft:stone,minecraft:dirt,minecraft:sand)");
        Map<String, Integer> seen = new HashMap<>();
        for (long seed = 0; seed < 200; seed++) {
            String first = at(p, seed, 0, 0, 0);
            for (int i = 1; i < 20; i++) assertEquals(first, at(p, seed, i * 7, i, -i), "seed " + seed);
            seen.merge(first, 1, Integer::sum);
        }
        assertEquals(3, seen.size(), "another edit may pick another: " + seen);
    }

    @Test
    void weightsDecideHowOften() {
        Pattern p = parse("pick(weight(9,minecraft:stone),minecraft:dirt)");
        int stone = 0;
        for (long seed = 0; seed < 4000; seed++) if (at(p, seed, 0, 0, 0).equals("minecraft:stone")) stone++;
        assertTrue(stone > 3400 && stone < 3800, "about 90%: " + stone);
    }

    @Test
    void aListInsideStaysAListAndTheTextReadsBack() {
        Pattern p = parse("pick(weight(3,(minecraft:stone,minecraft:dirt)),minecraft:sand)");
        Pattern again = parse(p.toString());
        assertEquals(p.toString(), again.toString());
        for (long seed = 0; seed < 50; seed++) {
            for (int x = 0; x < 10; x++) assertEquals(at(p, seed, x, 0, 0), at(again, seed, x, 0, 0));
        }
        assertThrows(IllegalArgumentException.class, () -> parse("pick()"));
    }
}

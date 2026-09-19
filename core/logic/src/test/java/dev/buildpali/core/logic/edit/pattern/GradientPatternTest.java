package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #gradient: equal bands of its list across the selection box, an axis range or out from the centre. */
class GradientPatternTest {

    private static final String PLAYER = "11111111-2222-3333-4444-555555555555";
    private static final PatternParser.BlockResolver RESOLVER =
        name -> new SimpleBlock(name.contains(":") ? name : "minecraft:" + name);

    private final PatternContext ctx = SessionPatternContext.of(null, PLAYER);

    @AfterEach
    void unbind() {
        PlayerEditState.bindSelection(PLAYER, null, null);
    }

    private static Pattern parse(String s) {
        return PatternParser.parse(s, RESOLVER);
    }

    private String at(Pattern p, int x, int y, int z) {
        Block b = p.apply(ctx, BlockPos3i.of(x, y, z), null);
        return b == null ? null : b.getId().replace("minecraft:", "");
    }

    private static void box(int x1, int y1, int z1, int x2, int y2, int z2) {
        PlayerEditState.bindSelection(PLAYER, BlockPos3i.of(x1, y1, z1), BlockPos3i.of(x2, y2, z2));
    }

    @Test
    void bandsRunUpTheSelection() {
        box(0, 0, 0, 4, 8, 4);
        Pattern p = parse("#gradient[y][stone,dirt,grass_block]");
        assertEquals("stone", at(p, 2, 0, 2));
        assertEquals("stone", at(p, 2, 2, 2));
        assertEquals("dirt", at(p, 2, 4, 2));
        assertEquals("grass_block", at(p, 2, 6, 2));
        assertEquals("grass_block", at(p, 2, 8, 2), "the top belongs to the last entry");
        assertEquals("grass_block", at(p, 2, 30, 2), "past the box: clamped to the end");
    }

    @Test
    void aMinusRunsTheOtherWay() {
        box(0, 0, 0, 10, 0, 0);
        Pattern p = parse("#gradient[-x][stone,dirt]");
        assertEquals("dirt", at(p, 0, 0, 0));
        assertEquals("stone", at(p, 10, 0, 0));
    }

    @Test
    void radialRunsFromTheCentreToTheCorners() {
        box(-4, -4, -4, 4, 4, 4);
        Pattern p = parse("#gradient[radial][stone,dirt]");
        assertEquals("stone", at(p, 0, 0, 0));
        assertEquals("dirt", at(p, 4, 4, 4));
        assertEquals("dirt", at(p, -4, 4, -4));
    }

    @Test
    void aRangeWorksWithoutASelection() {
        Pattern p = parse("#gradient[y][stone,dirt][60][70]");
        assertEquals("stone", at(p, 0, 60, 0));
        assertEquals("dirt", at(p, 0, 70, 0));
        assertEquals("stone", at(p, 0, 10, 0), "below the range: the first entry");
    }

    @Test
    void withNeitherItKeepsTheBlock() {
        assertNull(at(parse("#gradient[y][stone,dirt]"), 0, 64, 0));
        assertNull(at(parse("#gradient[radial][stone,dirt]"), 0, 64, 0));
    }

    @Test
    void ditherBlendsTheEdgesAndIsTheSameEveryTime() {
        box(0, 0, 0, 63, 99, 63);
        Pattern p = parse("#gradient[y][stone,dirt][dither]");
        // at the middle both entries show up; a quarter of the way in, only the first
        Set<String> middle = new HashSet<>(), low = new HashSet<>();
        for (int x = 0; x < 64; x++) {
            for (int z = 0; z < 64; z++) {
                middle.add(at(p, x, 50, z));
                low.add(at(p, x, 10, z));
                assertEquals(at(p, x, 50, z), at(p, x, 50, z), "the same block always gets the same answer");
            }
        }
        assertEquals(new HashSet<>(Arrays.asList("stone", "dirt")), middle);
        assertEquals(new HashSet<>(Arrays.asList("stone")), low);
    }

    @Test
    void entriesCanBePatterns() {
        box(0, 0, 0, 0, 9, 0);
        Pattern p = parse("#gradient[y][#linear[stone,cobblestone],dirt]");
        assertTrue(new HashSet<>(Arrays.asList("stone", "cobblestone")).contains(at(p, 0, 0, 0)));
        assertEquals("dirt", at(p, 0, 9, 0));
    }

    @Test
    void badInputIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> parse("#gradient[w][stone,dirt]"));
        assertThrows(IllegalArgumentException.class, () -> parse("#gradient[y][stone,dirt][5]"));
        assertThrows(IllegalArgumentException.class, () -> parse("#gradient[y]"));
    }
}

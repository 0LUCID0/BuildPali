package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.msg.InputException;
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

    @Test
    void alongAPathOnlyWhereThereIsOne() {
        PatternParser.PathResolver path = new PatternParser.PathResolver() {
            @Override public Block resolve(String name) { return RESOLVER.resolve(name); }
            @Override public double along(BlockPos3i pos) { return pos.getZ() == 0 ? pos.getX() / 10.0 : Double.NaN; }
        };
        Pattern p = PatternParser.parse("gradient(path,stone,dirt)", path);
        assertEquals("stone", at(p, 2, 0, 0));
        assertEquals("dirt", at(p, 8, 0, 0));
        assertNull(at(p, 8, 0, 5), "off the path");
        assertEquals("dirt", at(PatternParser.parse("gradient(-path,stone,dirt)", path), 2, 0, 0));
        assertEquals("gradient(path,", p.toString().substring(0, 14));
        InputException e = assertThrows(InputException.class, () -> parse("gradient(path,stone,dirt)"));
        assertEquals("msg.parse.pattern.gradient_path_only", e.getKey());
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
        Pattern p = parse("gradient(y,stone,dirt,grass_block)");
        assertEquals("stone", at(p, 2, 0, 2));
        assertEquals("stone", at(p, 2, 2, 2));
        assertEquals("dirt", at(p, 2, 4, 2));
        assertEquals("grass_block", at(p, 2, 6, 2));
        assertEquals("grass_block", at(p, 2, 8, 2), "the top belongs to the last entry");
        assertEquals("grass_block", at(p, 2, 30, 2), "past the box: clamped to the end");
        assertEquals("gradient(y,minecraft:stone,minecraft:dirt,minecraft:grass_block)", p.toString());
    }

    @Test
    void aMinusRunsTheOtherWay() {
        box(0, 0, 0, 10, 0, 0);
        Pattern p = parse("gradient(-x,stone,dirt)");
        assertEquals("dirt", at(p, 0, 0, 0));
        assertEquals("stone", at(p, 10, 0, 0));
    }

    @Test
    void radialRunsFromTheCentreToTheCorners() {
        box(-4, -4, -4, 4, 4, 4);
        Pattern p = parse("gradient(radial,stone,dirt)");
        assertEquals("stone", at(p, 0, 0, 0));
        assertEquals("dirt", at(p, 4, 4, 4));
        assertEquals("dirt", at(p, -4, 4, -4));
    }

    @Test
    void aRangeWorksWithoutASelection() {
        Pattern p = parse("gradient(y,stone,dirt,from=60,to=70)");
        assertEquals("stone", at(p, 0, 60, 0));
        assertEquals("dirt", at(p, 0, 70, 0));
        assertEquals("stone", at(p, 0, 10, 0), "below the range: the first entry");
    }

    @Test
    void withNeitherItKeepsTheBlock() {
        assertNull(at(parse("gradient(y,stone,dirt)"), 0, 64, 0));
        assertNull(at(parse("gradient(radial,stone,dirt)"), 0, 64, 0));
    }

    @Test
    void ditherMixesTheEdgesOverTheBlend() {
        box(0, 0, 0, 63, 99, 63);
        for (String type : new String[]{"blue", "bayer"}) {
            Pattern p = parse("gradient(y,stone,dirt,dither=" + type + ")");
            // at the middle both entries show up; a tenth of the way in, only the first
            Set<String> middle = new HashSet<>(), low = new HashSet<>();
            for (int x = 0; x < 64; x++) {
                for (int z = 0; z < 64; z++) {
                    middle.add(at(p, x, 50, z));
                    low.add(at(p, x, 10, z));
                }
            }
            assertEquals(new HashSet<>(Arrays.asList("stone", "dirt")), middle, type);
            assertEquals(new HashSet<>(Arrays.asList("stone")), low, type);
        }
        String[][] written = {{"dither=blue", ",dither=blue"}, {"dither=BAYER,blend=0.3", ",dither=bayer,blend=0.3"},
            {"blend=percent(30)", ",dither=blue,blend=0.3"}, {"dither=none", ""}};
        for (String[] w : written) {
            assertEquals("gradient(y,minecraft:stone,minecraft:dirt" + w[1] + ")", parse("gradient(y,stone,dirt," + w[0] + ")").toString());
        }
        for (String bad : new String[]{"dither=true", "dither=0.3", "dither=white", "blend=0", "blend=1.5", "blend=-0.1"}) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> parse("gradient(y,stone,dirt," + bad + ")"), bad);
            assertTrue(e.getMessage().contains("dither=none|blue|bayer"), "it says what to write: " + e.getMessage());
        }
    }

    @Test
    void entriesCanBePatterns() {
        box(0, 0, 0, 0, 9, 0);
        Pattern p = parse("gradient(y,linear(stone,cobblestone),dirt)");
        assertTrue(new HashSet<>(Arrays.asList("stone", "cobblestone")).contains(at(p, 0, 0, 0)));
        assertEquals("dirt", at(p, 0, 9, 0));
    }

    @Test
    void badInputIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> parse("gradient(w,stone,dirt)"));
        assertThrows(IllegalArgumentException.class, () -> parse("gradient(y,stone,dirt,from=5)"));
        assertThrows(IllegalArgumentException.class, () -> parse("gradient(y)"));
        assertThrows(IllegalArgumentException.class, () -> parse("gradient(line(0,0,0),stone,dirt)"));
        assertThrows(IllegalArgumentException.class, () -> parse("gradient(line(0,0,9,0,0),stone,dirt)"));
        assertThrows(IllegalArgumentException.class, () -> parse("gradient(sphere(0,0,0,a,0,0),stone,dirt)"));
        assertThrows(IllegalArgumentException.class, () -> parse("gradient(y,stone,dirt,unknown=1)"));
        assertEquals("msg.parse.pattern.worldedit_form",
            assertThrows(dev.buildpali.api.msg.InputException.class, () -> parse("#gradient[y][stone,dirt]")).getKey());
    }

    @Test
    void aLineRunsBetweenItsPointsWithoutASelection() {
        // no selection bound: the points alone measure it
        Pattern p = parse("gradient(line(0,0,0,9,0,0),stone,dirt,grass_block)");
        assertEquals("stone", at(p, 0, 0, 0));
        assertEquals("stone", at(p, 2, 5, -7), "the same across every plane square to the line");
        assertEquals("dirt", at(p, 4, 0, 0));
        assertEquals("grass_block", at(p, 9, 0, 0));
        assertEquals("grass_block", at(p, 20, 0, 0), "past the end: the end entry");
        assertEquals("stone", at(p, -5, 0, 0), "before the start: the first entry");
    }

    @Test
    void aSlantedLineMeasuresAlongItself() {
        // from (0,0,0) to (6,6,0): a point's place is its projection on that direction
        Pattern p = parse("gradient(line(0,0,0,6,6,0),stone,dirt)");
        assertEquals("stone", at(p, 2, 0, 0), "projection 1/6 of the way");
        assertEquals("dirt", at(p, 6, 2, 0), "projection 2/3 of the way");
        assertEquals("stone", at(p, 0, 5, 0), "projection 5/12 of the way: still the first half");
    }

    @Test
    void aSphereRunsOutFromItsCentre() {
        Pattern p = parse("gradient(sphere(10,64,10,10,64,18),stone,dirt)");
        assertEquals("stone", at(p, 10, 64, 10));
        assertEquals("stone", at(p, 13, 64, 10), "3 of 8 out, any direction");
        assertEquals("stone", at(p, 10, 67, 10));
        assertEquals("dirt", at(p, 10, 64, 4), "6 of 8 out");
        assertEquals("dirt", at(p, 30, 64, 10), "past the radius: the end entry");
    }

    @Test
    void cutLeavesWhatIsPastTheEnds() {
        Pattern p = parse("gradient(line(0,0,0,9,0,0),stone,dirt,cut=true)");
        assertEquals("stone", at(p, 0, 0, 0));
        assertEquals("dirt", at(p, 9, 0, 0));
        assertNull(at(p, 10, 0, 0), "past the end: kept");
        assertNull(at(p, -1, 0, 0), "before the start: kept");
        assertNull(at(parse("gradient(sphere(0,0,0,4,0,0),stone,cut=true)"), 5, 0, 0));
    }

    @Test
    void smoothWidensTheEndBands() {
        // three entries over 0..12: linear bands 0-4, 4-8, 8-12; smooth eases, so the ends grow
        Pattern linear = parse("gradient(line(0,0,0,12,0,0),stone,dirt,grass_block)");
        Pattern smooth = parse("gradient(line(0,0,0,12,0,0),stone,dirt,grass_block,curve=smooth)");
        assertEquals("dirt", at(linear, 4, 0, 0));
        assertEquals("stone", at(smooth, 4, 0, 0), "at 1/3 the smooth curve is still 0.26: the first entry");
        assertEquals("dirt", at(smooth, 6, 0, 0), "the middle stays the middle");
        assertEquals("grass_block", at(smooth, 12, 0, 0));
        // flags in any order, with dither
        Pattern all = parse("gradient(line(0,0,0,12,0,0),stone,dirt,cut=true,curve=smooth,dither=blue)");
        assertNull(at(all, 13, 0, 0));
        assertEquals("gradient(line(0,0,0,12,0,0),stone,dirt,cut=true,curve=smooth,dither=blue)",
            WorldEditPatterns.convert("#gradient[line:0,0,0:12,0,0][stone,dirt][cut][smooth][dither]"));
    }

    @Test
    void inAndOutEaseOneEnd() {
        // three entries over 0..12; linear bands 0-4, 4-8, 8-12
        Pattern in = parse("gradient(line(0,0,0,12,0,0),stone,dirt,grass_block,curve=in)");
        Pattern out = parse("gradient(line(0,0,0,12,0,0),stone,dirt,grass_block,curve=out)");
        // in: t^2 - the first entry runs to t = sqrt(1/3) = 0.58 (x 6.9), the last starts at sqrt(2/3) = 0.82 (x 9.8)
        assertEquals("stone", at(in, 6, 0, 0));
        assertEquals("dirt", at(in, 9, 0, 0));
        assertEquals("grass_block", at(in, 10, 0, 0));
        // out mirrors it: the last entry from x 5.1, the first only to x 2.2
        assertEquals("stone", at(out, 2, 0, 0));
        assertEquals("dirt", at(out, 3, 0, 0));
        assertEquals("grass_block", at(out, 6, 0, 0));
        // the inverses meet the curves
        for (GradientPattern.Curve c : GradientPattern.Curve.values()) {
            for (double u = 0; u <= 1.0001; u += 0.125) assertEquals(u, c.apply(c.inverse(u)), 1e-6, c.name());
        }
    }
}

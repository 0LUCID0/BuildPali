package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What masks give together, on the ground of {@link MaskCellsTest}: the signs as set arithmetic, one function inside
 * another, WorldEdit's spellings next to ours, and one parsed mask used by many threads or bound again.
 */
class MaskCombinationTest {

    private static final String[] SOME = {"stone", "surface()", "wall()", "region()", "y(2..4)", "above(stone)",
        "touching(water)", "near(ores(),2)", "biome(desert)", "brightness(0..4)", "chance(0.5)"};

    private final MaskCellsTest ground = new MaskCellsTest();

    @BeforeEach
    void theGameKnowsTheBlocks() {
        ground.theGameKnowsTheBlocks();
    }

    @AfterEach
    void asBefore() {
        ground.asBefore();
    }

    private static String cells(String mask) {
        return MaskCellsTest.cells(mask, new MaskCellsTest.Ground());
    }

    private static String join(String a, String b, BinaryOperator<Boolean> sign) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < a.length(); i++) {
            out.append(a.charAt(i) == '\n' ? '\n' : sign.apply(a.charAt(i) == '#', b.charAt(i) == '#') ? '#' : '.');
        }
        return out.toString();
    }

    private static String and(String a, String b) { return join(a, b, (x, y) -> x && y); }
    private static String or(String a, String b) { return join(a, b, (x, y) -> x || y); }
    private static String xor(String a, String b) { return join(a, b, (x, y) -> x ^ y); }
    private static String not(String a) { return join(a, a, (x, y) -> !x); }

    @Test
    void signsAreSetArithmetic() {
        for (String a : SOME) {
            String inA = cells(a);
            assertEquals(not(inA), cells("!" + a));
            assertEquals(inA, cells("!!" + a));
            for (String b : SOME) {
                String inB = cells(b);
                assertEquals(and(inA, inB), cells(a + "&" + b), a + " & " + b);
                assertEquals(or(inA, inB), cells(a + "|" + b), a + " | " + b);
                assertEquals(xor(inA, inB), cells(a + "^" + b), a + " ^ " + b);
                assertEquals(not(or(inA, inB)), cells("!(" + a + "|" + b + ")"), "not either: " + a + ", " + b);
            }
        }
    }

    /** The help's order: ! first, then &, then ^, then |; brackets before all of them. */
    @Test
    void signsBindInTheOrderTheHelpGives() {
        String s = cells("surface()"), r = cells("region()"), b = cells("biome(desert)");
        assertEquals(or(s, and(r, b)), cells("surface()|region()&biome(desert)"));
        assertEquals(or(and(s, r), b), cells("surface()&region()|biome(desert)"));
        assertEquals(xor(s, and(r, b)), cells("surface()^region()&biome(desert)"));
        assertEquals(or(s, xor(r, b)), cells("surface()|region()^biome(desert)"));
        assertEquals(and(not(s), r), cells("!surface()&region()"));
        assertEquals(and(or(s, r), b), cells("(surface()|region())&biome(desert)"));
    }

    @Test
    void everyBlockIsEitherOnTheSurfaceOrUnderground() {
        assertEquals(cells("existing()"), cells("surface()|underground()"));
        assertFalse(cells("surface()&underground()").contains("#"));
        assertEquals(cells("wall()"), cells("wall()&surface()"), "an open side makes it surface");
        assertEquals(not(cells("existing()")), cells("air()"));
    }

    @Test
    void aFunctionInsideAnotherReadsItsOwnCell() {
        assertEquals(cells("offset(0,-2,0,stone)"), cells("above(above(stone))"));
        assertEquals(cells("stone"), cells("above(below(stone))"), "down and up again");
        assertEquals(cells("beside(stone)|above(stone)|below(stone)"), cells("touching(stone)"));
        assertEquals(cells("touching(stone)|stone"), cells("near(stone,1)"));
        assertEquals(not(cells("above(stone)")), cells("above(!stone)"));
        assertEquals(cells("offset(1,0,0,surface())"), cells("offset(1,0,0,(surface()&existing()))"));
    }

    @Test
    void worldEditSpellingsTakeTheSameCells() {
        String[][] same = {
            {"#existing", "existing()"}, {"#solid", "solid()"}, {"#fullcube", "fullcube()"}, {"#air", "air()"},
            {"#surface", "surface()"}, {"#exposed", "surface()"}, {"#wall", "wall()"}, {"#underground", "underground()"},
            {"#region", "region()"}, {"#sel", "region()"}, {"#natural", "natural()"}, {"#ores", "ores()"},
            {"#wood", "logs()"}, {"#leaves", "leaves()"}, {"#liquid", "liquid()"}, {"#hotbar", "hotbar()"},
            {"#xaxis", "axis(x)"}, {"#yaxis", "axis(y)"}, {"#zaxis", "axis(z)"},
            {">stone", "above(stone)"}, {"<stone", "below(stone)"}, {"!stone", "!stone"}, {"stone,dirt", "stone|dirt"},
            {"stone #surface", "stone&surface()"}, {"!stone,dirt", "!(stone|dirt)"}, {"##logs", "#logs"},
            {"$desert", "biome(desert)"}, {"%50", "chance(0.5)"}, {"=y>7", "expr(y>7)"}, {"~[water][1][3]", "touching(water,1..3)"},
            {"#adjacent[water][1][3]", "touching(water,1..3)"}, {"#beside[water][1][4]", "beside(water,1..4)"},
            {"#angle[0d][30d]", "angle(0..30)"}, {"{[1][1]", "radius(1..1)"},
        };
        List<String> wrong = new ArrayList<>();
        for (String[] pair : same) {
            String ours = WorldEditMasks.convert(pair[0]);
            if (!cells(ours).equals(cells(pair[1]))) wrong.add(pair[0] + " reads as " + ours + ", not " + pair[1]);
        }
        assertTrue(wrong.isEmpty(), () -> String.join("\n", wrong));
    }

    @Test
    void oneMaskAnswersManyThreadsAlike() throws Exception {
        Mask mask = MaskCellsTest.bound("surface()^near(above(stone),2)|chance(0.3)&touching(!existing())", new MaskCellsTest.Ground(), 7);
        Callable<String> all = () -> {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < 20 * MaskCellsTest.WIDTH * MaskCellsTest.HEIGHT; i++) {
                int x = i % MaskCellsTest.WIDTH, y = i / MaskCellsTest.WIDTH % MaskCellsTest.HEIGHT;
                out.append(mask.test(BlockPos3i.of(x, y, 0), MaskCellsTest.idAt(x, y)) ? '#' : '.');
            }
            return out.toString();
        };
        String alone = all.call();
        ExecutorService threads = Executors.newFixedThreadPool(4);
        try {
            List<Future<String>> answers = new ArrayList<>();
            for (int i = 0; i < 8; i++) answers.add(threads.submit(all));
            for (Future<String> a : answers) assertEquals(alone, a.get());
        } finally {
            threads.shutdownNow();
        }
    }

    @Test
    void aMaskBoundAgainReadsTheNewWorld() {
        WorldAccess sky = new MaskCellsTest.Ground() {
            @Override public Block getBlock(BlockPos3i p) { return SimpleBlock.of("minecraft:air"); }
        };
        for (String text : new String[]{"above(stone)", "near(above(stone),1)", "surface()", "!touching(!stone)"}) {
            Mask mask = MaskCellsTest.bound(text, new MaskCellsTest.Ground(), 1);
            BlockPos3i cave = BlockPos3i.of(4, 1, 0), stone = BlockPos3i.of(1, 1, 0);
            mask.test(cave, "minecraft:stone");
            mask.test(stone, "minecraft:stone");
            MaskBinding.bind(mask, sky, null, null, null, "mask-cells");
            Mask fresh = MaskCellsTest.bound(text, sky, 1);
            for (BlockPos3i p : new BlockPos3i[]{cave, stone}) {
                assertEquals(fresh.test(p, "minecraft:stone"), mask.test(p, "minecraft:stone"), text + " at " + p);
            }
        }
    }
}

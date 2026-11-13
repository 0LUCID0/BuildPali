package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Collections;

/** FastAsyncWorldEdit's /transform and //gtransform: where a written block really goes. */
class BrushTransformTest {

    private static final BlockPos3i PIVOT = BlockPos3i.of(10, 64, 10);
    private static final Random R = new Random(1);

    @Test
    void offsetMovesEveryBlock() {
        assertEquals(Collections.singletonList(BlockPos3i.of(11, 69, 10)),
            BrushTransform.parse("offset 1 5 0").apply(PIVOT, BlockPos3i.of(10, 64, 10), R));
        assertEquals(Collections.singletonList(BlockPos3i.of(11, 69, 10)),
            BrushTransform.parse("#offset[1][5][0]").apply(PIVOT, BlockPos3i.of(10, 64, 10), R));   // FAWE's spelling
    }

    @Test
    void scaleTwoMakesEachBlockAFullCubeOfEight() {
        List<BlockPos3i> out = BrushTransform.parse("scale 2").apply(PIVOT, BlockPos3i.of(11, 64, 10), R);
        assertEquals(8, out.size());
        assertTrue(out.contains(BlockPos3i.of(12, 64, 10)));
        assertTrue(out.contains(BlockPos3i.of(13, 65, 11)));
    }

    @Test
    void scaleHalfKeepsOneOfEachPairAndCoversNothingTwice() {
        BrushTransform half = BrushTransform.parse("scale 0.5");
        Set<BlockPos3i> seen = new HashSet<BlockPos3i>();
        int kept = 0;
        for (int x = -4; x < 4; x++) {
            List<BlockPos3i> out = half.apply(PIVOT, BlockPos3i.of(PIVOT.getX() + x, 64, 10), R);
            for (BlockPos3i p : out) assertTrue(seen.add(p), "twice: " + p);
            kept += out.size();
        }
        assertEquals(4, kept);
    }

    @Test
    void rotateTurnsAboutThePivotClockwiseFromAbove() {
        // east of the pivot turns to south of it (x -> z) at 90
        assertEquals(Collections.singletonList(BlockPos3i.of(10, 64, 13)),
            BrushTransform.parse("rotate 90").apply(PIVOT, BlockPos3i.of(13, 64, 10), R));
    }

    @Test
    void spreadStaysWithinItsReachAndStepsChain() {
        BrushTransform t = BrushTransform.parse("spread 2; offset 0 10 0");
        for (int i = 0; i < 50; i++) {
            BlockPos3i p = t.apply(PIVOT, PIVOT, R).get(0);
            assertTrue(Math.abs(p.getX() - 10) <= 2 && Math.abs(p.getZ() - 10) <= 2 && Math.abs(p.getY() - 74) <= 2, p.toString());
        }
    }

    @Test
    void unknownStepsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> BrushTransform.parse("wobble 3"));
        assertThrows(IllegalArgumentException.class, () -> BrushTransform.parse("scale 0"));
        assertThrows(IllegalArgumentException.class, () -> BrushTransform.parse(" "));
    }
}

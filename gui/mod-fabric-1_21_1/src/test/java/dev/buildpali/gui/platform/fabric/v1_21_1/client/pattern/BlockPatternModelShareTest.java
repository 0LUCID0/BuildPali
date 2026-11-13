package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pattern bar's arithmetic: shares as percent or whole numbers, added, typed, locked, written out. */
class BlockPatternModelShareTest {

    @AfterEach
    void percentAgain() {
        BlockPatternModel.integerMode = false;
    }

    private static BlockPatternModel of(String pattern) {
        BlockPatternModel m = new BlockPatternModel();
        m.loadFromPatternString(pattern);
        return m;
    }

    private static double w(BlockPatternModel m, int i) {
        return m.getEntries().get(i).getWeight();
    }

    @Test
    void sixtyTwentyTwentyIsThreeOneOne() {
        BlockPatternModel m = of("60%stone,20%dirt,20%gravel");
        m.toIntegerMode();
        assertEquals(3, w(m, 0));
        assertEquals(1, w(m, 1));
        assertEquals(1, w(m, 2));
        assertFalse(m.approx);
        assertEquals("3%stone,1%dirt,1%gravel", m.toPatternString());
    }

    @Test
    void thirdsAreOneOneOne() {
        BlockPatternModel m = of("33.3%stone,33.3%dirt,33.4%gravel");
        m.toIntegerMode();
        assertEquals(1, w(m, 0));
        assertEquals(1, w(m, 1));
        assertEquals(1, w(m, 2));
    }

    @Test
    void aShareNoSmallRatioMeetsIsMarkedApproximate() {
        // 0.7% of one block: within half a percent only past 100 units
        BlockPatternModel m = of("99.3%stone,0.7%gold_block");
        m.toIntegerMode();
        assertTrue(m.approx);
        assertTrue(w(m, 1) >= 1);
    }

    @Test
    void wholeNumbersBackToPercent() {
        BlockPatternModel.integerMode = true;
        BlockPatternModel m = of("3%stone,1%dirt,1%gravel");
        assertEquals(5, m.getTotalWeight(), 1e-9);   // whole numbers keep their own total
        m.toPercentMode();
        assertEquals(60, w(m, 0), 0.05);
        assertEquals(20, w(m, 1), 0.05);
        assertEquals(20, w(m, 2), 0.05);
    }

    @Test
    void anAddedBlockTakesAnEqualPartAndTheBarStaysWhole() {
        BlockPatternModel m = of("stone");
        m.addShare("dirt");
        assertEquals(50, w(m, 0), 0.05);
        assertEquals(50, w(m, 1), 0.05);
        m.addShare("gravel");
        assertEquals(100, m.getTotalWeight(), 0.05);
        assertEquals(33.3, w(m, 2), 0.1);
        m.addShare("sand");
        assertEquals(100, m.getTotalWeight(), 0.001);
        assertEquals(25.0, w(m, 0), 0.001);
        assertEquals(25.0, w(m, 1), 0.001);
        assertEquals(25.0, w(m, 2), 0.001);
        assertEquals(25.0, w(m, 3), 0.001);
        m.addShare("glass");
        assertEquals(100, m.getTotalWeight(), 0.001);
        for (int i = 0; i < 5; i++) {
            assertEquals(20.0, w(m, i), 0.001);
        }
    }

    @Test
    void aTypedShareTakesFromTheUnlockedOnly() {
        BlockPatternModel m = of("50%stone,25%dirt,25%gravel");
        m.getEntries().get(1).setLocked(true);
        m.setShare(0, 70);
        assertEquals(70, w(m, 0), 0.05);
        assertEquals(25, w(m, 1), 0.05);   // locked
        assertEquals(5, w(m, 2), 0.05);
        assertEquals(100, m.getTotalWeight(), 0.05);
    }

    @Test
    void wholeNumbersAddOneUnit() {
        BlockPatternModel.integerMode = true;
        BlockPatternModel m = of("3%stone,1%dirt");
        m.addShare("gravel");
        assertEquals(1, w(m, 2));
        assertEquals("3%stone,1%dirt,1%gravel", m.toPatternString());
    }

    @Test
    void decimalsAreWrittenOut() {
        BlockPatternModel m = of("33.3%stone,66.7%dirt");
        assertEquals("33.3%stone,66.7%dirt", m.toPatternString());
    }
}

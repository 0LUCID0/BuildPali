package dev.buildpali.core.logic.brush;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link ForestSpacing} fixed/auto distance rules and weighted species parsing/selection.
 */
class ForestSpacingTest {

    @Test
    void parsesFixedAutoAndOffSpecs() {
        assertEquals(ForestSpacing.Mode.OFF, ForestSpacing.Spec.parse(null).mode());
        assertEquals(ForestSpacing.Mode.OFF, ForestSpacing.Spec.parse("0").mode());
        assertEquals(ForestSpacing.Mode.AUTO, ForestSpacing.Spec.parse("auto").mode());
        ForestSpacing.Spec fixed = ForestSpacing.Spec.parse("6");
        assertEquals(ForestSpacing.Mode.FIXED, fixed.mode());
        assertEquals(6, fixed.distance());
    }

    @Test
    void fixedSpacingEnforcesMinimumHorizontalDistance() {
        List<ForestSpacing.PlacedTree> existing = Collections.singletonList(new ForestSpacing.PlacedTree(10, 10, 2));
        assertTrue(ForestSpacing.allows(ForestSpacing.Spec.off(), 10, 10, 2, existing));
        assertFalse(ForestSpacing.allows(ForestSpacing.Spec.fixed(5), 14, 10, 2, existing));
        assertTrue(ForestSpacing.allows(ForestSpacing.Spec.fixed(5), 15, 10, 2, existing));
    }

    @Test
    void autoSpacingUsesCombinedCrownRadii() {
        List<ForestSpacing.PlacedTree> existing = Collections.singletonList(new ForestSpacing.PlacedTree(0, 0, 3));
        // combined radius = 3 + 2 = 5
        assertFalse(ForestSpacing.allows(ForestSpacing.Spec.auto(), 4, 0, 2, existing));
        assertTrue(ForestSpacing.allows(ForestSpacing.Spec.auto(), 5, 0, 2, existing));
    }

    @Test
    void parsesAndPicksWeightedSpeciesDeterministically() {
        List<ForestSpacing.WeightedSpecies> list = ForestSpacing.parseSpecies("oak:3,spruce:1,birch");
        assertEquals(3, list.size());
        assertEquals("oak", list.get(0).species());
        assertEquals(3.0, list.get(0).weight());
        assertEquals("birch", list.get(2).species());
        assertEquals(1.0, list.get(2).weight());

        Random r = new Random(42L);
        int oaks = 0;
        for (int i = 0; i < 200; i++) {
            if ("oak".equals(ForestSpacing.pickSpecies(list, r))) oaks++;
        }
        assertTrue(oaks > 80 && oaks < 160, "expected ~120 oaks out of 200, got " + oaks);
    }
}

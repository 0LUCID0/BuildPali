package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.terrain.SmoothTop.Form;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Which block ends a column of a sloping surface. */
class SmoothTopTest {

    private static String top(double height, double riseX, double riseZ) {
        SmoothTop t = SmoothTop.fit(height, riseX, riseZ, true, true);
        return t.y + " " + t.form + (t.form == Form.STAIRS ? " " + t.facing + " " + t.shape : "");
    }

    @Test
    void levelGroundEndsInAFullBlockOrASlab() {
        assertEquals("63 FULL", top(64, 0, 0));
        assertEquals("64 SLAB", top(64.5, 0, 0));
        assertEquals("63 FULL", top(64.2, 0, 0));
        assertEquals("64 FULL", top(64.8, 0, 0));
    }

    @Test
    void aGentleSlopeTakesSlabsAndAFullStepStairs() {
        // one up every two along: full, slab, full one higher
        assertEquals("63 FULL", top(64, 0.5, 0));
        assertEquals("64 SLAB", top(64.5, 0.5, 0));
        // one up every one along: stairs in every column, high on the uphill side
        for (int h = 64; h < 68; h++) {
            assertEquals(h - 1 + " STAIRS east straight", top(h, 1, 0));
            assertEquals(h - 1 + " STAIRS west straight", top(h, -1, 0));
            assertEquals(h - 1 + " STAIRS south straight", top(h, 0, 1));
            assertEquals(h - 1 + " STAIRS north straight", top(h, 0, -1));
        }
    }

    @Test
    void theStairsReallyRiseTowardsTheirFacing() {
        // the quarters a shape fills, as the game draws them, must be the ones the surface is high in
        assertEquals("63 STAIRS east outer_left", top(63.6, 0.5, -0.5), "only the north-east quarter is high");
        assertEquals("63 STAIRS south outer_left", top(63.6, 0.5, 0.5), "only the south-east");
        assertEquals("63 STAIRS west outer_left", top(63.6, -0.5, 0.5), "only the south-west");
        assertEquals("63 STAIRS north outer_left", top(63.6, -0.5, -0.5), "only the north-west");
        assertEquals("63 STAIRS south inner_left", top(63.9, 0.5, 0.5), "all but the north-west");
        assertEquals("63 STAIRS north inner_left", top(63.9, -0.5, -0.5), "all but the south-east");
    }

    @Test
    void withoutFormsTheNearestFullBlock() {
        SmoothTop t = SmoothTop.fit(64.5, 1, 0, false, false);
        assertEquals(Form.FULL, t.form);
        assertEquals(64, t.y);
        assertEquals(64, SmoothTop.full(64.5).y);
        assertEquals(63, SmoothTop.full(64.4).y);
        assertEquals(-3, SmoothTop.full(-2).y);
    }

    @Test
    void theMaterialKeepsItsKind() {
        Block planks = new SimpleBlock("minecraft:oak_planks");
        BlockForms forms = new BlockForms();
        Block stairs = SmoothTop.fit(64, 1, 0, true, true).of(planks, forms);
        assertEquals("east", stairs.getProperties().get("facing"));
        assertSame(planks, SmoothTop.full(64).of(planks, forms));
        assertEquals("bottom", SmoothTop.fit(64.5, 0, 0, true, true).of(planks, forms).getProperties().get("type"));
    }
}

package dev.buildpali.core.logic.selection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link DirectionalOffset} parsing for named directional expansions and horizontal/vertical sides.
 */
class DirectionalOffsetTest {

    @Test
    void buildsHorizontalVerticalAndAllSides() {
        DirectionalOffset.Spec h = DirectionalOffset.forSides(4, "horizontal");
        assertEquals(4, h.north);
        assertEquals(4, h.east);
        assertEquals(0, h.up);
        assertEquals(0, h.down);

        DirectionalOffset.Spec v = DirectionalOffset.forSides(3, "vertical");
        assertEquals(0, v.north);
        assertEquals(3, v.up);
        assertEquals(3, v.down);

        DirectionalOffset.Spec all = DirectionalOffset.forSides(2, "all");
        assertEquals(2, all.north);
        assertEquals(2, all.up);
        assertEquals(-2, all.negate().south);
    }

    @Test
    void parsesNamedDirectionsInAnyOrder() {
        DirectionalOffset.Spec s = DirectionalOffset.parseNamed("south=3", "north=10", "up=2");
        assertEquals(10, s.north);
        assertEquals(3, s.south);
        assertEquals(2, s.up);
        assertEquals(0, s.down);
        assertEquals(0, s.east);
        assertEquals(0, s.west);
    }

    @Test
    void rejectsUnknownDirectionsAndBadNumbers() {
        assertThrows(IllegalArgumentException.class, () -> DirectionalOffset.parseNamed("sideways=5"));
        assertThrows(IllegalArgumentException.class, () -> DirectionalOffset.parseNamed("north=abc"));
        assertThrows(IllegalArgumentException.class, () -> DirectionalOffset.parseNamed("north"));
        assertTrue(DirectionalOffset.parseNamed().isZero());
    }
}

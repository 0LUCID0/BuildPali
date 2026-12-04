package dev.buildpali.core.logic.texture;

import org.junit.jupiter.api.Test;

import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins how a block's four side pictures are classed as alike, turned, mirrored or mixed, and how small a change still counts.
 */
class SideKindsTest {

    private static FaceFeatures face(IntBinaryOperator px) {
        int[] p = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p[y * 16 + x] = px.applyAsInt(x, y);
        return TextureFeatures.compute(new int[][]{p}, 16);
    }

    /** A grey face with a dark mark in its top-left quarter: not the same when turned. */
    private static final IntBinaryOperator MARK = (x, y) -> x < 6 && y < 6 ? 0xFF202020 : 0xFF909090;
    private static final FaceFeatures PLAIN = face((x, y) -> 0xFF909090);
    private static final FaceFeatures MARKED = face(MARK);

    @Test
    void turnsAndMirrorsAreFound() {
        FaceFeatures turned = face((x, y) -> MARK.applyAsInt(y, 15 - x));   // the mark in another corner
        assertTrue(SideKinds.distance(MARKED, turned, 0) > 5, "not the same as it stands");
        assertEquals(0, SideKinds.bestDistance(MARKED, turned), 1e-6, "the same picture turned");
        FaceFeatures mirrored = face((x, y) -> MARK.applyAsInt(15 - x, y));
        assertEquals(0, SideKinds.bestDistance(MARKED, mirrored), 1e-6);
        assertTrue(SideKinds.bestDistance(MARKED, PLAIN) > 5);
    }

    @Test
    void sortsTheFourSides() {
        FaceFeatures east = face((x, y) -> MARK.applyAsInt(y, 15 - x));
        FaceFeatures south = face((x, y) -> MARK.applyAsInt(15 - x, 15 - y));
        FaceFeatures other = face((x, y) -> 0xFF3070C0);

        assertEquals(SideKinds.Kind.SAME, SideKinds.classify(new FaceFeatures[]{PLAIN, PLAIN, PLAIN, PLAIN}).kind);
        assertEquals(SideKinds.Kind.TURNED, SideKinds.classify(new FaceFeatures[]{MARKED, east, south, MARKED}).kind);

        SideKinds.Sides front = SideKinds.classify(new FaceFeatures[]{PLAIN, PLAIN, MARKED, PLAIN});
        assertEquals(SideKinds.Kind.FRONT, front.kind);
        assertEquals(2, front.front);
        assertTrue(front.representative != 2, "the representative is one of the alike sides");

        // two pairs (a crafting table): mixed, represented by a side of the pair seen first
        SideKinds.Sides pairs = SideKinds.classify(new FaceFeatures[]{MARKED, PLAIN, PLAIN, MARKED});
        assertEquals(SideKinds.Kind.MIXED, pairs.kind);
        // three looks: mixed, represented by the look on two sides
        SideKinds.Sides three = SideKinds.classify(new FaceFeatures[]{MARKED, other, PLAIN, PLAIN});
        assertEquals(SideKinds.Kind.MIXED, three.kind);
        assertEquals(2, three.representative);
    }

    @Test
    void aBarelyDifferentDrawingIsStillDifferent() {
        // one cell in 256 changed by 40: mean 0.16, the same picture; a whole quarter changed: different
        FaceFeatures speck = face((x, y) -> x == 3 && y == 3 ? 0xFF505050 : 0xFF909090);
        assertEquals(SideKinds.Kind.SAME, SideKinds.classify(new FaceFeatures[]{PLAIN, speck, PLAIN, PLAIN}).kind);
        assertEquals(SideKinds.Kind.FRONT, SideKinds.classify(new FaceFeatures[]{PLAIN, MARKED, PLAIN, PLAIN}).kind);
    }
}

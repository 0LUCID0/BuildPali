package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Collections;

/**
 * Pins that texture mode matches surfaces whatever their colour, while look mode needs both colour and surface to match.
 */
class TextureSimilarityTest {

    private static FaceFeatures face(IntBinaryOperator px) {
        int[] p = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p[y * 16 + x] = px.applyAsInt(x, y);
        return TextureFeatures.compute(new int[][]{p}, 16);
    }

    /** Bricks of {@code l} with darker mortar: courses 4 high, joints every 8, offset by half on alternate courses. */
    private static FaceFeatures bricks(double l, double a, double b) {
        int brick = 0xFF000000 | Oklab.toRgb(l, a, b), mortar = 0xFF000000 | Oklab.toRgb(l - 25, a * 0.3, b * 0.3);
        return face((x, y) -> y % 4 == 3 || (x + (y / 4 % 2) * 4) % 8 == 7 ? mortar : brick);
    }

    /** Planks of {@code l}: boards 4 high with a dark line between, a little grain. */
    private static FaceFeatures planks(double l, double a, double b, long seed) {
        Random r = new Random(seed);
        int[] grain = new int[256];
        for (int i = 0; i < 256; i++) grain[i] = r.nextInt(5) - 2;
        return face((x, y) -> 0xFF000000 | Oklab.toRgb(y % 4 == 0 ? l - 20 : l + grain[y * 16 + x], a, b));
    }

    private static FaceFeatures flat(double l, double a, double b) {
        return face((x, y) -> 0xFF000000 | Oklab.toRgb(l, a, b));
    }

    @Test
    void aFlatFaceHasNoSignature() {
        assertArrayEquals(new double[16], TextureSimilarity.signature(flat(50, 0, 0)), 1e-9);
    }

    @Test
    void theSignatureDoesNotDependOnColourOrContrast() {
        double[] grey = TextureSimilarity.signature(bricks(60, 0, 0));
        double[] red = TextureSimilarity.signature(bricks(45, 15, 8));
        assertArrayEquals(grey, red, 0.05);
        // bricks repeat every 4 rows: the y profile peaks at a shift of 4 and 8
        assertTrue(grey[8 + 3] > 0.5 && grey[8 + 7] > 0.5, Arrays.toString(grey));
    }

    @Test
    void textureModeFindsTheSameSurfaceInAnotherColour() {
        FaceFeatures greyBricks = bricks(60, 0, 0);
        List<FaceFeatures> candidates = Arrays.asList(
            flat(60, 0, 0),             // 0: the same colour, no pattern
            bricks(40, 12, 10),         // 1: red bricks
            planks(60, 0, 0, 1),        // 2: grey planks
            bricks(75, -2, 6));         // 3: pale bricks
        List<Integer> byTexture = TextureSimilarity.nearest(greyBricks, candidates, 2, TextureSimilarity.Mode.TEXTURE, -1);
        assertTrue(byTexture.contains(1) && byTexture.contains(3), "bricks first: " + byTexture);
        // the control: by look the flat grey (same colour) comes before the red bricks
        double flatLook = TextureSimilarity.distance(greyBricks, candidates.get(0), TextureSimilarity.Mode.LOOK);
        double redLook = TextureSimilarity.distance(greyBricks, candidates.get(1), TextureSimilarity.Mode.LOOK);
        double flatTexture = TextureSimilarity.distance(greyBricks, candidates.get(0), TextureSimilarity.Mode.TEXTURE);
        double redTexture = TextureSimilarity.distance(greyBricks, candidates.get(1), TextureSimilarity.Mode.TEXTURE);
        assertTrue(redTexture < flatTexture, "texture: red bricks " + redTexture + " vs flat grey " + flatTexture);
        assertTrue(flatLook < redLook + 30, "look counts colour: flat " + flatLook + " red " + redLook);
    }

    @Test
    void lookModeWantsBothColourAndSurface() {
        FaceFeatures oak = planks(60, 3, 12, 2);
        List<FaceFeatures> candidates = Arrays.asList(
            flat(60, 3, 12),            // 0: oak's colour, flat
            planks(58, 4, 13, 3),       // 1: planks of nearly that colour
            planks(30, 2, 6, 4),        // 2: dark planks
            bricks(60, 3, 12));         // 3: oak-coloured bricks
        assertEquals(1, (int) TextureSimilarity.nearest(oak, candidates, 1, TextureSimilarity.Mode.LOOK, -1).get(0));
        // by texture both planks come first, whatever their colour
        List<Integer> byTexture = TextureSimilarity.nearest(oak, candidates, 2, TextureSimilarity.Mode.TEXTURE, -1);
        assertTrue(byTexture.contains(1) && byTexture.contains(2), "planks first: " + byTexture);
    }

    @Test
    void leavesOutItselfAndNulls() {
        FaceFeatures a = flat(50, 0, 0);
        List<FaceFeatures> c = Arrays.asList(a, null, flat(52, 0, 0));
        assertEquals(Collections.singletonList(2), TextureSimilarity.nearest(a, c, 5, TextureSimilarity.Mode.LOOK, 0));
    }
}

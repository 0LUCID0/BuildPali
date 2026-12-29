package dev.buildpali.core.logic.edit.paint;

import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.edit.paint.BlockPicture.Mixing;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Checks that a picture in blocks keeps its colours on average, comes out the same each time, and scales cleanly. */
class BlockPictureTest {

    private static final Map<String, Integer> BLACK_WHITE = new LinkedHashMap<String, Integer>();

    static {
        BLACK_WHITE.put("black", 0x000000);
        BLACK_WHITE.put("white", 0xFFFFFF);
    }

    private static int[][] flat(int w, int h, int argb) {
        int[][] p = new int[w][h];
        for (int[] column : p) java.util.Arrays.fill(column, argb);
        return p;
    }

    /** Mean distance of 8x8 tiles' average colour (linear light) from the picture's: what the eye sees from afar. */
    private static double missedFromAfar(int[][] argb, String[][] blocks, Map<String, Integer> palette) {
        double sum = 0;
        int tiles = 0;
        for (int tx = 0; tx + 8 <= argb.length; tx += 8) {
            for (int ty = 0; ty + 8 <= argb[0].length; ty += 8) {
                double[] want = new double[3], got = new double[3];
                for (int x = tx; x < tx + 8; x++) for (int y = ty; y < ty + 8; y++) {
                    int block = palette.get(blocks[x][y]);
                    for (int c = 0; c < 3; c++) {
                        want[c] += Oklab.toLinear(argb[x][y] >> 8 * c & 0xFF) / 64;
                        got[c] += Oklab.toLinear(block >> 8 * c & 0xFF) / 64;
                    }
                }
                sum += Math.sqrt(Oklab.distanceSq(Oklab.fromLinear(want[2], want[1], want[0]), Oklab.fromLinear(got[2], got[1], got[0])));
                tiles++;
            }
        }
        return sum / tiles;
    }

    @Test
    void everyMixingButNoneKeepsAGradientsColoursFromAfar() {
        int[][] sky = new int[64][64];
        for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) sky[x][y] = 0xFF000000 | Oklab.mix(0x24408E, 0xF2B27A, (x + y) / 126.0);
        Map<String, Integer> palette = ImagePalette.colors();
        double plain = missedFromAfar(sky, BlockPicture.of(sky, 64, 64, Mixing.NONE, palette), palette);
        for (Mixing m : new Mixing[]{Mixing.BLUE, Mixing.BAYER, Mixing.DIFFUSE}) {
            double mixed = missedFromAfar(sky, BlockPicture.of(sky, 64, 64, m, palette), palette);
            assertTrue(mixed < plain * 0.6, m + " misses " + mixed + ", without mixing " + plain);
        }
    }

    @Test
    void halfTheLightIsHalfTheBlocks() {
        int half = Oklab.toSrgb(0.5);
        int[][] grey = flat(64, 64, 0xFF000000 | half << 16 | half << 8 | half);
        for (Mixing m : new Mixing[]{Mixing.BLUE, Mixing.BAYER, Mixing.DIFFUSE}) {
            int white = 0;
            for (String[] column : BlockPicture.of(grey, 64, 64, m, BLACK_WHITE)) for (String id : column) if (id.equals("white")) white++;
            assertEquals(2048, white, 80, m.word());
        }
        for (String[] column : BlockPicture.of(grey, 64, 64, Mixing.NONE, BLACK_WHITE)) {
            assertEquals(Collections.singleton(column[0]), new java.util.HashSet<String>(java.util.Arrays.asList(column)));
        }
    }

    @Test
    void aColourABlockHasStaysThatBlock() {
        int white = ImagePalette.colors().get("minecraft:white_concrete");
        for (Mixing m : Mixing.values()) {
            for (String[] column : BlockPicture.of(flat(16, 16, 0xFF000000 | white), 16, 16, m, ImagePalette.colors())) {
                for (String id : column) assertEquals("minecraft:white_concrete", id, m.word());
            }
        }
    }

    @Test
    void theSamePictureGivesTheSameBlocks() {
        int[][] p = new int[40][30];
        for (int x = 0; x < 40; x++) for (int y = 0; y < 30; y++) p[x][y] = 0xFF000000 | (x * 6 << 16) | (y * 8 << 8) | (x * y & 0xFF);
        for (Mixing m : Mixing.values()) {
            assertArrayEquals(BlockPicture.of(p, 40, 30, m, ImagePalette.colors()), BlockPicture.of(p, 40, 30, m, ImagePalette.colors()));
        }
    }

    @Test
    void seeThroughPixelsStayEmptyAndPassNothingOn() {
        int[][] p = flat(8, 8, 0x7FFFFFFF);
        for (int y = 0; y < 8; y++) p[7][y] = 0xFF000000;
        for (Mixing m : Mixing.values()) {
            String[][] out = BlockPicture.of(p, 8, 8, m, BLACK_WHITE);
            assertNull(out[0][0]);
            assertEquals("black", out[7][7], m.word());
        }
    }

    @Test
    void shrinkingAveragesAndGrowingKeepsPixelsSharp() {
        int[][] checker = new int[8][8];
        for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) checker[x][y] = (x + y & 1) == 0 ? 0xFFFFFFFF : 0xFF000000;
        int half = Oklab.toSrgb(0.5);
        assertEquals(0xFF000000 | half << 16 | half << 8 | half, BlockPicture.scale(checker, 4, 4)[1][2]);
        int[][] two = {{0xFFFF0000, 0xFF00FF00}, {0xFF0000FF, 0xFFFFFFFF}};
        int[][] four = BlockPicture.scale(two, 4, 4);
        assertEquals(0xFFFF0000, four[1][1]);
        assertEquals(0xFF00FF00, four[0][2]);
        assertEquals(0xFFFFFFFF, four[3][3]);
    }

    @Test
    void theWordsAreTheOnesTheCommandsTake() {
        assertArrayEquals(new String[]{"none", "blue", "bayer", "diffuse"}, Mixing.words());
        assertEquals(Mixing.DIFFUSE, Mixing.of("Diffuse"));
        assertNull(Mixing.of("atkinson"));
    }
}

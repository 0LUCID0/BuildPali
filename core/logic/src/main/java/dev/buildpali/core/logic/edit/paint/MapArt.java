package dev.buildpali.core.logic.edit.paint;

import dev.buildpali.core.logic.edit.ImagePalette;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Pictures seen on an in-game map: the colours a map draws blocks in, and the heights that shade them. A map draws a block
 * light when it stands higher than the one north of it, dark when lower, and in between when level.
 */
public final class MapArt {

    /** What a block's map colour is multiplied by, of 255: lower than its north neighbour, level with it, higher. */
    private static final int[] SHADE = {180, 220, 255};
    private static final int LEVEL = 1;
    /** Between a block id and its shade in a cell's word. */
    private static final char MARK = '^';

    private MapArt() {}

    /**
     * The colours {@link BlockPicture} may use, "id^shade" → 0xRRGGBB: one block for each map colour, a picture block
     * where there is one.
     *
     * @param mapColors block id → its map colour before shading
     * @param keep      the blocks allowed, or null for all
     * @param steps     whether heights may shade it; level ground has the middle shade alone
     */
    public static Map<String, Integer> palette(Map<String, Integer> mapColors, Predicate<String> keep, boolean steps) {
        Map<Integer, String> blockOf = new LinkedHashMap<Integer, String>();
        for (Map.Entry<String, Integer> e : mapColors.entrySet()) {
            if (keep != null && !keep.test(e.getKey())) continue;
            String had = blockOf.get(e.getValue());
            if (had == null || !ImagePalette.isPictureBlock(had) && ImagePalette.isPictureBlock(e.getKey())) {
                blockOf.put(e.getValue(), e.getKey());
            }
        }
        Map<String, Integer> out = new LinkedHashMap<String, Integer>();
        for (Map.Entry<Integer, String> e : blockOf.entrySet()) {
            for (int shade = 0; shade < SHADE.length; shade++) {
                if (steps || shade == LEVEL) out.put(e.getValue() + MARK + shade, shaded(e.getKey(), SHADE[shade]));
            }
        }
        return out;
    }

    private static int shaded(int rgb, int of255) {
        return (rgb >> 16 & 0xFF) * of255 / 255 << 16 | (rgb >> 8 & 0xFF) * of255 / 255 << 8 | (rgb & 0xFF) * of255 / 255;
    }

    /** The block id of a cell {@link BlockPicture} made from {@link #palette}. */
    public static String block(String cell) {
        return cell.substring(0, cell.lastIndexOf(MARK));
    }

    private static int shade(String cell) {
        return cell.charAt(cell.length() - 1) - '0';
    }

    /**
     * How high each block of a column stands so the map shades it as asked, the lowest that will do (0 up).
     *
     * @param column cells from north to south; null for an empty one, after which the next starts level
     * @return heights with one more in front: the block north of the column that its first cell is shaded against
     */
    public static int[] heights(String[] column) {
        int n = column.length;
        int[] step = new int[n + 1];   // step[i]: from the block north of i to i, -1 down, 1 up
        for (int i = 0; i < n; i++) {
            step[i + 1] = column[i] == null || i > 0 && column[i - 1] == null ? 0 : shade(column[i]) - LEVEL;
        }
        int[] climbed = new int[n + 1], toFall = new int[n + 1], out = new int[n + 1];
        for (int i = 1; i <= n; i++) climbed[i] = step[i] > 0 ? climbed[i - 1] + 1 : step[i] < 0 ? 0 : climbed[i - 1];
        for (int i = n - 1; i >= 0; i--) toFall[i] = step[i + 1] < 0 ? toFall[i + 1] + 1 : step[i + 1] > 0 ? 0 : toFall[i + 1];
        for (int i = 0; i <= n; i++) out[i] = Math.max(climbed[i], toFall[i]);
        return out;
    }

    /** The heights of every column of a picture, {@code [x][row + 1]}. */
    public static int[][] heights(String[][] picture) {
        int[][] out = new int[picture.length][];
        for (int x = 0; x < picture.length; x++) out[x] = heights(picture[x]);
        return out;
    }
}

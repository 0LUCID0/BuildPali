package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Text made of blocks (Axiom's text tool): a built-in 5x7 dot-matrix font, scaled and
 * extruded, standing like a sign or lying on the floor. Printable ASCII; anything else
 * draws as '?'. Lines are separated by '\n', the first line on top.
 */
public final class BlockText {

    public static final int GLYPH_W = 5;
    public static final int GLYPH_H = 7;
    /** Empty columns between letters. */
    public static final int GAP = 1;
    /** Empty rows between lines. */
    public static final int LINE_GAP = 2;

    /** Glyphs for ' '..'~', five columns each, bit 0 = top row. */
    private static final int[] FONT = {
        0x00, 0x00, 0x00, 0x00, 0x00, // ' '
        0x00, 0x00, 0x5F, 0x00, 0x00, // !
        0x00, 0x07, 0x00, 0x07, 0x00, // "
        0x14, 0x7F, 0x14, 0x7F, 0x14, // #
        0x24, 0x2A, 0x7F, 0x2A, 0x12, // $
        0x23, 0x13, 0x08, 0x64, 0x62, // %
        0x36, 0x49, 0x55, 0x22, 0x50, // &
        0x00, 0x05, 0x03, 0x00, 0x00, // '
        0x00, 0x1C, 0x22, 0x41, 0x00, // (
        0x00, 0x41, 0x22, 0x1C, 0x00, // )
        0x08, 0x2A, 0x1C, 0x2A, 0x08, // *
        0x08, 0x08, 0x3E, 0x08, 0x08, // +
        0x00, 0x50, 0x30, 0x00, 0x00, // ,
        0x08, 0x08, 0x08, 0x08, 0x08, // -
        0x00, 0x60, 0x60, 0x00, 0x00, // .
        0x20, 0x10, 0x08, 0x04, 0x02, // /
        0x3E, 0x51, 0x49, 0x45, 0x3E, // 0
        0x00, 0x42, 0x7F, 0x40, 0x00, // 1
        0x42, 0x61, 0x51, 0x49, 0x46, // 2
        0x21, 0x41, 0x45, 0x4B, 0x31, // 3
        0x18, 0x14, 0x12, 0x7F, 0x10, // 4
        0x27, 0x45, 0x45, 0x45, 0x39, // 5
        0x3C, 0x4A, 0x49, 0x49, 0x30, // 6
        0x01, 0x71, 0x09, 0x05, 0x03, // 7
        0x36, 0x49, 0x49, 0x49, 0x36, // 8
        0x06, 0x49, 0x49, 0x29, 0x1E, // 9
        0x00, 0x36, 0x36, 0x00, 0x00, // :
        0x00, 0x56, 0x36, 0x00, 0x00, // ;
        0x08, 0x14, 0x22, 0x41, 0x00, // <
        0x14, 0x14, 0x14, 0x14, 0x14, // =
        0x00, 0x41, 0x22, 0x14, 0x08, // >
        0x02, 0x01, 0x51, 0x09, 0x06, // ?
        0x32, 0x49, 0x79, 0x41, 0x3E, // @
        0x7E, 0x11, 0x11, 0x11, 0x7E, // A
        0x7F, 0x49, 0x49, 0x49, 0x36, // B
        0x3E, 0x41, 0x41, 0x41, 0x22, // C
        0x7F, 0x41, 0x41, 0x22, 0x1C, // D
        0x7F, 0x49, 0x49, 0x49, 0x41, // E
        0x7F, 0x09, 0x09, 0x09, 0x01, // F
        0x3E, 0x41, 0x49, 0x49, 0x7A, // G
        0x7F, 0x08, 0x08, 0x08, 0x7F, // H
        0x00, 0x41, 0x7F, 0x41, 0x00, // I
        0x20, 0x40, 0x41, 0x3F, 0x01, // J
        0x7F, 0x08, 0x14, 0x22, 0x41, // K
        0x7F, 0x40, 0x40, 0x40, 0x40, // L
        0x7F, 0x02, 0x0C, 0x02, 0x7F, // M
        0x7F, 0x04, 0x08, 0x10, 0x7F, // N
        0x3E, 0x41, 0x41, 0x41, 0x3E, // O
        0x7F, 0x09, 0x09, 0x09, 0x06, // P
        0x3E, 0x41, 0x51, 0x21, 0x5E, // Q
        0x7F, 0x09, 0x19, 0x29, 0x46, // R
        0x46, 0x49, 0x49, 0x49, 0x31, // S
        0x01, 0x01, 0x7F, 0x01, 0x01, // T
        0x3F, 0x40, 0x40, 0x40, 0x3F, // U
        0x1F, 0x20, 0x40, 0x20, 0x1F, // V
        0x3F, 0x40, 0x38, 0x40, 0x3F, // W
        0x63, 0x14, 0x08, 0x14, 0x63, // X
        0x07, 0x08, 0x70, 0x08, 0x07, // Y
        0x61, 0x51, 0x49, 0x45, 0x43, // Z
        0x00, 0x7F, 0x41, 0x41, 0x00, // [
        0x02, 0x04, 0x08, 0x10, 0x20, // backslash
        0x00, 0x41, 0x41, 0x7F, 0x00, // ]
        0x04, 0x02, 0x01, 0x02, 0x04, // ^
        0x40, 0x40, 0x40, 0x40, 0x40, // _
        0x00, 0x01, 0x02, 0x04, 0x00, // `
        0x20, 0x54, 0x54, 0x54, 0x78, // a
        0x7F, 0x48, 0x44, 0x44, 0x38, // b
        0x38, 0x44, 0x44, 0x44, 0x20, // c
        0x38, 0x44, 0x44, 0x48, 0x7F, // d
        0x38, 0x54, 0x54, 0x54, 0x18, // e
        0x08, 0x7E, 0x09, 0x01, 0x02, // f
        0x0C, 0x52, 0x52, 0x52, 0x3E, // g
        0x7F, 0x08, 0x04, 0x04, 0x78, // h
        0x00, 0x44, 0x7D, 0x40, 0x00, // i
        0x20, 0x40, 0x44, 0x3D, 0x00, // j
        0x7F, 0x10, 0x28, 0x44, 0x00, // k
        0x00, 0x41, 0x7F, 0x40, 0x00, // l
        0x7C, 0x04, 0x18, 0x04, 0x78, // m
        0x7C, 0x08, 0x04, 0x04, 0x78, // n
        0x38, 0x44, 0x44, 0x44, 0x38, // o
        0x7C, 0x14, 0x14, 0x14, 0x08, // p
        0x08, 0x14, 0x14, 0x18, 0x7C, // q
        0x7C, 0x08, 0x04, 0x04, 0x08, // r
        0x48, 0x54, 0x54, 0x54, 0x20, // s
        0x04, 0x3F, 0x44, 0x40, 0x20, // t
        0x3C, 0x40, 0x40, 0x20, 0x7C, // u
        0x1C, 0x20, 0x40, 0x20, 0x1C, // v
        0x3C, 0x40, 0x30, 0x40, 0x3C, // w
        0x44, 0x28, 0x10, 0x28, 0x44, // x
        0x0C, 0x50, 0x50, 0x50, 0x3C, // y
        0x44, 0x64, 0x54, 0x4C, 0x44, // z
        0x00, 0x08, 0x36, 0x41, 0x00, // {
        0x00, 0x00, 0x7F, 0x00, 0x00, // |
        0x00, 0x41, 0x36, 0x08, 0x00, // }
        0x08, 0x04, 0x08, 0x10, 0x08, // ~
    };

    private BlockText() {}

    /** The five column bytes for {@code c} ('?' for anything outside printable ASCII). */
    static int column(char c, int col) {
        int i = (c >= ' ' && c <= '~') ? c - ' ' : '?' - ' ';
        return FONT[i * GLYPH_W + col];
    }

    /** Columns one line of {@code text} takes (letters plus the gaps between them). */
    public static int width(String line) {
        int n = line == null ? 0 : line.length();
        return n == 0 ? 0 : n * (GLYPH_W + GAP) - GAP;
    }

    /** Lines of {@code text}, split at '\n'. */
    public static String[] lines(String text) {
        return (text == null ? "" : text).split("\n", -1);
    }

    /**
     * The lit pixels of {@code text} as {column from the left, row from the bottom}; the
     * first line is on top, each line {@link #LINE_GAP} rows above the next.
     */
    public static List<int[]> pixels(String text) {
        String[] lines = lines(text);
        List<int[]> out = new ArrayList<int[]>();
        for (int li = 0; li < lines.length; li++) {
            int base = (lines.length - 1 - li) * (GLYPH_H + LINE_GAP);
            String line = lines[li];
            for (int ci = 0; ci < line.length(); ci++) {
                for (int col = 0; col < GLYPH_W; col++) {
                    int bits = column(line.charAt(ci), col);
                    for (int row = 0; row < GLYPH_H; row++) {
                        if ((bits & (1 << row)) != 0) {
                            out.add(new int[]{ci * (GLYPH_W + GAP) + col, base + (GLYPH_H - 1 - row)});
                        }
                    }
                }
            }
        }
        return out;
    }

    /**
     * Rasterizes {@code text} using a TrueType/OpenType font stream at {@code pixelSize} height.
     * Supports Hangul/Unicode and any custom {@code .ttf}/{@code .otf} font.
     */
    public static List<int[]> pixelsWithFont(String text, InputStream fontStream, float pixelSize)
            throws IOException, FontFormatException {
        Font base = Font.createFont(Font.TRUETYPE_FONT, fontStream);
        return pixelsWithFont(text, base.deriveFont(Math.max(8f, pixelSize)));
    }

    /** Rasterizes {@code text} using an already-sized {@link Font}, returning {column, row-from-bottom}. */
    public static List<int[]> pixelsWithFont(String text, Font font) {
        String[] lines = lines(text);
        BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D sg = scratch.createGraphics();
        sg.setFont(font);
        FontMetrics fm = sg.getFontMetrics();
        int ascent = fm.getAscent();
        int lineH = Math.max(1, ascent + fm.getDescent());
        int lineGap = Math.max(2, Math.round(font.getSize2D() * 0.25f));
        sg.dispose();

        List<int[]> out = new ArrayList<int[]>();
        for (int li = 0; li < lines.length; li++) {
            String line = lines[li];
            if (line.isEmpty()) continue;
            int w = Math.min(2048, Math.max(1, fm.stringWidth(line) + 2));
            BufferedImage img = new BufferedImage(w, lineH, BufferedImage.TYPE_BYTE_GRAY);
            Graphics2D g = img.createGraphics();
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, w, lineH);
            g.setColor(Color.WHITE);
            g.setFont(font);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
            g.drawString(line, 0, ascent);
            g.dispose();

            int base = (lines.length - 1 - li) * (lineH + lineGap);
            for (int y = 0; y < lineH; y++) {
                int rowFromBottom = base + (lineH - 1 - y);
                for (int x = 0; x < w; x++) {
                    if ((img.getRGB(x, y) & 0xFF) >= 128) {
                        out.add(new int[]{x, rowFromBottom});
                    }
                }
            }
        }
        return out;
    }

    /** Pixel width of one line rendered with {@code font}. */
    public static int widthWithFont(String line, Font font) {
        if (line == null || line.isEmpty() || font == null) return 0;
        BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = scratch.createGraphics();
        g.setFont(font);
        int w = g.getFontMetrics().stringWidth(line);
        g.dispose();
        return w;
    }

    /**
     * Where the blocks go. {@code origin} is the bottom-left front block of the text; it runs
     * along (rightX, rightZ). Standing ({@code floor} false), it rises up and is {@code depth}
     * thick going (awayX, awayZ), away from the reader. Lying on the floor, its top points
     * away from the reader and it is {@code depth} thick going up.
     */
    public static List<BlockPos3i> positions(String text, int scale, int depth, BlockPos3i origin,
                                             int rightX, int rightZ, int awayX, int awayZ, boolean floor) {
        return positionsFromPixels(pixels(text), scale, depth, origin, rightX, rightZ, awayX, awayZ, floor);
    }

    /**
     * The text tool's blocks: centred along the line on {@code center}, read facing (awayX, awayZ) (its right is that
     * turned clockwise), standing or lying ({@code floor}). With {@code font} null the dot-matrix font at
     * {@code scale}, else the font's pixels (sized by the caller). What the server places and the editor previews.
     */
    public static List<BlockPos3i> placed(String text, int scale, int depth, BlockPos3i center, int awayX, int awayZ,
                                          boolean floor, Font font) {
        int rightX = -awayZ, rightZ = awayX;   // clockwise from above: north -> east, east -> south
        int widest = 0;
        for (String line : lines(text)) widest = Math.max(widest, font != null ? widthWithFont(line, font) : width(line));
        int half = font != null ? widest / 2 : widest * Math.max(1, scale) / 2;
        BlockPos3i origin = BlockPos3i.of(center.getX() - rightX * half, center.getY(), center.getZ() - rightZ * half);
        return font != null
            ? positionsFromPixels(pixelsWithFont(text, font), 1, depth, origin, rightX, rightZ, awayX, awayZ, floor)
            : positions(text, scale, depth, origin, rightX, rightZ, awayX, awayZ, floor);
    }

    /** Converts pre-rasterized {col, row} pixels into 3D block positions. */
    public static List<BlockPos3i> positionsFromPixels(List<int[]> pixels, int scale, int depth, BlockPos3i origin,
                                                       int rightX, int rightZ, int awayX, int awayZ, boolean floor) {
        int s = Math.max(1, scale), d = Math.max(1, depth);
        List<BlockPos3i> out = new ArrayList<BlockPos3i>();
        for (int[] px : pixels) {
            for (int a = 0; a < s; a++) {
                for (int b = 0; b < s; b++) {
                    int along = px[0] * s + a;   // to the right
                    int up = px[1] * s + b;      // up the letter
                    for (int k = 0; k < d; k++) {
                        int x = origin.getX() + rightX * along;
                        int z = origin.getZ() + rightZ * along;
                        int y = origin.getY();
                        if (floor) {
                            x += awayX * up;
                            z += awayZ * up;
                            y += k;
                        } else {
                            y += up;
                            x += awayX * k;
                            z += awayZ * k;
                        }
                        out.add(new BlockPos3i(x, y, z));
                    }
                }
            }
        }
        return out;
    }
}

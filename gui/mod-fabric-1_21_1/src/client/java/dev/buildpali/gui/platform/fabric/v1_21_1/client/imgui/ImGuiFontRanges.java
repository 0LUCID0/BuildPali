package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

import java.nio.charset.Charset;
import java.util.Arrays;

/**
 * Tracks BMP codepoints required by the ImGui font atlas and compiles contiguous
 * {@code [start, end, ..., 0]} range tables with baseline ASCII, UI symbols, Hangul Jamo,
 * and the 2,350 KS X 1001 common Hangul syllables pre-populated.
 */
public final class ImGuiFontRanges {

    private final IntOpenHashSet codepoints = new IntOpenHashSet(4096);

    public ImGuiFontRanges() {
        addRange(0x0020, 0x007E); // Basic Latin
        addRange(0x00A0, 0x00FF); // Latin-1 Supplement
        addRange(0x2000, 0x206F); // General Punctuation
        addRange(0x2190, 0x21FF); // Arrows
        addRange(0x25A0, 0x25FF); // Geometric Shapes
        addRange(0x2600, 0x26FF); // Miscellaneous Symbols
        addRange(0x3000, 0x303F); // CJK Symbols & Punctuation
        addRange(0x3131, 0x318E); // Hangul Compatibility Jamo
        addKsX1001Syllables();
    }

    private void addRange(int start, int end) {
        for (int cp = start; cp <= end; cp++) {
            codepoints.add(cp);
        }
    }

    private void addKsX1001Syllables() {
        Charset eucKr = Charset.forName("EUC-KR");
        byte[] pair = new byte[2];
        for (int lead = 0xB0; lead <= 0xC8; lead++) {
            pair[0] = (byte) lead;
            for (int trail = 0xA1; trail <= 0xFE; trail++) {
                pair[1] = (byte) trail;
                String decoded = new String(pair, eucKr);
                if (decoded.length() == 1) {
                    char ch = decoded.charAt(0);
                    if (ch >= 0xAC00 && ch <= 0xD7A3) {
                        codepoints.add(ch);
                    }
                }
            }
        }
    }

    /** Records any BMP glyphs from {@code text}; returns {@code true} if new glyphs were added. */
    public boolean recordText(CharSequence text) {
        if (text == null || text.isEmpty()) return false;
        boolean added = false;
        int len = text.length();
        for (int i = 0; i < len; i++) {
            char ch = text.charAt(i);
            if (ch < 0x20) continue;
            if (Character.isSurrogate(ch)) continue;
            if (codepoints.add(ch)) {
                added = true;
            }
        }
        return added;
    }

    public boolean contains(int codepoint) {
        return codepoints.contains(codepoint);
    }

    public int size() {
        return codepoints.size();
    }

    /** Builds ImGui-compatible zero-terminated {@code short[]} pairs of inclusive glyph ranges. */
    public short[] buildRangeArray() {
        int[] sorted = codepoints.toIntArray();
        Arrays.sort(sorted);
        if (sorted.length == 0) {
            return new short[]{0};
        }
        // Worst case: every glyph is its own range -> 2 shorts per glyph + 1 terminator.
        short[] scratch = new short[sorted.length * 2 + 1];
        int out = 0;
        int start = sorted[0];
        int prev = start;
        for (int i = 1; i < sorted.length; i++) {
            int cp = sorted[i];
            if (cp == prev + 1) {
                prev = cp;
            } else {
                scratch[out++] = (short) start;
                scratch[out++] = (short) prev;
                start = cp;
                prev = cp;
            }
        }
        scratch[out++] = (short) start;
        scratch[out++] = (short) prev;
        scratch[out++] = 0;
        return Arrays.copyOf(scratch, out);
    }
}

package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that text seen at runtime adds extended Hangul glyph ranges to the ImGui font and that adjacent ranges
 * merge.
 */
class ImGuiFontRangesTest {

    @Test
    void prebakesAsciiSymbolsAnd2350KsX1001HangulSyllables() {
        ImGuiFontRanges ranges = new ImGuiFontRanges();
        assertTrue(ranges.contains('A'));
        assertTrue(ranges.contains('가'));
        assertTrue(ranges.contains('히'));
        assertTrue(ranges.contains('\u2190'));
        assertTrue(ranges.contains('\u3131'));
        // Verify all 2350 KS X 1001 syllables are included
        int hangulCount = 0;
        for (int cp = 0xAC00; cp <= 0xD7A3; cp++) {
            if (ranges.contains(cp)) hangulCount++;
        }
        assertEquals(2350, hangulCount);
    }

    @Test
    void recordTextDetectsExtendedHangulAndMergesContiguousRanges() {
        ImGuiFontRanges ranges = new ImGuiFontRanges();
        // Rare Hangul syllable outside KS X 1001 (e.g., '뷁' U+BDC1)
        assertFalse(ranges.contains('뷁'));
        assertTrue(ranges.recordText("테스트뷁"));
        assertTrue(ranges.contains('뷁'));
        // Second call with already-baked text does not mark dirty
        assertFalse(ranges.recordText("테스트뷁"));

        short[] table = ranges.buildRangeArray();
        assertTrue(table.length >= 3);
        assertEquals(0, table[table.length - 1]);
        assertEquals(1, table.length % 2);
        // Contiguous ASCII ' '..'~' should be collapsed into a single range pair
        boolean foundAsciiRange = false;
        for (int i = 0; i + 1 < table.length; i += 2) {
            int lo = table[i] & 0xFFFF;
            int hi = table[i + 1] & 0xFFFF;
            assertTrue(lo <= hi);
            if (lo <= 0x0020 && hi >= 0x007E) {
                foundAsciiRange = true;
            }
        }
        assertTrue(foundAsciiRange);
    }
}

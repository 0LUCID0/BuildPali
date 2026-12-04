package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins the block font's letter shapes and how text is laid out standing or flat, scaled, and thickened away from the reader.
 */
class BlockTextTest {

    @Test
    @DisplayName("width counts five columns a letter and one between letters")
    void width() {
        assertEquals(0, BlockText.width(""));
        assertEquals(5, BlockText.width("A"));
        assertEquals(11, BlockText.width("AB"));
    }

    @Test
    @DisplayName("'I' lights a full middle column with serifs top and bottom")
    void letterI() {
        List<int[]> px = BlockText.pixels("I");
        assertEquals(11, px.size());
        Set<String> at = new HashSet<String>();
        for (int[] p : px) at.add(p[0] + "," + p[1]);
        for (int row = 0; row < 7; row++) assertTrue(at.contains("2," + row), "middle column, row " + row);
        assertTrue(at.contains("1,6") && at.contains("3,6"), "top serif");
        assertTrue(at.contains("1,0") && at.contains("3,0"), "bottom serif");
    }

    @Test
    @DisplayName("characters outside ASCII draw as '?'")
    void unknownIsQuestionMark() {
        assertEquals(BlockText.pixels("?").size(), BlockText.pixels("한").size());
    }

    @Test
    @DisplayName("standing text runs right, rises up, and gets thicker going away")
    void standing() {
        BlockPos3i o = new BlockPos3i(10, 64, 20);
        // reader looks north (-z): right is east (+x)
        List<BlockPos3i> one = BlockText.positions("I", 1, 1, o, 1, 0, 0, -1, false);
        assertEquals(11, one.size());
        assertTrue(one.contains(new BlockPos3i(12, 64, 20)), "bottom of the stem");
        assertTrue(one.contains(new BlockPos3i(12, 70, 20)), "top of the stem");
        for (BlockPos3i p : one) assertEquals(20, p.getZ());
        List<BlockPos3i> thick = BlockText.positions("I", 1, 2, o, 1, 0, 0, -1, false);
        assertEquals(22, thick.size());
        assertTrue(thick.contains(new BlockPos3i(12, 64, 19)), "the second layer is behind, away from the reader");
    }

    @Test
    @DisplayName("scale 2 makes every pixel a 2x2 square")
    void scale() {
        assertEquals(44, BlockText.positions("I", 2, 1, new BlockPos3i(0, 0, 0), 1, 0, 0, -1, false).size());
    }

    @Test
    @DisplayName("floor text lies flat, its top pointing away from the reader")
    void floor() {
        BlockPos3i o = new BlockPos3i(0, 64, 0);
        List<BlockPos3i> flat = BlockText.positions("I", 1, 1, o, 1, 0, 0, -1, true);
        for (BlockPos3i p : flat) assertEquals(64, p.getY());
        assertTrue(flat.contains(new BlockPos3i(2, 64, -6)), "top of the stem is 6 blocks away");
    }

    @Test
    @DisplayName("the first line sits above the second")
    void twoLines() {
        List<int[]> px = BlockText.pixels("I\nI");
        assertEquals(22, px.size());
        int top = 0;
        for (int[] p : px) top = Math.max(top, p[1]);
        assertEquals(7 + BlockText.LINE_GAP + 6, top);
    }

    @Test
    @DisplayName("AWT font rasterization produces non-empty pixels and positive width")
    void awtFontRasterization() {
        java.awt.Font f = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14);
        assertTrue(BlockText.widthWithFont("AB", f) > 0);
        List<int[]> px = BlockText.pixelsWithFont("AB", f);
        assertFalse(px.isEmpty());
        List<BlockPos3i> blocks = BlockText.positionsFromPixels(px, 1, 2, new BlockPos3i(0, 64, 0), 1, 0, 0, -1, false);
        assertEquals(px.size() * 2, blocks.size());
    }
}

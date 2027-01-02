package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.command.worldedit.selection.TerrainSelectionCommand;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the raise operation over a selection's box: even strength, the edge fade, and the full height searched. */
class TerrainRaiseTest {

    private final Map<BlockPos3i, Block> world = new HashMap<>();

    private final TerrainCells cells = new TerrainCells() {
        @Override public Block get(BlockPos3i pos) { return world.get(pos); }
        @Override public void set(BlockPos3i pos, Block block) { if (block == null) world.remove(pos); else world.put(pos, block); }
        @Override public boolean inBounds(BlockPos3i pos) { return true; }
    };

    /** Flat ground at y 60 over x, z 0..8. */
    private void flat() {
        world.clear();
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++)
            for (int y = 55; y <= 60; y++) world.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:stone"));
    }

    private int top(int x, int z) {
        for (int y = 120; y >= 0; y--) if (world.containsKey(BlockPos3i.of(x, y, z))) return y;
        return -1;
    }

    @Test
    void theEdgeFadesTheStrengthOverItsColumns() {
        assertEquals(1.0, TerrainArea.edgeWeight(0, 0));
        assertEquals(1.0 / 3, TerrainArea.edgeWeight(0, 2), 1e-9);
        assertEquals(2.0 / 3, TerrainArea.edgeWeight(1, 2), 1e-9);
        assertEquals(1.0, TerrainArea.edgeWeight(2, 2));
    }

    @Test
    void raiseOverABoxIsEvenWithoutAnEdge() {
        flat();
        int changed = TerrainRaise.apply(TerrainArea.box(0, 50, 0, 8, 100, 8, 0), cells, 4);
        assertEquals(81 * 4, changed);
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) assertEquals(64, top(x, z));
    }

    @Test
    void anEdgeRampsTheGroundUpFromTheBorder() {
        flat();
        TerrainRaise.apply(TerrainArea.box(0, 50, 0, 8, 100, 8, 2), cells, 6);
        assertEquals(62, top(0, 4), "border column: a third of 6");
        assertEquals(64, top(1, 4), "next column: two thirds");
        assertEquals(66, top(4, 4), "inside: full");
        assertEquals(62, top(0, 0), "a corner is a border column");
    }

    @Test
    void theSelectionSearchesItsWholeHeight() {
        flat();
        for (int y = 61; y <= 90; y++) world.put(BlockPos3i.of(3, y, 3), new SimpleBlock("minecraft:dirt"));   // a tall pillar
        TerrainRaise.apply(TerrainArea.box(3, 50, 3, 3, 100, 3, 0), cells, -5);
        assertEquals(85, top(3, 3), "the pillar's top, 30 blocks above the ground, was found and lowered");
    }

    @Test
    void theEngineLineTakesNumbersThenAPattern() {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(new TerrainSelectionCommand().getPatternString());
        assertTrue(p.matcher("terrain raise -2 3").matches());
        assertTrue(p.matcher("terrain scatter 0.125 0 50%poppy,50%dandelion").matches());
        assertTrue(p.matcher("terrain fillgaps").matches());
        java.util.regex.Matcher m = p.matcher("terrain layer 4 50%stone");
        assertTrue(m.matches());
        assertEquals(" 4", m.group(2));
        assertEquals("50%stone", m.group(3));
        assertFalse(p.matcher("terrain smooth 2").matches());
    }
}

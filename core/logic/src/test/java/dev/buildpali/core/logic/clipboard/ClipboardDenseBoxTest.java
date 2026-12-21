package dev.buildpali.core.logic.clipboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Pins that a clipboard with a dense box holds the same cells as one without, and the section walk visits each once. */
class ClipboardDenseBoxTest {

    private static final int W = 21, H = 18, D = 35;

    /** The same cells in a dense clipboard and a plain one: a pattern with holes, one overwrite, one cell outside. */
    private static ClipboardImpl[] both() {
        ClipboardImpl dense = new ClipboardImpl(new ClipboardMetadataImpl(), BlockPos3i.of(5, 6, 7), BlockPos3i.of(W, H, D));
        ClipboardImpl plain = new ClipboardImpl(new ClipboardMetadataImpl(), BlockPos3i.of(5, 6, 7));
        String[] ids = {"minecraft:stone", "minecraft:dirt", "minecraft:air"};
        for (int x = 0; x < W; x++) for (int y = 0; y < H; y++) for (int z = 0; z < D; z++) {
            if ((x * 7 + y * 3 + z) % 11 == 0) continue;
            for (ClipboardImpl c : new ClipboardImpl[]{dense, plain}) {
                c.set(BlockPos3i.of(x, y, z), SimpleBlock.of(ids[(x + y + z) % 3]), null);
            }
        }
        for (ClipboardImpl c : new ClipboardImpl[]{dense, plain}) {
            c.set(BlockPos3i.of(1, 1, 1), SimpleBlock.of("minecraft:gold_block"), null);
            c.set(BlockPos3i.of(-3, 40, 2), SimpleBlock.of("minecraft:glass"), null);
        }
        return new ClipboardImpl[]{dense, plain};
    }

    private static Map<BlockPos3i, String> cells(ClipboardImpl c) {
        Map<BlockPos3i, String> out = new HashMap<>();
        c.streamBlocks().forEach(e -> out.put(e.position(), e.block().getId()));
        return out;
    }

    @Test
    void aDenseBoxHoldsTheSameCellsBoundsAndCount() {
        ClipboardImpl[] c = both();
        assertEquals(cells(c[1]), cells(c[0]));
        assertEquals(c[1].getBlockCount(), c[0].getBlockCount());
        ClipboardBounds a = c[0].getBounds(), b = c[1].getBounds();
        assertEquals(b.getMin(), a.getMin());
        assertEquals(b.getMax(), a.getMax());
        assertEquals(cells(c[0]), cells((ClipboardImpl) c[0].withOrigin(BlockPos3i.of(0, 0, 0))));
    }

    @Test
    void theSectionWalkVisitsEveryCellOnceAtItsShiftedPlace() {
        ClipboardImpl dense = both()[0];
        int sx = -9, sy = 61, sz = 30;   // a shift that puts the box across section edges
        Map<BlockPos3i, String> seen = new HashMap<>();
        int[] visits = {0};
        dense.forEachBySection(sx, sy, sz, (x, y, z, block, data) -> {
            visits[0]++;
            seen.put(BlockPos3i.of(x - sx, y - sy, z - sz), block.getId());
        });
        assertEquals(dense.getBlockCount(), visits[0]);
        assertEquals(cells(dense), seen);
    }

    @Test
    void theSectionWalkGoesOneSectionAtATime() {
        ClipboardImpl dense = both()[0];
        long[] last = {Long.MIN_VALUE};
        java.util.Set<Long> done = new java.util.HashSet<>();
        dense.forEachBySection(-9, 61, 30, (x, y, z, block, data) -> {
            if (y > 61 + H || x < -9) return;   // the cell outside the box comes last, in its own place
            long section = ((long) (x >> 4) << 40) ^ ((long) (y >> 4) << 20) ^ (z >> 4);
            if (section != last[0]) {
                assertTrue(done.add(section), "a section came back after another one");
                last[0] = section;
            }
        });
    }
}

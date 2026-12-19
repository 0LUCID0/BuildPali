package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.RandomPattern;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link RandomFillStreamer}: a column holds every cell of the box inside it in the sequential path's
 * order, each with the block {@link RandomPattern#apply} picks there, and only distinct fixed blocks are streamed.
 */
class RandomFillStreamerTest {

    private static final SimpleBlock STONE = SimpleBlock.of("minecraft:stone");
    private static final SimpleBlock COBBLE = SimpleBlock.of("minecraft:cobblestone");
    private static final SimpleBlock DIRT = SimpleBlock.of("minecraft:dirt");

    @Test
    void columnMatchesThePatternCellByCell() {
        RandomPattern pattern = new RandomPattern(Arrays.asList(STONE, COBBLE, DIRT));
        long seed = 0x5EEDL;
        SessionPatternContext ctx = SessionPatternContext.of(null, "test", seed);
        int[] ids = {GlobalBlockPalette.getOrCreateId(STONE), GlobalBlockPalette.getOrCreateId(COBBLE),
            GlobalBlockPalette.getOrCreateId(DIRT)};
        // An unaligned box: the column at cx=1, cz=-1 covers x 16..20 and z -16..-3.
        RandomFillStreamer.Column column = RandomFillStreamer.column(pattern, seed, ids, 1, -1,
            -3, 60, -20, 20, 70, -3);
        assertEquals(5 * 11 * 14, column.positions.length);
        int k = 0;
        for (int y = 60; y <= 70; y++) {
            for (int z = -16; z <= -3; z++) {
                for (int x = 16; x <= 20; x++) {
                    assertEquals(PackedPos.pack(x, y, z), column.positions[k]);
                    int expected = GlobalBlockPalette.getOrCreateId(pattern.apply(ctx, new BlockPos3i(x, y, z), null));
                    assertEquals(expected, column.ids[k], "cell " + x + "," + y + "," + z);
                    k++;
                }
            }
        }
    }

    @Test
    void streamsOnlyDistinctFixedBlocks() {
        assertTrue(RandomFillStreamer.handles(new RandomPattern(Arrays.asList(STONE, COBBLE))));
        assertFalse(RandomFillStreamer.handles(new RandomPattern(Arrays.asList(STONE))));
        assertFalse(RandomFillStreamer.handles(new RandomPattern(Arrays.asList(STONE, SimpleBlock.of("minecraft:stone")))));
        assertFalse(RandomFillStreamer.handles(STONE));
    }
}

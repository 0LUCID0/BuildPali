package dev.buildpali.api.io;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks the default {@link WorldAccess#fillBox} contract on empty, null, and inclusive boxes. */
class WorldAccessFillBoxTest {

    @Test
    void defaultFillBoxWritesEveryCoordinateAndIgnoresEmptyOrNull() {
        final Set<BlockPos3i> written = new LinkedHashSet<BlockPos3i>();
        WorldAccess world = new WorldAccess() {
            @Override public Block getBlock(BlockPos3i pos) { return null; }
            @Override public void setBlock(BlockPos3i pos, Block block) { written.add(pos); }
            @Override public String getWorldName() { return "test"; }
            @Override public void flush() {}
        };
        Block stone = SimpleBlock.of("minecraft:stone");

        assertEquals(0, world.fillBox(5, 10, 5, 4, 10, 5, stone));
        assertEquals(0, world.fillBox(0, 0, 0, 1, 1, 1, null));
        assertEquals(0, written.size());

        int count = world.fillBox(-1, 64, 2, 1, 65, 3, stone);
        assertEquals(3 * 2 * 2, count);
        assertEquals(12, written.size());
    }
}

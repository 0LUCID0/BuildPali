package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that extracting an object centres its pivot and baking it back after an offset puts each block at the moved spot.
 */
public class VoxelObjectTest {

    @Test
    public void testExtractorAndBaker() {
        Block stone = SimpleBlock.of("minecraft:stone");
        BlockPos3i p1 = new BlockPos3i(10, 20, 30);
        BlockPos3i p2 = new BlockPos3i(20, 20, 30);

        Map<BlockPos3i, ClipboardBlockEntry> absBlocks = new HashMap<>();
        absBlocks.put(p1, new ClipboardBlockEntry(p1, stone));
        absBlocks.put(p2, new ClipboardBlockEntry(p2, stone));

        // Extract
        VoxelObject obj = VoxelObjectExtractor.extract("TestObject", absBlocks, p1, p2);
        assertNotNull(obj);
        assertEquals("TestObject", obj.name());

        // Pivot center: (15, 20, 30)
        assertEquals(HalfBlockPos.of(new BlockPos3i(15, 20, 30)), obj.pivot());
        assertEquals(2, obj.blockCount());

        // Relative positions: (-5, 0, 0) and (5, 0, 0)
        assertTrue(obj.blocks().containsKey(new BlockPos3i(-5, 0, 0)));
        assertTrue(obj.blocks().containsKey(new BlockPos3i(5, 0, 0)));

        // Transform: offset +10 on X
        Transform3d transform = Transform3d.identity().translated(10, 0, 0);
        VoxelObject transformedObj = obj.withTransform(transform);

        // Bake
        Map<BlockPos3i, ClipboardBlockEntry> baked = VoxelObjectBaker.bake(transformedObj).blocks();
        assertEquals(2, baked.size());

        // New pivot is (25, 20, 30). Relative (-5, 0, 0) => (20, 20, 30), Relative (5, 0, 0) => (30, 20, 30)
        assertTrue(baked.containsKey(new BlockPos3i(20, 20, 30)));
        assertTrue(baked.containsKey(new BlockPos3i(30, 20, 30)));
    }
}

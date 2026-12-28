package dev.buildpali.core.logic.clipboard;
import java.util.Collections;
import java.util.List;
import java.util.Map;


import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ClipboardImpl.
 */
class ClipboardImplTest {

    private ClipboardImpl clipboard;
    private Block testBlock;

    @BeforeEach
    void setUp() {
        ClipboardMetadataImpl metadata = new ClipboardMetadataImpl();
        metadata.setCreator("TestAuthor");
        metadata.setName("Test Clipboard");
        metadata.setBlockCount(0);

        clipboard = new ClipboardImpl(metadata);

        testBlock = new Block() {
            @Override public String getId() { return "test:block"; }
            @Override public Map<String, String> getProperties() { return Collections.emptyMap(); }
            @Override public Block withProperty(String name, String value) { return this; }
            @Override public String toString() { return "TestBlock"; }
        };
    }

    @Test
    void testSetAndGetBlock() {
        BlockPos3i pos = new BlockPos3i(0, 0, 0);
        // ClipboardImpl API: set(pos, block, entityData)
        clipboard.set(pos, testBlock, null);

        // Read back via streamBlocks()
        Block retrieved = clipboard.streamBlocks()
                .map(ClipboardBlockEntry::block)
                .filter(Objects::nonNull)
                .filter(b -> b.getId().equals(testBlock.getId()))
                .findFirst().orElse(null);

        assertNotNull(retrieved, "Block should be stored");
        assertEquals(testBlock.getId(), retrieved.getId(), "Retrieved block should match");
    }

    @Test
    void testOrigin() {
        BlockPos3i origin = new BlockPos3i(5, 5, 5);
        // withOrigin returns a new Clipboard with changed origin
        clipboard = (ClipboardImpl) clipboard.withOrigin(origin);

        assertEquals(origin, clipboard.getOrigin(), "Origin should be set correctly");
    }

    @Test
    void testBounds() {
        BlockPos3i pos1 = new BlockPos3i(0, 0, 0);
        BlockPos3i pos2 = new BlockPos3i(2, 2, 2);

        clipboard.set(pos1, testBlock, null);
        clipboard.set(pos2, testBlock, null);

        ClipboardBounds bounds = clipboard.getBounds();
        assertNotNull(bounds, "Bounds should not be null");

        BlockPos3i min = bounds.getMin();
        BlockPos3i max = bounds.getMax();

        assertTrue(min.getX() <= pos1.getX() && max.getX() >= pos1.getX());
        assertTrue(min.getY() <= pos1.getY() && max.getY() >= pos1.getY());
        assertTrue(min.getZ() <= pos1.getZ() && max.getZ() >= pos1.getZ());

        assertTrue(min.getX() <= pos2.getX() && max.getX() >= pos2.getX());
        assertTrue(min.getY() <= pos2.getY() && max.getY() >= pos2.getY());
        assertTrue(min.getZ() <= pos2.getZ() && max.getZ() >= pos2.getZ());
    }

    @Test
    void testMetadata() {
        assertEquals("TestAuthor", clipboard.getMetadata().getCreator(), "Author should match");
        assertEquals("Test Clipboard", clipboard.getMetadata().getName(), "Description should match");
    }

    @Test
    void testStreamBlocks() {
        clipboard.set(new BlockPos3i(0, 0, 0), testBlock, null);
        clipboard.set(new BlockPos3i(1, 0, 0), testBlock, null);

        long count = clipboard.streamBlocks().count();
        assertEquals(2, count, "Should have 2 blocks");
    }

    @Test
    void aNewOriginKeepsTheEntities() {
        clipboard.setEntities(Collections.singletonList(new ClipboardEntity(1.5, 0, 2.5, "stand")));
        ClipboardImpl moved = (ClipboardImpl) clipboard.withOrigin(new BlockPos3i(5, 5, 5));

        assertEquals(1, moved.entities().size());
        assertEquals("stand", moved.entities().get(0).data);
    }
}

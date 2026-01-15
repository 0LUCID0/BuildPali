package dev.buildpali.core.logic.clipboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for PalettedBlockStorage.
 */
class PalettedBlockStorageTest {

    @Test
    @DisplayName("Basic set and get operations work correctly")
    void testBasicSetGet() {
        PalettedBlockStorage storage = new PalettedBlockStorage(100);
        
        // Initially all blocks should be 0 (Air)
        for (int i = 0; i < 100; i++) {
            assertEquals(0, storage.getBlock(i), "Initial value should be 0");
        }
        
        // Set some blocks
        storage.setBlock(0, 1);   // Stone
        storage.setBlock(50, 2);  // Grass
        storage.setBlock(99, 3); // Dirt
        
        assertEquals(1, storage.getBlock(0));
        assertEquals(2, storage.getBlock(50));
        assertEquals(3, storage.getBlock(99));
        
        // Other blocks should still be 0
        assertEquals(0, storage.getBlock(1));
        assertEquals(0, storage.getBlock(49));
    }

    @Test
    @DisplayName("Palette grows correctly as new block types are added")
    void testPaletteGrowth() {
        PalettedBlockStorage storage = new PalettedBlockStorage(1000);
        
        // Initially: palette = [0], bitsPerBlock = 1
        assertEquals(1, storage.getPaletteSize());
        assertEquals(1, storage.getBitsPerBlock());
        
        // Add 1 more type -> palette = [0, 1], still 1 bit (can store 0 and 1)
        storage.setBlock(0, 1);
        assertEquals(2, storage.getPaletteSize());
        assertEquals(1, storage.getBitsPerBlock());
        
        // Add 1 more type -> palette = [0, 1, 2], needs 2 bits
        storage.setBlock(1, 2);
        assertEquals(3, storage.getPaletteSize());
        assertEquals(2, storage.getBitsPerBlock());
        
        // Add 1 more -> palette = 4, still 2 bits
        storage.setBlock(2, 3);
        assertEquals(4, storage.getPaletteSize());
        assertEquals(2, storage.getBitsPerBlock());
        
        // Add 1 more -> palette = 5, needs 3 bits
        storage.setBlock(3, 4);
        assertEquals(5, storage.getPaletteSize());
        assertEquals(3, storage.getBitsPerBlock());
    }

    @Test
    @DisplayName("Data integrity preserved during resize")
    void testResizePreservesData() {
        PalettedBlockStorage storage = new PalettedBlockStorage(100);
        
        // Set initial data with 2 block types
        for (int i = 0; i < 50; i++) {
            storage.setBlock(i, 1);
        }
        for (int i = 50; i < 100; i++) {
            storage.setBlock(i, 0);
        }
        
        // Verify before resize
        for (int i = 0; i < 50; i++) {
            assertEquals(1, storage.getBlock(i), "Before resize, index " + i);
        }
        
        // Add more block types to trigger resize
        storage.setBlock(0, 2);  // triggers resize to 2 bits
        storage.setBlock(1, 3);  // palette now 4
        storage.setBlock(2, 4);  // triggers resize to 3 bits
        storage.setBlock(3, 5);  // palette now 6
        storage.setBlock(4, 6);
        storage.setBlock(5, 7);
        storage.setBlock(6, 8);  // triggers resize to 4 bits
        
        // Verify new values
        assertEquals(2, storage.getBlock(0));
        assertEquals(3, storage.getBlock(1));
        assertEquals(4, storage.getBlock(2));
        assertEquals(5, storage.getBlock(3));
        assertEquals(6, storage.getBlock(4));
        assertEquals(7, storage.getBlock(5));
        assertEquals(8, storage.getBlock(6));
        
        // Verify old data preserved
        for (int i = 7; i < 50; i++) {
            assertEquals(1, storage.getBlock(i), "After resize, index " + i);
        }
        for (int i = 50; i < 100; i++) {
            assertEquals(0, storage.getBlock(i), "After resize, index " + i);
        }
    }

    @Test
    @DisplayName("Large storage with many block types")
    void testLargeStorage() {
        int size = 1_000_000; // 1 million blocks
        PalettedBlockStorage storage = new PalettedBlockStorage(size);
        
        Random random = new Random(42); // Fixed seed for reproducibility
        int[] expected = new int[size];
        
        // Use 100 different block types (needs 7 bits)
        for (int i = 0; i < size; i++) {
            int blockId = random.nextInt(100);
            expected[i] = blockId;
            storage.setBlock(i, blockId);
        }
        
        // Verify all values
        for (int i = 0; i < size; i++) {
            assertEquals(expected[i], storage.getBlock(i), "Mismatch at index " + i);
        }
        
        // Verify compression
        assertEquals(100, storage.getPaletteSize());
        assertEquals(7, storage.getBitsPerBlock()); // ceil(log2(100)) = 7
        
        System.out.println("Large storage test: " + storage);
        System.out.printf("Memory: %.2f MB (compression: %.2fx)%n", 
            storage.getMemoryUsage() / 1024.0 / 1024.0,
            storage.getCompressionRatio());
    }

    @Test
    @DisplayName("Fill operation works correctly")
    void testFill() {
        PalettedBlockStorage storage = new PalettedBlockStorage(1000);
        
        // Set some random values first
        storage.setBlock(100, 1);
        storage.setBlock(200, 2);
        storage.setBlock(300, 3);
        
        // Fill with a specific value
        storage.fill(42);
        
        // All values should be 42
        for (int i = 0; i < 1000; i++) {
            assertEquals(42, storage.getBlock(i), "All should be 42 after fill");
        }
    }

    @Test
    @DisplayName("Compact removes unused palette entries")
    void testCompact() {
        PalettedBlockStorage storage = new PalettedBlockStorage(100);
        
        // Add many block types
        for (int i = 0; i < 50; i++) {
            storage.setBlock(i, i + 1);
        }
        assertEquals(51, storage.getPaletteSize()); // 0 + 1..50
        
        // Now overwrite everything with just 2 types (plus 0 which is initial)
        for (int i = 0; i < 50; i++) {
            storage.setBlock(i, 1);
        }
        for (int i = 50; i < 100; i++) {
            storage.setBlock(i, 2);
        }
        
        // Palette still has 51 entries
        assertEquals(51, storage.getPaletteSize());
        
        // Compact should reduce to 2 (only 1 and 2 are actually used, 0 is not used)
        PalettedBlockStorage compacted = storage.compact();
        assertEquals(2, compacted.getPaletteSize());
        assertEquals(1, compacted.getBitsPerBlock());

        // Verify data integrity
        for (int i = 0; i < 50; i++) {
            assertEquals(1, compacted.getBlock(i));
        }
        for (int i = 50; i < 100; i++) {
            assertEquals(2, compacted.getBlock(i));
        }
    }

    @Test
    @DisplayName("Serialization and deserialization")
    void testSerialization() {
        PalettedBlockStorage original = new PalettedBlockStorage(1000);
        
        // Set varied data
        for (int i = 0; i < 1000; i++) {
            original.setBlock(i, i % 16);
        }
        
        // Get serializable data
        List<Integer> palette = original.getPalette();
        long[] data = original.getData();
        int size = original.getSize();
        
        // Create new storage from serialized data
        PalettedBlockStorage restored = new PalettedBlockStorage(size, palette, data);
        
        // Verify all values match
        for (int i = 0; i < 1000; i++) {
            assertEquals(original.getBlock(i), restored.getBlock(i), 
                "Mismatch at index " + i);
        }
        
        assertEquals(original.getPaletteSize(), restored.getPaletteSize());
        assertEquals(original.getBitsPerBlock(), restored.getBitsPerBlock());
    }

    @Test
    @DisplayName("Boundary conditions for bit packing")
    void testBitPackingBoundaries() {
        // Test at long boundaries
        PalettedBlockStorage storage = new PalettedBlockStorage(128);
        
        // With 4 bits per block, 16 blocks fit in one long
        // So we're testing across multiple longs
        for (int i = 0; i < 16; i++) {
            storage.setBlock(i, i + 1); // Creates palette of size 17
        }
        
        // Access blocks at long boundaries
        assertEquals(1, storage.getBlock(0));   // First in long 0
        assertEquals(16, storage.getBlock(15)); // Last in long 0 (with 4-bit packing)
        
        // Verify all values
        for (int i = 0; i < 16; i++) {
            assertEquals(i + 1, storage.getBlock(i));
        }
    }

    @Test
    @DisplayName("Index out of bounds throws exception")
    void testBoundsChecking() {
        PalettedBlockStorage storage = new PalettedBlockStorage(100);
        
        assertThrows(IndexOutOfBoundsException.class, () -> storage.getBlock(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.getBlock(100));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.setBlock(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.setBlock(100, 0));
    }

    @Test
    @DisplayName("Same global ID maps to same local ID")
    void testDuplicateGlobalIds() {
        PalettedBlockStorage storage = new PalettedBlockStorage(100);
        
        // Set same global ID at multiple positions
        storage.setBlock(0, 42);
        storage.setBlock(50, 42);
        storage.setBlock(99, 42);
        
        // Palette should only have 2 entries (0 and 42)
        assertEquals(2, storage.getPaletteSize());
        
        // All positions should return 42
        assertEquals(42, storage.getBlock(0));
        assertEquals(42, storage.getBlock(50));
        assertEquals(42, storage.getBlock(99));
    }

    @Test
    @DisplayName("Stress test with maximum bits per block")
    void testHighBitCount() {
        PalettedBlockStorage storage = new PalettedBlockStorage(1000);
        
        // Add 256 different block types (needs 8 bits)
        for (int i = 0; i < 256; i++) {
            storage.setBlock(i, i + 1);
        }
        
        assertEquals(257, storage.getPaletteSize()); // 0 + 1..256
        assertEquals(9, storage.getBitsPerBlock()); // ceil(log2(257)) = 9
        
        // Verify values
        for (int i = 0; i < 256; i++) {
            assertEquals(i + 1, storage.getBlock(i));
        }
        
        // Remaining should be 0
        for (int i = 256; i < 1000; i++) {
            assertEquals(0, storage.getBlock(i));
        }
    }
}


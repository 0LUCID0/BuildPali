package dev.buildpali.core.logic.clipboard.schematic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for SchematicWriter and SchematicReader.
 */
class SchematicIOTest {

    @TempDir
    Path tempDir;

    private SchematicWriter writer;
    private SchematicReader reader;

    @BeforeEach
    void setUp() {
        writer = new SchematicWriter();
        reader = new SchematicReader();
    }

    // ========================================================================
    // SchematicFormat Tests
    // ========================================================================

    @Test
    @DisplayName("SchematicFormat validates file extensions")
    void testFileExtensions() {
        assertTrue(SchematicFormat.hasValidExtension("test.schem"));
        assertTrue(SchematicFormat.hasValidExtension("test.schematic"));
        assertTrue(SchematicFormat.hasValidExtension("TEST.SCHEM"));

        assertFalse(SchematicFormat.hasValidExtension("test.txt"));
        assertFalse(SchematicFormat.hasValidExtension("test"));
        assertFalse(SchematicFormat.hasValidExtension(null));
    }

    @Test
    @DisplayName("SchematicFormat ensures extension")
    void testEnsureExtension() {
        assertEquals("test.schem", SchematicFormat.ensureExtension("test"));
        assertEquals("test.schem", SchematicFormat.ensureExtension("test.schem"));
        assertEquals("test.schematic", SchematicFormat.ensureExtension("test.schematic"));
    }

    @Test
    @DisplayName("Block index calculation")
    void testBlockIndex() {
        int width = 10, length = 10;

        // (0,0,0) should be index 0
        assertEquals(0, SchematicFormat.getBlockIndex(0, 0, 0, width, length));

        // (1,0,0) should be index 1
        assertEquals(1, SchematicFormat.getBlockIndex(1, 0, 0, width, length));

        // (0,0,1) should be index 10 (width)
        assertEquals(10, SchematicFormat.getBlockIndex(0, 0, 1, width, length));

        // (0,1,0) should be index 100 (width * length)
        assertEquals(100, SchematicFormat.getBlockIndex(0, 1, 0, width, length));
    }

    @Test
    @DisplayName("Coordinate calculation from index")
    void testCoordinatesFromIndex() {
        int width = 10, length = 10;

        int[] coords = SchematicFormat.getCoordinates(0, width, length);
        assertArrayEquals(new int[]{0, 0, 0}, coords);

        coords = SchematicFormat.getCoordinates(1, width, length);
        assertArrayEquals(new int[]{1, 0, 0}, coords);

        coords = SchematicFormat.getCoordinates(10, width, length);
        assertArrayEquals(new int[]{0, 0, 1}, coords);

        coords = SchematicFormat.getCoordinates(100, width, length);
        assertArrayEquals(new int[]{0, 1, 0}, coords);
    }

    // ========================================================================
    // Write and Read Round-trip Tests
    // ========================================================================

    @Test
    @DisplayName("Write and read simple schematic")
    void testWriteReadSimple() throws IOException {
        // Create test clipboard
        TestClipboard clipboard = new TestClipboard(3, 3, 3);
        clipboard.setBlock(0, 0, 0, "minecraft:stone");
        clipboard.setBlock(1, 1, 1, "minecraft:dirt");
        clipboard.setBlock(2, 2, 2, "minecraft:oak_log");

        // Write to memory
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            writer.write(clipboard, gzos);
        }

        // Read back
        ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray());
        try (GZIPInputStream gzis = new GZIPInputStream(bais)) {
            SchematicReader.SchematicData loaded = reader.read(gzis);

            assertEquals(3, loaded.getWidth());
            assertEquals(3, loaded.getHeight());
            assertEquals(3, loaded.getLength());

            assertEquals("minecraft:stone", loaded.getBlock(0, 0, 0));
            assertEquals("minecraft:dirt", loaded.getBlock(1, 1, 1));
            assertEquals("minecraft:oak_log", loaded.getBlock(2, 2, 2));

            // Unset positions should be air
            assertEquals("minecraft:air", loaded.getBlock(0, 0, 1));
        }
    }

    @Test
    @DisplayName("Write and read schematic with block states")
    void testBlockStates() throws IOException {
        TestClipboard clipboard = new TestClipboard(2, 2, 2);
        clipboard.setBlock(0, 0, 0, "minecraft:oak_stairs[facing=north,half=bottom,shape=straight]");
        clipboard.setBlock(1, 0, 0, "minecraft:oak_stairs[facing=south,half=top,shape=straight]");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            writer.write(clipboard, gzos);
        }

        ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray());
        try (GZIPInputStream gzis = new GZIPInputStream(bais)) {
            SchematicReader.SchematicData loaded = reader.read(gzis);

            assertEquals("minecraft:oak_stairs[facing=north,half=bottom,shape=straight]",
                loaded.getBlock(0, 0, 0));
            assertEquals("minecraft:oak_stairs[facing=south,half=top,shape=straight]",
                loaded.getBlock(1, 0, 0));
        }
    }

    @Test
    @DisplayName("Write and read to file")
    void testFileIO() throws IOException {
        File schematicFile = tempDir.resolve("test.schem").toFile();

        TestClipboard clipboard = new TestClipboard(5, 5, 5);
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                clipboard.setBlock(x, 0, z, "minecraft:stone");
            }
        }
        clipboard.setBlock(2, 1, 2, "minecraft:diamond_block");

        writer.setName("Test Schematic")
              .setAuthor("BuildPali")
              .save(clipboard, schematicFile);

        assertTrue(schematicFile.exists());
        assertTrue(schematicFile.length() > 0);

        SchematicReader.SchematicData loaded = reader.load(schematicFile);

        assertEquals(5, loaded.getWidth());
        assertEquals(5, loaded.getHeight());
        assertEquals(5, loaded.getLength());
        assertEquals("Test Schematic", loaded.getName());
        assertEquals("BuildPali", loaded.getAuthor());
        assertEquals("minecraft:diamond_block", loaded.getBlock(2, 1, 2));
    }

    @Test
    @DisplayName("Large schematic palette handling")
    void testLargePalette() throws IOException {
        TestClipboard clipboard = new TestClipboard(10, 10, 10);

        // Use many different block types
        String[] blocks = {
            "minecraft:stone", "minecraft:dirt", "minecraft:grass_block",
            "minecraft:sand", "minecraft:gravel", "minecraft:oak_log",
            "minecraft:oak_planks", "minecraft:cobblestone", "minecraft:bricks",
            "minecraft:stone_bricks", "minecraft:iron_block", "minecraft:gold_block"
        };

        int blockIndex = 0;
        for (int y = 0; y < 10; y++) {
            for (int z = 0; z < 10; z++) {
                for (int x = 0; x < 10; x++) {
                    clipboard.setBlock(x, y, z, blocks[blockIndex % blocks.length]);
                    blockIndex++;
                }
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            writer.write(clipboard, gzos);
        }

        ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray());
        try (GZIPInputStream gzis = new GZIPInputStream(bais)) {
            SchematicReader.SchematicData loaded = reader.read(gzis);

            assertEquals(blocks.length + 1, loaded.getPaletteSize()); // +1 for air

            // Verify some blocks
            blockIndex = 0;
            for (int y = 0; y < 10; y++) {
                for (int z = 0; z < 10; z++) {
                    for (int x = 0; x < 10; x++) {
                        String expected = blocks[blockIndex % blocks.length];
                        assertEquals(expected, loaded.getBlock(x, y, z),
                            String.format("Mismatch at (%d,%d,%d)", x, y, z));
                        blockIndex++;
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Offset preservation")
    void testOffsetPreservation() throws IOException {
        TestClipboard clipboard = new TestClipboard(3, 3, 3);
        clipboard.setOffset(10, -5, 20);
        clipboard.setBlock(0, 0, 0, "minecraft:stone");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            writer.write(clipboard, gzos);
        }

        ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray());
        try (GZIPInputStream gzis = new GZIPInputStream(bais)) {
            SchematicReader.SchematicData loaded = reader.read(gzis);

            int[] offset = loaded.getOffset();
            assertEquals(10, offset[0]);
            assertEquals(-5, offset[1]);
            assertEquals(20, offset[2]);
        }
    }

    @Test
    @DisplayName("Version tag is written correctly")
    void testVersionTag() throws IOException {
        TestClipboard clipboard = new TestClipboard(1, 1, 1);
        clipboard.setBlock(0, 0, 0, "minecraft:stone");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            writer.write(clipboard, gzos);
        }

        ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray());
        try (GZIPInputStream gzis = new GZIPInputStream(bais)) {
            SchematicReader.SchematicData loaded = reader.read(gzis);

            assertEquals(SchematicFormat.CURRENT_VERSION, loaded.getVersion());
        }
    }

    @Test
    @DisplayName("SchematicData provides total blocks count")
    void testTotalBlocksCount() throws IOException {
        TestClipboard clipboard = new TestClipboard(10, 20, 30);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            writer.write(clipboard, gzos);
        }

        ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray());
        try (GZIPInputStream gzis = new GZIPInputStream(bais)) {
            SchematicReader.SchematicData loaded = reader.read(gzis);

            assertEquals(10L * 20L * 30L, loaded.getTotalBlocks());
        }
    }

    // ========================================================================
    // Test Clipboard Implementation
    // ========================================================================

    /**
     * Simple test implementation of ClipboardData.
     */
    private static class TestClipboard implements SchematicWriter.ClipboardData {
        private final int width, height, length;
        private final Map<String, String> blocks;
        private int[] offset = new int[3];

        TestClipboard(int width, int height, int length) {
            this.width = width;
            this.height = height;
            this.length = length;
            this.blocks = new HashMap<>();
        }

        @Override
        public int getWidth() { return width; }

        @Override
        public int getHeight() { return height; }

        @Override
        public int getLength() { return length; }

        @Override
        public int[] getOffset() { return offset.clone(); }

        void setOffset(int x, int y, int z) {
            this.offset = new int[]{x, y, z};
        }

        @Override
        public String getBlock(int x, int y, int z) {
            String key = x + "," + y + "," + z;
            return blocks.getOrDefault(key, "minecraft:air");
        }

        void setBlock(int x, int y, int z, String blockState) {
            String key = x + "," + y + "," + z;
            blocks.put(key, blockState);
        }
    }
}


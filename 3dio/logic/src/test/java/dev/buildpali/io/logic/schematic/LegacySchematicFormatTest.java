package dev.buildpali.io.logic.schematic;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the MCEdit numeric id/data to modern block mapping both ways, and a legacy .schematic save/load round trip. */
class LegacySchematicFormatTest {

    @TempDir
    Path tempDir;

    @Test
    void testLegacyToModern() {
        assertEquals("minecraft:stone", LegacySchematicFormat.legacyToModern(1, 0));
        assertEquals("minecraft:granite", LegacySchematicFormat.legacyToModern(1, 1));
        assertEquals("minecraft:polished_granite", LegacySchematicFormat.legacyToModern(1, 2));
        assertEquals("minecraft:red_wool", LegacySchematicFormat.legacyToModern(35, 14));
        assertEquals("minecraft:birch_planks", LegacySchematicFormat.legacyToModern(5, 2));
        assertEquals("minecraft:lime_concrete", LegacySchematicFormat.legacyToModern(251, 5));
        assertEquals("minecraft:stone", LegacySchematicFormat.legacyToModern(1));
    }

    @Test
    void testModernToLegacy() {
        int[] redWool = LegacySchematicFormat.modernToLegacy("minecraft:red_wool");
        assertEquals(35, redWool[0]);
        assertEquals(14, redWool[1]);

        int[] redWoolBare = LegacySchematicFormat.modernToLegacy("red_wool");
        assertEquals(35, redWoolBare[0]);
        assertEquals(14, redWoolBare[1]);

        int[] birchPlanks = LegacySchematicFormat.modernToLegacy("minecraft:birch_planks");
        assertEquals(5, birchPlanks[0]);
        assertEquals(2, birchPlanks[1]);

        int[] stone = LegacySchematicFormat.modernToLegacy("minecraft:stone");
        assertEquals(1, stone[0]);
        assertEquals(0, stone[1]);

        int[] nullRes = LegacySchematicFormat.modernToLegacy(null);
        assertEquals(0, nullRes[0]);
        assertEquals(0, nullRes[1]);
    }

    @Test
    void testSaveAndLoadRoundTrip() throws IOException {
        Map<BlockPos3i, String> blocks = new LinkedHashMap<>();
        blocks.put(new BlockPos3i(0, 0, 0), "minecraft:stone");
        blocks.put(new BlockPos3i(1, 0, 0), "minecraft:red_wool");
        blocks.put(new BlockPos3i(0, 1, 0), "minecraft:birch_planks");
        blocks.put(new BlockPos3i(1, 1, 1), "minecraft:lime_concrete");

        Path file = tempDir.resolve("test_roundtrip.schematic");
        LegacySchematicFormat.save(blocks, file);
        assertTrue(LegacySchematicFormat.hasValidExtension(file.getFileName().toString()));

        LegacySchematicFormat.LoadResult loaded = LegacySchematicFormat.load(file);
        assertEquals(2, loaded.width);
        assertEquals(2, loaded.height);
        assertEquals(2, loaded.length);

        assertEquals("minecraft:stone", loaded.blocks.get(new BlockPos3i(0, 0, 0)));
        assertEquals("minecraft:red_wool", loaded.blocks.get(new BlockPos3i(1, 0, 0)));
        assertEquals("minecraft:birch_planks", loaded.blocks.get(new BlockPos3i(0, 1, 0)));
        assertEquals("minecraft:lime_concrete", loaded.blocks.get(new BlockPos3i(1, 1, 1)));
    }

    @Test
    void testHasValidExtension() {
        assertTrue(LegacySchematicFormat.hasValidExtension("sample.schematic"));
        assertTrue(LegacySchematicFormat.hasValidExtension("MY_BUILD.SCHEMATIC"));
        assertFalse(LegacySchematicFormat.hasValidExtension("sample.schem"));
        assertFalse(LegacySchematicFormat.hasValidExtension("sample.nbt"));
        assertFalse(LegacySchematicFormat.hasValidExtension(null));
    }

    @Test
    void testTruncatedBlocksArrayThrowsIOException() throws IOException {
        Path file = tempDir.resolve("truncated.schematic");
        try (java.io.DataOutputStream dos = new java.io.DataOutputStream(
                new java.util.zip.GZIPOutputStream(java.nio.file.Files.newOutputStream(file)))) {
            dos.writeByte(10); // TAG_Compound
            dos.writeUTF("Schematic");
            dos.writeByte(2); dos.writeUTF("Width"); dos.writeShort(10);
            dos.writeByte(2); dos.writeUTF("Height"); dos.writeShort(10);
            dos.writeByte(2); dos.writeUTF("Length"); dos.writeShort(10);
            dos.writeByte(7); dos.writeUTF("Blocks"); dos.writeInt(5); dos.write(new byte[5]);
            dos.writeByte(0); // TAG_End
        }
        assertThrows(IOException.class, () -> LegacySchematicFormat.load(file));
    }
}

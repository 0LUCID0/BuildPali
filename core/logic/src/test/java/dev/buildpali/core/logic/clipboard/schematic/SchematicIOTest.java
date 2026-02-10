package dev.buildpali.core.logic.clipboard.schematic;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for schematic IO using the new SchematicFormat API.
 */
class SchematicIOTest {

    // ========================================================================
    // SchematicFormat Tests
    // ========================================================================

    @Test
    void testFileExtensions() {
        assertTrue(SchematicFormat.hasValidExtension("test.schem"));
        assertTrue(SchematicFormat.hasValidExtension("test.schematic"));
        assertTrue(SchematicFormat.hasValidExtension("TEST.SCHEM"));

        assertFalse(SchematicFormat.hasValidExtension("test.txt"));
        assertFalse(SchematicFormat.hasValidExtension("test"));
        assertFalse(SchematicFormat.hasValidExtension(null));
    }

    @Test
    void testEnsureExtension() {
        assertEquals("test.schem", SchematicFormat.ensureExtension("test"));
        assertEquals("test.schem", SchematicFormat.ensureExtension("test.schem"));
        assertEquals("test.schematic", SchematicFormat.ensureExtension("test.schematic"));
    }

    @Test
    void testBlockIndexAndCoordinates() {
        int width = 10, length = 10;
        assertEquals(0, SchematicFormat.getBlockIndex(0, 0, 0, width, length));
        assertEquals(1, SchematicFormat.getBlockIndex(1, 0, 0, width, length));
        assertEquals(10, SchematicFormat.getBlockIndex(0, 0, 1, width, length));
        assertEquals(100, SchematicFormat.getBlockIndex(0, 1, 0, width, length));

        assertArrayEquals(new int[]{0,0,0}, SchematicFormat.getCoordinates(0, width, length));
        assertArrayEquals(new int[]{1,0,0}, SchematicFormat.getCoordinates(1, width, length));
        assertArrayEquals(new int[]{0,0,1}, SchematicFormat.getCoordinates(10, width, length));
        assertArrayEquals(new int[]{0,1,0}, SchematicFormat.getCoordinates(100, width, length));
    }
}

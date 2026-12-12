package dev.buildpali.core.logic.pos;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that a cuboid Region normalizes its corners and answers size, contains and intersects correctly.
 */
class RegionTest {

    // ========================================================================
    // Region Basic Tests
    // ========================================================================

    @Test
    @DisplayName("Region normalizes min/max correctly")
    void testRegionNormalization() {
        // Create region with swapped corners
        Region region = Region.of(BlockPos3i.of(10, 20, 30), BlockPos3i.of(0, 0, 0));

        assertEquals(0, region.getMinX());
        assertEquals(0, region.getMinY());
        assertEquals(0, region.getMinZ());
        assertEquals(10, region.getMaxX());
        assertEquals(20, region.getMaxY());
        assertEquals(30, region.getMaxZ());
    }

    @Test
    @DisplayName("Region calculates dimensions correctly")
    void testRegionDimensions() {
        Region region = Region.of(0, 0, 0, 9, 19, 29);

        assertEquals(10, region.getWidth());
        assertEquals(20, region.getHeight());
        assertEquals(30, region.getLength());
        assertEquals(10L * 20L * 30L, region.getVolume());
    }

    @Test
    @DisplayName("Region contains check works")
    void testRegionContains() {
        Region region = Region.of(0, 0, 0, 10, 10, 10);

        assertTrue(region.contains(BlockPos3i.of(5, 5, 5)));
        assertTrue(region.contains(0, 0, 0));
        assertTrue(region.contains(10, 10, 10));

        assertFalse(region.contains(-1, 5, 5));
        assertFalse(region.contains(11, 5, 5));
        assertFalse(region.contains(5, -1, 5));
    }

    @Test
    @DisplayName("Region intersection check works")
    void testRegionIntersects() {
        Region region1 = Region.of(0, 0, 0, 10, 10, 10);
        Region region2 = Region.of(5, 5, 5, 15, 15, 15);
        Region region3 = Region.of(20, 20, 20, 30, 30, 30);

        assertTrue(region1.intersects(region2));
        assertTrue(region2.intersects(region1));
        assertFalse(region1.intersects(region3));
    }

    // ========================================================================
    // Expand Tests
    // ========================================================================
}

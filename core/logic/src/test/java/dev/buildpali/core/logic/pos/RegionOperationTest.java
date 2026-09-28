package dev.buildpali.core.logic.pos;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.RegionOperation.Direction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Region and RegionOperation.
 */
class RegionOperationTest {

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

    @Test
    @DisplayName("Expand UP increases maxY")
    void testExpandUp() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expand(region, Direction.UP, 5);

        assertEquals(64, expanded.getMinY());
        assertEquals(79, expanded.getMaxY());  // 74 + 5
        assertEquals(16, expanded.getHeight()); // Original 11 + 5
    }

    @Test
    @DisplayName("Expand DOWN decreases minY")
    void testExpandDown() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expand(region, Direction.DOWN, 5);

        assertEquals(59, expanded.getMinY());  // 64 - 5
        assertEquals(74, expanded.getMaxY());
        assertEquals(16, expanded.getHeight());
    }

    @Test
    @DisplayName("Expand NORTH decreases minZ")
    void testExpandNorth() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expand(region, Direction.NORTH, 5);

        assertEquals(-5, expanded.getMinZ());
        assertEquals(10, expanded.getMaxZ());
    }

    @Test
    @DisplayName("Expand SOUTH increases maxZ")
    void testExpandSouth() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expand(region, Direction.SOUTH, 5);

        assertEquals(0, expanded.getMinZ());
        assertEquals(15, expanded.getMaxZ());
    }

    @Test
    @DisplayName("Expand EAST increases maxX")
    void testExpandEast() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expand(region, Direction.EAST, 5);

        assertEquals(0, expanded.getMinX());
        assertEquals(15, expanded.getMaxX());
    }

    @Test
    @DisplayName("Expand WEST decreases minX")
    void testExpandWest() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expand(region, Direction.WEST, 5);

        assertEquals(-5, expanded.getMinX());
        assertEquals(10, expanded.getMaxX());
    }

    @Test
    @DisplayName("Expand both directions")
    void testExpandBoth() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expandBoth(region, Direction.UP, 5);

        assertEquals(59, expanded.getMinY());  // DOWN by 5
        assertEquals(79, expanded.getMaxY());  // UP by 5
        assertEquals(21, expanded.getHeight()); // Original 11 + 10
    }

    @Test
    @DisplayName("Expand horizontal only")
    void testExpandHorizontal() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expandHorizontal(region, 5);

        // Y unchanged
        assertEquals(64, expanded.getMinY());
        assertEquals(74, expanded.getMaxY());

        // X and Z expanded
        assertEquals(-5, expanded.getMinX());
        assertEquals(15, expanded.getMaxX());
        assertEquals(-5, expanded.getMinZ());
        assertEquals(15, expanded.getMaxZ());
    }

    @Test
    @DisplayName("Expand vertical only")
    void testExpandVertical() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expandVertical(region, 5);

        // Y expanded
        assertEquals(59, expanded.getMinY());
        assertEquals(79, expanded.getMaxY());

        // X and Z unchanged
        assertEquals(0, expanded.getMinX());
        assertEquals(10, expanded.getMaxX());
        assertEquals(0, expanded.getMinZ());
        assertEquals(10, expanded.getMaxZ());
    }

    @Test
    @DisplayName("Negative expand equals contract opposite")
    void testNegativeExpand() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region expanded = CuboidRegionOperations.expand(region, Direction.UP, -5);
        Region contracted = CuboidRegionOperations.contract(region, Direction.DOWN, 5);

        assertEquals(contracted, expanded);
    }

    // ========================================================================
    // Contract Tests
    // ========================================================================

    @Test
    @DisplayName("Contract UP decreases maxY")
    void testContractUp() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region contracted = CuboidRegionOperations.contract(region, Direction.UP, 5);

        assertEquals(64, contracted.getMinY());
        assertEquals(69, contracted.getMaxY());  // 74 - 5
    }

    @Test
    @DisplayName("Contract DOWN increases minY")
    void testContractDown() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region contracted = CuboidRegionOperations.contract(region, Direction.DOWN, 5);

        assertEquals(69, contracted.getMinY());  // 64 + 5
        assertEquals(74, contracted.getMaxY());
    }

    @Test
    @DisplayName("Contract cannot invert region")
    void testContractClamps() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);

        // Contract UP by more than height
        Region contracted = CuboidRegionOperations.contract(region, Direction.UP, 100);

        // Should clamp to minY, not invert
        assertEquals(64, contracted.getMinY());
        assertEquals(64, contracted.getMaxY());  // Clamped to minY
    }

    @Test
    @DisplayName("Contract both directions")
    void testContractBoth() {
        Region region = Region.of(0, 64, 0, 20, 84, 20);
        Region contracted = CuboidRegionOperations.contractBoth(region, Direction.EAST, 5);

        assertEquals(5, contracted.getMinX());   // WEST contracted
        assertEquals(15, contracted.getMaxX());  // EAST contracted
    }

    // ========================================================================
    // Shift Tests
    // ========================================================================

    @Test
    @DisplayName("Shift moves entire region")
    void testShift() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region shifted = CuboidRegionOperations.shift(region, Direction.EAST, 5);

        // Size unchanged
        assertEquals(11, shifted.getWidth());
        assertEquals(11, shifted.getHeight());
        assertEquals(11, shifted.getLength());

        // Position moved
        assertEquals(5, shifted.getMinX());
        assertEquals(15, shifted.getMaxX());
        assertEquals(64, shifted.getMinY());
        assertEquals(0, shifted.getMinZ());
    }

    @Test
    @DisplayName("Shift by offset vector")
    void testShiftByOffset() {
        Region region = Region.of(0, 64, 0, 10, 74, 10);
        Region shifted = CuboidRegionOperations.shift(region, 5, -10, 15);

        assertEquals(5, shifted.getMinX());
        assertEquals(15, shifted.getMaxX());
        assertEquals(54, shifted.getMinY());
        assertEquals(64, shifted.getMaxY());
        assertEquals(15, shifted.getMinZ());
        assertEquals(25, shifted.getMaxZ());
    }

    // ========================================================================
    // Inset / Outset Tests
    // ========================================================================

    @Test
    @DisplayName("Inset contracts all faces")
    void testInset() {
        Region region = Region.of(0, 0, 0, 20, 20, 20);
        Region inset = CuboidRegionOperations.inset(region, 5);

        assertEquals(5, inset.getMinX());
        assertEquals(15, inset.getMaxX());
        assertEquals(5, inset.getMinY());
        assertEquals(15, inset.getMaxY());
        assertEquals(5, inset.getMinZ());
        assertEquals(15, inset.getMaxZ());
    }

    @Test
    @DisplayName("Inset with separate h/v amounts")
    void testInsetHV() {
        Region region = Region.of(0, 0, 0, 20, 20, 20);
        Region inset = CuboidRegionOperations.inset(region, 3, 5);

        // Horizontal (X, Z) inset by 3
        assertEquals(3, inset.getMinX());
        assertEquals(17, inset.getMaxX());
        assertEquals(3, inset.getMinZ());
        assertEquals(17, inset.getMaxZ());

        // Vertical (Y) inset by 5
        assertEquals(5, inset.getMinY());
        assertEquals(15, inset.getMaxY());
    }

    @Test
    @DisplayName("Outset expands all faces")
    void testOutset() {
        Region region = Region.of(5, 5, 5, 15, 15, 15);
        Region outset = CuboidRegionOperations.outset(region, 5);

        assertEquals(0, outset.getMinX());
        assertEquals(20, outset.getMaxX());
        assertEquals(0, outset.getMinY());
        assertEquals(20, outset.getMaxY());
        assertEquals(0, outset.getMinZ());
        assertEquals(20, outset.getMaxZ());
    }

    @Test
    @DisplayName("Outset with separate h/v amounts")
    void testOutsetHV() {
        Region region = Region.of(10, 10, 10, 20, 20, 20);
        Region outset = CuboidRegionOperations.outset(region, 5, 10);

        // Horizontal outset by 5
        assertEquals(5, outset.getMinX());
        assertEquals(25, outset.getMaxX());
        assertEquals(5, outset.getMinZ());
        assertEquals(25, outset.getMaxZ());

        // Vertical outset by 10
        assertEquals(0, outset.getMinY());
        assertEquals(30, outset.getMaxY());
    }

    // ========================================================================
    // Union / Intersection Tests
    // ========================================================================

    @Test
    @DisplayName("Union creates bounding box of both regions")
    void testUnion() {
        Region a = Region.of(0, 0, 0, 10, 10, 10);
        Region b = Region.of(5, 5, 5, 20, 20, 20);

        Region union = RegionSetOperations.union(a, b);

        assertEquals(0, union.getMinX());
        assertEquals(20, union.getMaxX());
        assertEquals(0, union.getMinY());
        assertEquals(20, union.getMaxY());
        assertEquals(0, union.getMinZ());
        assertEquals(20, union.getMaxZ());
    }

    @Test
    @DisplayName("Intersection finds overlap region")
    void testIntersection() {
        Region a = Region.of(0, 0, 0, 10, 10, 10);
        Region b = Region.of(5, 5, 5, 20, 20, 20);

        Region intersection = RegionSetOperations.intersection(a, b);

        assertNotNull(intersection);
        assertEquals(5, intersection.getMinX());
        assertEquals(10, intersection.getMaxX());
        assertEquals(5, intersection.getMinY());
        assertEquals(10, intersection.getMaxY());
        assertEquals(5, intersection.getMinZ());
        assertEquals(10, intersection.getMaxZ());
    }

    @Test
    @DisplayName("Intersection returns null for non-overlapping regions")
    void testNoIntersection() {
        Region a = Region.of(0, 0, 0, 10, 10, 10);
        Region b = Region.of(20, 20, 20, 30, 30, 30);

        Region intersection = RegionSetOperations.intersection(a, b);

        assertNull(intersection);
    }

    // ========================================================================
    // Direction Tests
    // ========================================================================

    @Test
    @DisplayName("Direction parse from string")
    void testDirectionParse() {
        assertEquals(Direction.UP, Direction.parse("up"));
        assertEquals(Direction.UP, Direction.parse("u"));
        assertEquals(Direction.UP, Direction.parse("+y"));

        assertEquals(Direction.DOWN, Direction.parse("down"));
        assertEquals(Direction.DOWN, Direction.parse("-y"));

        assertEquals(Direction.NORTH, Direction.parse("north"));
        assertEquals(Direction.NORTH, Direction.parse("n"));
        assertEquals(Direction.NORTH, Direction.parse("-z"));

        assertEquals(Direction.SOUTH, Direction.parse("south"));
        assertEquals(Direction.EAST, Direction.parse("east"));
        assertEquals(Direction.WEST, Direction.parse("west"));

        assertNull(Direction.parse("invalid"));
        assertNull(Direction.parse(null));
    }

    @Test
    @DisplayName("Direction from look angle - vertical")
    void testDirectionFromLookVertical() {
        // Looking up (pitch = -90)
        assertEquals(Direction.UP, Direction.fromLookAngle(-60, 0));

        // Looking down (pitch = 90)
        assertEquals(Direction.DOWN, Direction.fromLookAngle(60, 0));
    }

    @Test
    @DisplayName("Direction from look angle - horizontal")
    void testDirectionFromLookHorizontal() {
        // Looking south (yaw = 0)
        assertEquals(Direction.SOUTH, Direction.fromLookAngle(0, 0));

        // Looking west (yaw = 90)
        assertEquals(Direction.WEST, Direction.fromLookAngle(0, 90));

        // Looking north (yaw = 180)
        assertEquals(Direction.NORTH, Direction.fromLookAngle(0, 180));

        // Looking east (yaw = 270 or -90)
        assertEquals(Direction.EAST, Direction.fromLookAngle(0, 270));
        assertEquals(Direction.EAST, Direction.fromLookAngle(0, -90));
    }

    @Test
    @DisplayName("Direction opposite")
    void testDirectionOpposite() {
        assertEquals(Direction.DOWN, Direction.UP.opposite());
        assertEquals(Direction.UP, Direction.DOWN.opposite());
        assertEquals(Direction.SOUTH, Direction.NORTH.opposite());
        assertEquals(Direction.NORTH, Direction.SOUTH.opposite());
        assertEquals(Direction.WEST, Direction.EAST.opposite());
        assertEquals(Direction.EAST, Direction.WEST.opposite());
    }

    // ========================================================================
    // World Clamp Test
    // ========================================================================

    @Test
    @DisplayName("Clamp to world bounds")
    void testClampToWorld() {
        Region region = Region.of(0, -100, 0, 10, 400, 10);
        Region clamped = RegionSetOperations.clampToWorld(region, -64, 320);

        assertEquals(-64, clamped.getMinY());
        assertEquals(320, clamped.getMaxY());

        // X and Z unchanged
        assertEquals(0, clamped.getMinX());
        assertEquals(10, clamped.getMaxX());
    }
}


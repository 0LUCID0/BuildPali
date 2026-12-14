package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.region.CompositeRegions;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.region.RegionSetOps;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins how selection add, subtract and intersect combine block sets, boxes and spheres without piling up nested unions.
 */
class RegionSetOpsTest {

    private static BlockSetRegion set(BlockPos3i... p) {
        return new BlockSetRegion(List.of(p));
    }

    private static final BlockPos3i A = BlockPos3i.of(0, 64, 0), B = BlockPos3i.of(1, 64, 0), C = BlockPos3i.of(2, 64, 0);

    @Test
    void twoBlockSetsMergeIntoOneSet() {
        Region r = RegionSetOps.merge(set(A, B), set(B, C), "union");
        assertInstanceOf(BlockSetRegion.class, r);
        assertTrue(r.contains(A) && r.contains(B) && r.contains(C));
        Region s = RegionSetOps.merge(set(A, B), set(B), "subtract");
        assertTrue(s.contains(A) && !s.contains(B));
        Region i = RegionSetOps.merge(set(A, B), set(B, C), "intersect");
        assertTrue(i.contains(B) && !i.contains(A) && !i.contains(C));
        assertNull(RegionSetOps.merge(set(A), set(A), "subtract"), "nothing left");
        assertNull(RegionSetOps.merge(set(A), set(B), "add"), "retired token is rejected");
        assertNull(RegionSetOps.merge(set(A), set(B), "sub"), "retired token is rejected");
    }

    @Test
    void aBoxCountsAsItsWholeBoxNotItsBlocks() {
        Region box = new CuboidRegion(BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 64, 3));
        Region r = RegionSetOps.merge(box, set(BlockPos3i.of(10, 64, 10)), "union");
        assertTrue(r.contains(BlockPos3i.of(2, 64, 2)), "air or not, inside the box stays selected");
        assertTrue(r.contains(BlockPos3i.of(10, 64, 10)));
    }

    @Test
    void dabsOnASphereFoldIntoOneSet() {
        Region sphere = new SphereRegion(BlockPos3i.of(0, 64, 0), 3);
        Region r = RegionSetOps.merge(sphere, set(BlockPos3i.of(20, 64, 0)), "union");
        for (int i = 1; i <= 50; i++) r = RegionSetOps.merge(r, set(BlockPos3i.of(20 + i, 64, 0)), "union");
        assertInstanceOf(CompositeRegions.UnionRegion.class, r);
        assertEquals(2, ((CompositeRegions.UnionRegion) r).members().size(), "the sphere and one set, not 51 unions");
        assertTrue(r.contains(BlockPos3i.of(0, 64, 0)) && r.contains(BlockPos3i.of(70, 64, 0)));
    }

    @Test
    void anIntersectionThatMissesHasNoBounds() {
        Region a = new CuboidRegion(BlockPos3i.of(0, 0, 0), BlockPos3i.of(2, 2, 2));
        Region b = new CuboidRegion(BlockPos3i.of(10, 0, 0), BlockPos3i.of(12, 2, 2));
        assertTrue(RegionSetOps.emptyBounds(RegionSetOps.merge(a, b, "intersect")));
    }
}

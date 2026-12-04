package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.region.FittedRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that moving or stretching a fitted sphere keeps it round, and refitting starts from the original shape.
 */
class FittedRegionTest {

    private static int count(Region r) {
        int n = 0;
        for (BlockPos3i ignored : r.positions()) n++;
        return n;
    }

    @Test
    void aMovedSphereIsTheSameSphereMoved() {
        Region sphere = new SphereRegion(BlockPos3i.of(0, 64, 0), 4);
        BlockPos3i min = sphere.getMinimumPoint(), max = sphere.getMaximumPoint();
        Region moved = FittedRegion.fit(sphere, BlockPos3i.of(min.getX() + 10, min.getY(), min.getZ()),
            BlockPos3i.of(max.getX() + 10, max.getY(), max.getZ()));
        assertEquals(count(sphere), count(moved));
        assertTrue(moved.contains(BlockPos3i.of(10, 64, 0)), "its centre moved with it");
        assertFalse(moved.contains(BlockPos3i.of(min.getX() + 10, min.getY(), min.getZ())), "a box corner is still outside");
    }

    @Test
    void aStretchedSphereKeepsItsCornersOut() {
        Region sphere = new SphereRegion(BlockPos3i.of(0, 64, 0), 4);
        BlockPos3i min = sphere.getMinimumPoint(), max = sphere.getMaximumPoint();
        Region longer = FittedRegion.fit(sphere, min, BlockPos3i.of(max.getX() + 8, max.getY(), max.getZ()));
        assertEquals(max.getX() + 8, longer.getMaximumPoint().getX());
        assertFalse(longer.contains(min), "still round: the corner stays out");
        assertTrue(count(longer) > count(sphere), "an ellipsoid, bigger");
    }

    @Test
    void fittingAgainStartsFromTheOriginalShape() {
        Region sphere = new SphereRegion(BlockPos3i.of(0, 64, 0), 4);
        BlockPos3i min = sphere.getMinimumPoint(), max = sphere.getMaximumPoint();
        Region a = FittedRegion.fit(sphere, min, BlockPos3i.of(max.getX() + 3, max.getY(), max.getZ()));
        Region back = FittedRegion.fit(a, min, max);
        assertSame(sphere, back, "back in its own box: the sphere itself, nothing rounded away");
    }
}

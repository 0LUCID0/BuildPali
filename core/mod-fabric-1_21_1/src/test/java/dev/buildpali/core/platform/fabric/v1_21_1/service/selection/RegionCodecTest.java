package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.region.CompositeRegions;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.FittedRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.region.RegionCodec;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that sphere, subtracted and union selections encode to text and decode to the same blocks, and bad text gives null.
 */
class RegionCodecTest {

    private static void sameBlocks(Region a, Region b) {
        assertEquals(a.getMinimumPoint(), b.getMinimumPoint());
        assertEquals(a.getMaximumPoint(), b.getMaximumPoint());
        BlockPos3i lo = a.getMinimumPoint(), hi = a.getMaximumPoint();
        for (int x = lo.getX(); x <= hi.getX(); x++)
            for (int y = lo.getY(); y <= hi.getY(); y++)
                for (int z = lo.getZ(); z <= hi.getZ(); z++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    assertEquals(a.contains(p), b.contains(p), "at " + p);
                }
    }

    @Test
    void aSphereComesBackTheSame() {
        Region s = new SphereRegion(BlockPos3i.of(3, 70, -2), 5);
        sameBlocks(s, RegionCodec.decode(RegionCodec.encode(s)));
    }

    @Test
    void aBoxLessACylinderComesBackTheSame() {
        Region r = new CompositeRegions.DifferenceRegion(new CuboidRegion(BlockPos3i.of(0, 60, 0), BlockPos3i.of(10, 66, 10)),
            new CylinderRegion(BlockPos3i.of(5, 60, 5), 3, 4));
        sameBlocks(r, RegionCodec.decode(RegionCodec.encode(r)));
    }

    @Test
    void aUnionOfASphereAndAFittedSphereComesBackTheSame() {
        Region s = new SphereRegion(BlockPos3i.of(0, 64, 0), 4);
        Region stretched = FittedRegion.fit(s, BlockPos3i.of(10, 60, -4), BlockPos3i.of(22, 68, 4));
        Region u = new CompositeRegions.UnionRegion(s, stretched);
        sameBlocks(u, RegionCodec.decode(RegionCodec.encode(u)));
    }

    @Test
    void notAShapeIsNull() {
        assertNull(RegionCodec.decode("sphere 1 2"));
        assertNull(RegionCodec.decode("teapot 1 2 3"));
        assertNull(RegionCodec.decode(""));
    }
}

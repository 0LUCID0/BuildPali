package dev.buildpali.api.region;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * An ellipsoidal region defined by a center point and three semi-axis radii
 * (rx, ry, rz).
 *
 * <p>Contains the blocks {@link BlockSampling} gives an ellipsoid {@code 2r + 1} blocks across on each axis: those
 * whose centre lies inside the ellipsoid with half-axes {@code rx + 0.5, ry + 0.5, rz + 0.5}.</p>
 *
 * <p>A sphere is the special case rx = ry = rz.</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class EllipsoidRegion implements Region {

    private final BlockPos3i center;
    private final int rx, ry, rz;
    private final Sdf field;

    /**
     * Creates an ellipsoid region.
     *
     * @param center center block position
     * @param rx     semi-axis along X (≥ 1)
     * @param ry     semi-axis along Y (≥ 1)
     * @param rz     semi-axis along Z (≥ 1)
     */
    public EllipsoidRegion(BlockPos3i center, int rx, int ry, int rz) {
        if (rx < 1 || ry < 1 || rz < 1)
            throw new InputException("msg.parse.region.all_semi_axes_must_be", "All semi-axes must be ≥ 1");
        this.center = center;
        this.rx = rx; this.ry = ry; this.rz = rz;
        this.field = Sdf.ellipsoid(BlockSampling.halfExtent(rx), BlockSampling.halfExtent(ry), BlockSampling.halfExtent(rz));
    }

    public BlockPos3i getCenter() { return center; }
    public int getRx() { return rx; }
    public int getRy() { return ry; }
    public int getRz() { return rz; }

    @Override
    public BlockPos3i getMinimumPoint() {
        return new BlockPos3i(center.getX()-rx, center.getY()-ry, center.getZ()-rz);
    }

    @Override
    public BlockPos3i getMaximumPoint() {
        return new BlockPos3i(center.getX()+rx, center.getY()+ry, center.getZ()+rz);
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        return BlockSampling.solid(field, pos.getX() - center.getX(), pos.getY() - center.getY(),
            pos.getZ() - center.getZ(), 0, 0, 0);
    }

    /** Exact number of blocks the region holds, the same blocks {@link #positions} visits. */
    public long getVolume() {
        return BlockSampling.sample(field, null, -rx, -ry, -rz, rx, ry, rz, 0, 0, 0, (dx, dy, dz) -> { });
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        // Lazy: a large selection is walked, never collected.
        return () -> new Iterator<BlockPos3i>() {
            private int x = -rx, y = -ry, z = -rz;
            private BlockPos3i next = advance();

            private BlockPos3i advance() {
                for (; x <= rx; x++, y = -ry) {
                    for (; y <= ry; y++, z = -rz) {
                        for (; z <= rz; z++) {
                            if (BlockSampling.solid(field, x, y, z, 0, 0, 0)) {
                                BlockPos3i found = center.add(x, y, z);
                                z++;
                                return found;
                            }
                        }
                    }
                }
                return null;
            }

            @Override
            public boolean hasNext() {
                return next != null;
            }

            @Override
            public BlockPos3i next() {
                if (next == null) throw new NoSuchElementException();
                BlockPos3i result = next;
                next = advance();
                return result;
            }
        };
    }

    @Override
    public String toString() {
        return "EllipsoidRegion{center=" + center
            + ", rx=" + rx + ", ry=" + ry + ", rz=" + rz + "}";
    }
}

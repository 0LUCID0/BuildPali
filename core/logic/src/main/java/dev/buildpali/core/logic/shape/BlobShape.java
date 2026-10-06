package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import java.util.stream.Stream;

/**
 * FastAsyncWorldEdit's blob: a sphere whose edge the noise pushes in and out — at
 * {@code amplitude} 0 a plain sphere, at 1 the edge moves by up to the radius. {@code frequency}
 * is how many bumps fit across it. The same seed gives the same blob.
 */
public class BlobShape extends AbstractShape {

    private final double radius, frequency, amplitude;
    private final BlockPos3i center;
    private final long seed;

    public BlobShape(double radius, double frequency, double amplitude, BlockPos3i center, long seed) {
        if (radius <= 0) throw new InputException("msg.parse.shape.radius_must_be_positive", "Radius must be positive");
        this.radius = radius;
        this.frequency = Math.max(0.01, frequency);
        this.amplitude = Math.max(0, Math.min(1, amplitude));
        this.center = center;
        this.seed = seed;
    }

    @Override
    public String getShapeType() {
        return "blob";
    }

    /** Whether the offset (x, y, z) from the centre is inside the blob. */
    private boolean inside(int x, int y, int z) {
        double d = Math.sqrt((double) x * x + (double) y * y + (double) z * z) / radius;
        if (d > 1 + amplitude) return false;
        double s = frequency / radius * 2;
        double n = WorldEditCommandsHelper.sampleNoise3D(x * s, y * s, z * s, seed);   // about -1..1
        return d <= 1 + amplitude * n;
    }

    private int reach() {
        return (int) Math.ceil(radius * (1 + amplitude));
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        positions().clear();
        int r = reach();
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++)
                    if (inside(x, y, z)) positions().add(center.add(x, y, z));
        return stream();
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        positions().clear();
        int r = reach();
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++)
                    if (inside(x, y, z) && (!inside(x + 1, y, z) || !inside(x - 1, y, z) || !inside(x, y + 1, z)
                            || !inside(x, y - 1, z) || !inside(x, y, z + 1) || !inside(x, y, z - 1))) {
                        positions().add(center.add(x, y, z));
                    }
        return stream();
    }

    @Override
    public long estimateBlockCount() {
        return (long) (4.0 / 3.0 * Math.PI * radius * radius * radius);
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        return inside(pos.getX() - center.getX(), pos.getY() - center.getY(), pos.getZ() - center.getZ());
    }

    @Override
    public ShapeBounds getBounds() {
        int r = reach();
        return bounds(center.getX() - r, center.getY() - r, center.getZ() - r, center.getX() + r, center.getY() + r, center.getZ() + r);
    }
}

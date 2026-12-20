package dev.buildpali.core.logic.shape;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.stream.Stream;

/**
 * Base of every round shape: a subclass gives a field, an offset box and a centre, and blocks come from BlockSampling.
 *
 * <p>Subclasses describe the shape with Y as its axis; {@link #onAxis} turns that into the X or Z axis, so no shape
 * repeats its loops per axis. Filled and hollow output, {@link #contains} and the bounds all read the same field.
 */
public abstract class SdfShape extends AbstractShape {

    protected final BlockPos3i center;
    protected final boolean hollow;
    private Sdf fill;
    private Sdf surface;
    private double ox, oy, oz;
    private int minX, minY, minZ, maxX, maxY, maxZ;

    protected SdfShape(BlockPos3i center, boolean hollow) {
        this.center = center == null ? BlockPos3i.ZERO : center;
        this.hollow = hollow;
    }

    /**
     * Sets the shape, in its own frame with Y as the axis. {@code surface} is the field whose outside makes a solid
     * block a shell block (usually {@code fill}); {@code off} and the cell ranges are per canonical axis.
     */
    protected final void define(Sdf fill, Sdf surface, double offX, double offY, double offZ,
                                int lowX, int lowY, int lowZ, int highX, int highY, int highZ, String axis) {
        String a = axis == null ? "y" : axis;
        this.fill = onAxis(fill, a);
        this.surface = onAxis(surface, a);
        double[] off = swap(new double[]{offX, offY, offZ}, a);
        int[] low = swap(new int[]{lowX, lowY, lowZ}, a);
        int[] high = swap(new int[]{highX, highY, highZ}, a);
        ox = off[0]; oy = off[1]; oz = off[2];
        minX = low[0]; minY = low[1]; minZ = low[2];
        maxX = high[0]; maxY = high[1]; maxZ = high[2];
    }

    /** Turns a field built with Y as its axis into one along {@code axis} ("x" swaps X and Y, "z" swaps Z and Y). */
    static Sdf onAxis(Sdf f, String axis) {
        switch (axis) {
            case "x": return (x, y, z) -> f.at(y, x, z);
            case "z": return (x, y, z) -> f.at(x, z, y);
            default: return f;
        }
    }

    private static double[] swap(double[] v, String axis) {
        if ("x".equals(axis)) return new double[]{v[1], v[0], v[2]};
        if ("z".equals(axis)) return new double[]{v[0], v[2], v[1]};
        return v;
    }

    private static int[] swap(int[] v, String axis) {
        if ("x".equals(axis)) return new int[]{v[1], v[0], v[2]};
        if ("z".equals(axis)) return new int[]{v[0], v[2], v[1]};
        return v;
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        return emit(hollow ? surface : null);
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        return emit(surface);
    }

    private Stream<BlockPos3i> emit(Sdf shell) {
        List<BlockPos3i> positions = positions();
        positions.clear();
        BlockSampling.sample(fill, shell, minX, minY, minZ, maxX, maxY, maxZ, ox, oy, oz,
            (dx, dy, dz) -> positions.add(center.add(dx, dy, dz)));
        return stream();
    }

    /** Whether {@code pos} is one of the blocks {@link #generatePositions} gives. */
    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();
        if (dx < minX || dx > maxX || dy < minY || dy > maxY || dz < minZ || dz > maxZ) return false;
        return hollow
            ? BlockSampling.shell(fill, surface, dx, dy, dz, ox, oy, oz)
            : BlockSampling.solid(fill, dx, dy, dz, ox, oy, oz);
    }

    @Override
    public ShapeBounds getBounds() {
        return bounds(center.getX() + minX, center.getY() + minY, center.getZ() + minZ,
            center.getX() + maxX, center.getY() + maxY, center.getZ() + maxZ);
    }

    /** The shape's field relative to its centre point (for brushes, previews and tests). */
    public Sdf field() {
        return fill;
    }

    /**
     * The fill field at a real point measured from the field's origin ({@link #origin}), not from the centre block:
     * a turned or scaled copy samples here at its inverse-transformed block centres.
     */
    public double fillAt(double x, double y, double z) {
        return fill.at(x, y, z);
    }

    /** The surface field (whose outside makes a solid block a shell block) at a point from the field's origin. */
    public double surfaceAt(double x, double y, double z) {
        return surface.at(x, y, z);
    }

    /** Where the field's origin lies from the centre block: 0 or a half block per axis (x, y, z). */
    public double[] origin() {
        return new double[]{ox, oy, oz};
    }

    /** The block offsets from the centre block the shape can fill: min x, y, z, max x, y, z. */
    public int[] cellRange() {
        return new int[]{minX, minY, minZ, maxX, maxY, maxZ};
    }

    /** Whether only the shell is generated. */
    public boolean isHollow() {
        return hollow;
    }
}

package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Locale;
/**
 * A filled or hollow cylinder {@code 2r + 1} blocks across and {@code height} blocks long, from its centre block
 * toward +X, +Y or +Z; a hollow one keeps both end caps.
 */
public class CylinderShape extends SdfShape {

    private final double radius;
    private final int height;
    private final String axis;

    public CylinderShape(double radius, int height, boolean hollow) {
        this(radius, height, hollow, "y", BlockPos3i.ZERO);
    }

    public CylinderShape(double radius, int height, boolean hollow, String axis) {
        this(radius, height, hollow, axis, BlockPos3i.ZERO);
    }

    public CylinderShape(double radius, int height, boolean hollow, BlockPos3i center) {
        this(radius, height, hollow, "y", center);
    }

    public CylinderShape(double radius, int height, boolean hollow, String axis, BlockPos3i center) {
        super(center, hollow);
        this.radius = positive(radius);
        this.height = positiveHeight(height);
        this.axis = axis != null ? axis.toLowerCase(Locale.ROOT) : "y";
        double a = BlockSampling.halfExtent(radius);
        double o = BlockSampling.centreOffset(radius);
        int lo = BlockSampling.minCell(a, o), hi = BlockSampling.maxCell(a, o);
        Sdf f = Sdf.disc(a).intersect(slab(height));
        define(f, f, o, 0, o, lo, 0, lo, hi, height - 1, hi, this.axis);
    }

    /** Layers 0 to {@code height - 1} along Y. */
    static Sdf slab(int height) {
        double mid = (height - 1) / 2.0, half = height / 2.0;
        return (x, y, z) -> Math.abs(y - mid) - half;
    }

    @Override
    public String getShapeType() {
        return "cylinder";
    }

    @Override
    public long estimateBlockCount() {
        double a = BlockSampling.halfExtent(radius);
        return (long) (hollow ? 2 * Math.PI * a * a + 2 * Math.PI * a * height : Math.PI * a * a * height);
    }

    public String getAxis() { return axis; }

    private static double positive(double radius) {
        if (radius < 0 || Double.isNaN(radius)) {
            throw new InputException("msg.parse.shape.radius_must_not_be_negative", "Radius must not be negative");
        }
        return radius;
    }

    private static int positiveHeight(int height) {
        if (height <= 0) {
            throw new InputException("msg.parse.shape.height_must_be_positive", "Height must be positive");
        }
        return height;
    }
}

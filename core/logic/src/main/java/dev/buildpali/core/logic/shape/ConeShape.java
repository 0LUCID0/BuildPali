package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Locale;
/**
 * A filled or hollow cone whose base, {@code 2r + 1} blocks across, sits on the centre block and narrows to a tip
 * {@code height} layers away along +X, +Y or +Z; a hollow one keeps its base.
 */
public class ConeShape extends SdfShape {

    private final double baseRadius;
    private final int height;
    private final String axis;

    public ConeShape(double baseRadius, int height, boolean hollow) {
        this(baseRadius, height, hollow, "y", BlockPos3i.ZERO);
    }

    public ConeShape(double baseRadius, int height, boolean hollow, String axis) {
        this(baseRadius, height, hollow, axis, BlockPos3i.ZERO);
    }

    public ConeShape(double baseRadius, int height, boolean hollow, BlockPos3i center) {
        this(baseRadius, height, hollow, "y", center);
    }

    public ConeShape(double baseRadius, int height, boolean hollow, String axis, BlockPos3i center) {
        super(center, hollow);
        this.baseRadius = positive(baseRadius);
        this.height = positiveHeight(height);
        this.axis = axis != null ? axis.toLowerCase(Locale.ROOT) : "y";
        double a = BlockSampling.halfExtent(baseRadius);
        double o = BlockSampling.centreOffset(baseRadius);
        int lo = BlockSampling.minCell(a, o), hi = BlockSampling.maxCell(a, o);
        // The tip keeps the blocks nearest the axis: one block, or the middle 2 x 2 for an even width.
        double tip = Math.sqrt(2 * o * o) + 1e-6;
        double last = Math.max(1, height - 1);
        Sdf layer = (x, y, z) -> {
            double t = Math.min(1.0, Math.max(0.0, y / last));
            double extent = Math.max(tip, BlockSampling.halfExtent(baseRadius * (1.0 - t)));
            return Math.sqrt(x * x + z * z) - extent;
        };
        Sdf f = layer.intersect(CylinderShape.slab(height));
        define(f, f, o, 0, o, lo, 0, lo, hi, height - 1, hi, this.axis);
    }

    @Override
    public String getShapeType() {
        return "cone";
    }

    @Override
    public long estimateBlockCount() {
        double a = BlockSampling.halfExtent(baseRadius);
        if (hollow) {
            return (long) (Math.PI * a * a + Math.PI * a * Math.sqrt(a * a + (double) height * height));
        }
        return (long) (Math.PI * a * a * height / 3.0);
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

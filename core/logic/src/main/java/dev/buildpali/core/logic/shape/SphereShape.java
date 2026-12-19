package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

/**
 * A filled or hollow sphere {@code 2r + 1} blocks across, sampled from a ball field by BlockSampling.
 */
public class SphereShape extends SdfShape {

    private final double radius;

    public SphereShape(double radius, boolean hollow) {
        this(radius, hollow, BlockPos3i.ZERO);
    }

    public SphereShape(double radius, boolean hollow, BlockPos3i center) {
        super(center, hollow);
        this.radius = positive(radius);
        double a = BlockSampling.halfExtent(radius);
        double o = BlockSampling.centreOffset(radius);
        int lo = BlockSampling.minCell(a, o), hi = BlockSampling.maxCell(a, o);
        Sdf f = Sdf.sphere(a);
        define(f, f, o, o, o, lo, lo, lo, hi, hi, hi, "y");
    }

    @Override
    public String getShapeType() {
        return "sphere";
    }

    @Override
    public long estimateBlockCount() {
        double a = BlockSampling.halfExtent(radius);
        return (long) (hollow ? 4 * Math.PI * a * a : 4.0 / 3.0 * Math.PI * a * a * a);
    }

    private static double positive(double radius) {
        if (radius < 0 || Double.isNaN(radius)) {
            throw new InputException("msg.parse.shape.radius_must_not_be_negative", "Radius must not be negative");
        }
        return radius;
    }
}

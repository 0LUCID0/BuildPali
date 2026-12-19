package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

/**
 * A filled or hollow ring in the XZ plane: a tube {@code 2r + 1} blocks thick around a centre line of the major radius.
 */
public class TorusShape extends SdfShape {

    private final double majorRadius;
    private final double minorRadius;

    public TorusShape(double majorRadius, double minorRadius, boolean hollow) {
        this(majorRadius, minorRadius, hollow, BlockPos3i.ZERO);
    }

    public TorusShape(double majorRadius, double minorRadius, boolean hollow, BlockPos3i center) {
        super(center, hollow);
        this.majorRadius = positive(majorRadius);
        this.minorRadius = positive(minorRadius);
        double tube = BlockSampling.halfExtent(minorRadius);
        double ow = BlockSampling.centreOffset(majorRadius + minorRadius);
        double oy = BlockSampling.centreOffset(minorRadius);
        double outer = majorRadius + tube;
        Sdf f = Sdf.torus(majorRadius, tube);
        define(f, f, ow, oy, ow,
            BlockSampling.minCell(outer, ow), BlockSampling.minCell(tube, oy), BlockSampling.minCell(outer, ow),
            BlockSampling.maxCell(outer, ow), BlockSampling.maxCell(tube, oy), BlockSampling.maxCell(outer, ow), "y");
    }

    @Override
    public String getShapeType() {
        return "torus";
    }

    @Override
    public long estimateBlockCount() {
        double tube = BlockSampling.halfExtent(minorRadius);
        return (long) (hollow ? 4 * Math.PI * Math.PI * majorRadius * tube
            : 2 * Math.PI * Math.PI * majorRadius * tube * tube);
    }

    private static double positive(double radius) {
        if (radius < 0 || Double.isNaN(radius)) {
            throw new InputException("msg.parse.shape.radius_must_not_be_negative", "Radius must not be negative");
        }
        return radius;
    }
}

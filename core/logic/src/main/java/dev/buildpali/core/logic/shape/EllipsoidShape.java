package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

/**
 * A filled or hollow ellipsoid {@code 2r + 1} blocks across on each axis, sampled from an ellipsoid field.
 */
public class EllipsoidShape extends SdfShape {

    private final double radiusX;
    private final double radiusY;
    private final double radiusZ;

    public EllipsoidShape(double radiusX, double radiusY, double radiusZ, boolean hollow) {
        this(radiusX, radiusY, radiusZ, hollow, BlockPos3i.ZERO);
    }

    public EllipsoidShape(double radiusX, double radiusY, double radiusZ, boolean hollow, BlockPos3i center) {
        super(center, hollow);
        this.radiusX = positive(radiusX);
        this.radiusY = positive(radiusY);
        this.radiusZ = positive(radiusZ);
        double ax = BlockSampling.halfExtent(radiusX), ay = BlockSampling.halfExtent(radiusY),
            az = BlockSampling.halfExtent(radiusZ);
        double ox = BlockSampling.centreOffset(radiusX), oy = BlockSampling.centreOffset(radiusY),
            oz = BlockSampling.centreOffset(radiusZ);
        Sdf f = Sdf.ellipsoid(ax, ay, az);
        define(f, f, ox, oy, oz,
            BlockSampling.minCell(ax, ox), BlockSampling.minCell(ay, oy), BlockSampling.minCell(az, oz),
            BlockSampling.maxCell(ax, ox), BlockSampling.maxCell(ay, oy), BlockSampling.maxCell(az, oz), "y");
    }

    @Override
    public String getShapeType() {
        return "ellipsoid";
    }

    public double getRadiusX() { return radiusX; }
    public double getRadiusY() { return radiusY; }
    public double getRadiusZ() { return radiusZ; }
    public boolean isHollow() { return hollow; }

    @Override
    public long estimateBlockCount() {
        double ax = BlockSampling.halfExtent(radiusX), ay = BlockSampling.halfExtent(radiusY),
            az = BlockSampling.halfExtent(radiusZ);
        if (hollow) {
            // Knud Thomsen's approximation of the surface area.
            double p = 1.6075;
            double s = Math.pow((Math.pow(ax * ay, p) + Math.pow(ax * az, p) + Math.pow(ay * az, p)) / 3.0, 1.0 / p);
            return (long) (4 * Math.PI * s);
        }
        return (long) (4.0 / 3.0 * Math.PI * ax * ay * az);
    }

    private static double positive(double radius) {
        if (radius < 0 || Double.isNaN(radius)) {
            throw new InputException("msg.parse.shape.radius_must_not_be_negative", "Radius must not be negative");
        }
        return radius;
    }
}

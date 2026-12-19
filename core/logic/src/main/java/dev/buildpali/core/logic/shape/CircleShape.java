package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Locale;
/**
 * A one-block-thick disc {@code 2r + 1} blocks across, flat across the given axis; hollow gives its ring.
 */
public class CircleShape extends SdfShape {

    private final double radius;
    private final String axis;

    public CircleShape(double radius, String axis, boolean hollow) {
        this(radius, axis, hollow, BlockPos3i.ZERO);
    }

    public CircleShape(double radius, String axis, boolean hollow, BlockPos3i center) {
        super(center, hollow);
        this.radius = positive(radius);
        this.axis = axis != null ? axis.toLowerCase(Locale.ROOT) : "y";
        double a = BlockSampling.halfExtent(radius);
        double o = BlockSampling.centreOffset(radius);
        int lo = BlockSampling.minCell(a, o), hi = BlockSampling.maxCell(a, o);
        Sdf ring = Sdf.disc(a);
        // The ring is judged within the plane only, so the faces above and below don't make every block a rim.
        define(ring.intersect(CylinderShape.slab(1)), ring, o, 0, o, lo, 0, lo, hi, 0, hi, this.axis);
    }

    @Override
    public String getShapeType() {
        return "circle";
    }

    @Override
    public long estimateBlockCount() {
        double a = BlockSampling.halfExtent(radius);
        return (long) (hollow ? 2 * Math.PI * a : Math.PI * a * a);
    }

    public double getRadius() { return radius; }
    public String getAxis() { return axis; }
    public boolean isHollow() { return hollow; }

    private static double positive(double radius) {
        if (radius < 0 || Double.isNaN(radius)) {
            throw new InputException("msg.parse.shape.radius_must_not_be_negative", "Radius must not be negative");
        }
        return radius;
    }
}

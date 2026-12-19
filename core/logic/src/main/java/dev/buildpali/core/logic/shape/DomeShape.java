package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Locale;
/**
 * Half of a sphere {@code 2r + 1} blocks across, its flat base on the centre block's layer, facing up, down, north,
 * south, east or west; a hollow dome is an open shell with no floor.
 */
public class DomeShape extends SdfShape {

    private final double radius;
    private final String direction;

    public DomeShape(double radius, boolean hollow) {
        this(radius, hollow, "up", BlockPos3i.ZERO);
    }

    public DomeShape(double radius, boolean hollow, String direction) {
        this(radius, hollow, direction, BlockPos3i.ZERO);
    }

    public DomeShape(double radius, boolean hollow, BlockPos3i center) {
        this(radius, hollow, "up", center);
    }

    public DomeShape(double radius, boolean hollow, String direction, BlockPos3i center) {
        super(center, hollow);
        this.radius = positive(radius);
        this.direction = direction != null ? direction.toLowerCase(Locale.ROOT) : "up";
        String axis = "up".equals(this.direction) || "down".equals(this.direction) ? "y"
            : "east".equals(this.direction) || "west".equals(this.direction) ? "x" : "z";
        int sign = "down".equals(this.direction) || "north".equals(this.direction)
            || "west".equals(this.direction) ? -1 : 1;
        double a = BlockSampling.halfExtent(radius);
        double o = BlockSampling.centreOffset(radius);
        // Along the axis the sphere's centre moves half a block toward the base, so the base stays on layer 0.
        double oy = -sign * o;
        Sdf ball = Sdf.sphere(a);
        Sdf f = ball.intersect((x, y, z) -> -sign * y);
        int lo = BlockSampling.minCell(a, o), hi = BlockSampling.maxCell(a, o);
        int axLo = sign > 0 ? 0 : BlockSampling.minCell(a, oy);
        int axHi = sign > 0 ? BlockSampling.maxCell(a, oy) : 0;
        define(f, ball, o, oy, o, lo, axLo, lo, hi, axHi, hi, axis);
    }

    @Override
    public String getShapeType() {
        return "dome";
    }

    public double getRadius() {
        return radius;
    }

    public boolean isHollow() {
        return hollow;
    }

    public String getDirection() {
        return direction;
    }

    @Override
    public long estimateBlockCount() {
        double a = BlockSampling.halfExtent(radius);
        return (long) (hollow ? 2 * Math.PI * a * a : 2.0 / 3.0 * Math.PI * a * a * a);
    }

    private static double positive(double radius) {
        if (radius < 0 || Double.isNaN(radius)) {
            throw new InputException("msg.parse.shape.radius_must_not_be_negative", "Radius must not be negative");
        }
        return radius;
    }
}

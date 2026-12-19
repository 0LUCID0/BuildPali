package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CurveGenerator;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * FastAsyncWorldEdit's surfacespline brush: a smooth path painted on the ground. Each click
 * adds a point, dropped onto the terrain's surface; clicking the last point again draws a
 * spline through them all and starts over. Every block of the spline lands on the surface
 * under (or over) it, so the path follows the ground; a radius widens it to a band of that
 * many blocks either side, each one on the surface too.
 */
public class SurfaceSplineBrush extends AbstractBrush implements BrushTool {

    /** How far up or down from the spline a surface is looked for. */
    static final int REACH = 32;

    private final Pattern pattern;
    private final double tension;
    private final List<BlockPos3i> points = new ArrayList<BlockPos3i>();

    public SurfaceSplineBrush(Pattern pattern, int radius, double tension) {
        this.pattern = pattern;
        this.size = Math.max(0, Math.min(16, radius));
        this.tension = Math.max(0, Math.min(1, tension));
    }

    @Override
    public String getBrushId() {
        return "surfacespline";
    }

    @Override
    public String getDisplayName() {
        return "Surface Spline Brush";
    }

    /** The surface nearest {@code y} in the column: a solid block with no solid block on it. */
    interface Ground {
        Block at(int x, int y, int z);
    }

    @Override
    public void apply(final BrushContext context) {
        if (pattern == null) return;
        Ground ground = new Ground() {
            @Override
            public Block at(int x, int y, int z) {
                return context.getBlock(BlockPos3i.of(x, y, z));
            }
        };
        BlockPos3i t = context.getTargetPos();
        if (points.isEmpty() || !points.get(points.size() - 1).equals(t)) {
            Integer y = surfaceNear(ground, t.getX(), t.getY(), t.getZ());
            BlockPos3i p = BlockPos3i.of(t.getX(), y == null ? t.getY() : y, t.getZ());
            // a click on the point it snapped to counts as clicking the last point
            if (!points.isEmpty() && points.get(points.size() - 1).equals(p)) {
                draw(context, ground);
                return;
            }
            points.add(p);
            context.sendKey("msg.brush.surface_spline.point", "points", points.size());
            return;
        }
        draw(context, ground);
    }

    private void draw(BrushContext context, Ground ground) {
        if (points.size() < 2) {
            points.clear();
            return;
        }
        for (BlockPos3i p : path(points, tension, size, ground)) {
            if (!context.isWithinBounds(p)) continue;
            Block chosen = pattern.apply(null, p, context.getBlock(p));
            if (chosen != null) context.setBlock(p, chosen);
        }
        points.clear();
    }

    /** The blocks a spline through {@code points} paints: on the surface, {@code radius} either side. */
    static Set<BlockPos3i> path(List<BlockPos3i> points, double tension, int radius, Ground ground) {
        Set<BlockPos3i> out = new LinkedHashSet<BlockPos3i>();
        for (BlockPos3i c : CurveGenerator.catmullRom(points, tension, 0)) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > BlockSampling.reachSquared(radius)) continue;
                    Integer y = surfaceNear(ground, c.getX() + dx, c.getY(), c.getZ() + dz);
                    if (y != null) out.add(BlockPos3i.of(c.getX() + dx, y, c.getZ() + dz));
                }
            }
        }
        return out;
    }

    /** The y of the column's surface nearest {@code y} (up or down, within {@link #REACH}), or null. */
    static Integer surfaceNear(Ground ground, int x, int y, int z) {
        for (int d = 0; d <= REACH; d++) {
            if (isSurface(ground, x, y - d, z)) return y - d;
            if (d > 0 && isSurface(ground, x, y + d, z)) return y + d;
        }
        return null;
    }

    private static boolean isSurface(Ground ground, int x, int y, int z) {
        return BlendBrush.solid(ground.at(x, y, z)) && !BlendBrush.solid(ground.at(x, y + 1, z));
    }

    /** Forgets the points clicked so far. */
    public void clearPoints() {
        points.clear();
    }

    @Override
    public int getEstimatedBlockCount() {
        return 64 * (1 + 2 * size);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // the pattern decides
    }

    @Override
    public BrushTool copy() {
        SurfaceSplineBrush b = new SurfaceSplineBrush(pattern, size, tension);
        b.setMask(getMask());
        return b;
    }
}

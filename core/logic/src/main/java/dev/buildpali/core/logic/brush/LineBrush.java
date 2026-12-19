package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;


/**
 * Line brush — draws a straight line between two application points.
 *
 * <p><b>Usage:</b>
 * <ol>
 *   <li>Right-click position A → stored as start, nothing placed.</li>
 *   <li>Right-click position B → line drawn from A to B, start cleared.</li>
 * </ol>
 * If you right-click a third time without clearing, the previous B becomes
 * the new A and a new line is drawn.
 * </p>
 */
public class LineBrush extends AbstractBrush implements BrushTool {

    private Block material;
    private String mask;
    /** Pending start point (null if not yet set). */
    private BlockPos3i start = null;
    private int thickness = 1;

    public LineBrush(Block material) {
        this.size     = 1;
        this.material = material;
    }

    public LineBrush(Block material, int thickness) {
        this(material);
        this.thickness = MathUtil.clamp(thickness, 1, 5);
    }

    @Override public String getBrushId()    { return "line"; }
    @Override public String getDisplayName(){ return "Line Brush"; }
    @Override public Block  getMaterial()   { return material; }
    @Override public void   setMaterial(Block b) { this.material = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        if (material == null) return;
        BlockPos3i target = ctx.getTargetPos();
        if (start == null) {
            // First click: store start, notify player
            start = target;
            ctx.sendKey("msg.brush.line.start", "x", start.getX(), "y", start.getY(), "z", start.getZ());
            return;
        }
        // Second click: draw line from start to target
        drawLine(ctx, start, target);
        ctx.sendKey("msg.brush.line.drawn");
        // Slide start to current target for chaining
        start = target;
    }

    private void drawLine(BrushContext ctx, BlockPos3i a, BlockPos3i b) {
        int x1 = a.getX(), y1 = a.getY(), z1 = a.getZ();
        int x2 = b.getX(), y2 = b.getY(), z2 = b.getZ();
        int dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        int steps = Math.max(Math.max(Math.abs(dx), Math.abs(dy)), Math.abs(dz));
        if (steps == 0) { placeThick(ctx, x1, y1, z1); return; }

        float invSteps = 1.0f / steps;
        float stepX = dx * invSteps;
        float stepY = dy * invSteps;
        float stepZ = dz * invSteps;

        for (int i = 0; i <= steps; i++) {
            int px = Math.round(x1 + stepX * i);
            int py = Math.round(y1 + stepY * i);
            int pz = Math.round(z1 + stepZ * i);
            placeThick(ctx, px, py, pz);
        }
    }

    private void placeThick(BrushContext ctx, int x, int y, int z) {
        if (thickness <= 1) {
            BlockPos3i pos = BlockPos3i.of(x, y, z);
            if (ctx.isWithinBounds(pos)) ctx.setBlock(pos, material);
        } else {
            int r = thickness - 1;
            long r2 = BlockSampling.reachSquared(r);
            for (int dx = -r; dx <= r; dx++) {
                int px = x + dx;
                int dx2 = dx * dx;
                for (int dz = -r; dz <= r; dz++) {
                    int xz2 = dx2 + dz * dz;
                    if (xz2 > r2) continue;
                    int pz = z + dz;
                    int maxDy = (int) Math.sqrt(r2 - xz2);
                    for (int dy2 = -maxDy; dy2 <= maxDy; dy2++) {
                        BlockPos3i pos = BlockPos3i.of(px, y + dy2, pz);
                        if (ctx.isWithinBounds(pos)) ctx.setBlock(pos, material);
                    }
                }
            }
        }
    }

    /** Clears the stored start point (reset line tool). */
    public void clearStart() { start = null; }
    public boolean hasStart() { return start != null; }

    @Override public int getEstimatedBlockCount() { return size * thickness * thickness; }
    @Override public BrushTool copy() { LineBrush c = new LineBrush(material, thickness); return c; }
}


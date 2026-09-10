package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Sphere brush whose block is chosen by a {@link Pattern} evaluated per position
 * (e.g. {@code 50%stone,50%dirt}, {@code #existing}, gradients). This is what the
 * editor's "Pattern" paint brush uses — a single-{@link Block} {@link SphereBrush}
 * cannot express a pattern.
 */
public class PatternSphereBrush extends AbstractBrush implements BrushTool {

    private final Pattern pattern;
    private final boolean hollow;

    public PatternSphereBrush(int radius, Pattern pattern, boolean hollow) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
        this.hollow = hollow;
    }

    @Override
    public String getBrushId() {
        return hollow ? "hollow_pattern_sphere" : "pattern_sphere";
    }

    @Override
    public String getDisplayName() {
        return "Pattern Sphere Brush";
    }

    @Override
    public void apply(BrushContext context) {
        if (pattern == null) return;
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        double radiusSq = size * size;
        double innerRadiusSq = hollow ? (size - 1) * (size - 1) : -1;

        for (int x = -size; x <= size; x++) {
            double x2 = (double) x * x;
            for (int z = -size; z <= size; z++) {
                double xzSq = x2 + (double) z * z;
                if (xzSq > radiusSq) continue;
                for (int y = -size; y <= size; y++) {
                    double distSq = xzSq + (double) y * y;
                    if (distSq > radiusSq) continue;
                    if (hollow && distSq < innerRadiusSq) continue;
                    BlockPos3i pos = BlockPos3i.of(cx + x, cy + y, cz + z);
                    if (!context.isWithinBounds(pos)) continue;
                    Block current = context.getBlock(pos);
                    Block chosen = pattern.apply(null, pos, current);
                    if (chosen != null) {
                        context.setBlock(pos, chosen);
                    }
                }
            }
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) ((4.0 / 3.0) * Math.PI * size * size * size);
    }

    /** Not meaningful for a pattern brush; callers should use the two-arg setBlock. */
    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // pattern brush ignores single-block material
    }

    @Override
    public BrushTool copy() {
        return new PatternSphereBrush(size, pattern, hollow);
    }
}

package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * FastAsyncWorldEdit's surface brush: the pattern paints the sphere's surface blocks — the
 * solid ones with a face open to air — and nothing inside the ground or in the air.
 */
public class SurfaceBrush extends AbstractBrush implements BrushTool {

    private final Pattern pattern;

    public SurfaceBrush(int radius, Pattern pattern) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
    }

    @Override
    public String getBrushId() {
        return "surface";
    }

    @Override
    public String getDisplayName() {
        return "Surface Brush";
    }

    @Override
    public void apply(BrushContext context) {
        if (pattern == null) return;
        SculptSnapshot snap = new SculptSnapshot(context, size);
        for (BlockPos3i p : snap.sphere) {
            Block b = snap.blocks.get(p);
            if (!BlendBrush.solid(b) || SculptSnapshot.airFaces(snap.blocks, p) == 0) continue;
            Block chosen = pattern.apply(null, p, b);
            if (chosen != null) context.setBlock(p, chosen);
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (4 * Math.PI * size * size);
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
        SurfaceBrush b = new SurfaceBrush(size, pattern);
        b.setMask(getMask());
        return b;
    }
}

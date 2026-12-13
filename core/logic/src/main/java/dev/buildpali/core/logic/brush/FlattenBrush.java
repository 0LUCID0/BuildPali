package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainFlatten;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Flatten brush — levels terrain to the clicked Y within a circular radius.
 *
 * <p>For every column inside the radius the top solid block is found; anything
 * above the target level is cut away and anything below is filled up with that
 * column's own surface material, so the result keeps the local palette instead
 * of stamping a single block type.</p>
 *
 * <p>{@code depth} bounds how far above/below the target level the brush is
 * willing to work, which keeps a stray click on a cliff from carving a crater.</p>
 */
public class FlattenBrush extends AbstractBrush implements BrushTool {

    /** How far above/below the target level the brush may cut or fill. */
    private int depth;
    private Block material;

    public FlattenBrush(int radius, int depth) {
        this.size = Math.max(1, radius);
        this.depth = Math.max(1, depth);
    }

    @Override
    public String getBrushId() {
        return "flatten";
    }

    @Override
    public String getDisplayName() {
        return "Flatten Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i c = context.getTargetPos();
        // each column's top searched depth above to depth below the click, brought to the click's height
        TerrainArea area = TerrainArea.circle(c.getX(), c.getZ(), size, c.getY() + depth, c.getY() - depth);
        int changed = TerrainFlatten.apply(area, cells(context), c.getY());
        context.sendKey("msg.brush.flatten.done", "count", changed);
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size * depth);
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        this.material = block;
    }

    @Override
    public BrushTool copy() {
        return new FlattenBrush(size, depth);
    }

    public int getDepth() {
        return depth;
    }

    public void setDepth(int depth) {
        this.depth = Math.max(1, depth);
    }
}

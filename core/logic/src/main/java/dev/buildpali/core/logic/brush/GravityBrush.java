package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainGravity;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Gravity brush - simulates gravity by moving floating blocks down
 */
public class GravityBrush extends AbstractBrush implements BrushTool {
    private String mask;
    private int range = 240;
    private Block material;

    public GravityBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "gravity";
    }

    @Override
    public String getDisplayName() {
        return "Gravity Brush";
    }

    @Override
    public void apply(BrushContext context) {
        // WorldEdit's gravity brush: the square under the brush, from size below to size above the click
        BlockPos3i c = context.getTargetPos();
        TerrainGravity.apply(TerrainArea.square(c.getX(), c.getZ(), size, c.getY() + size, c.getY() - size), cells(context));
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (4.0 / 3.0 * Math.PI * size * size * size);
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
        GravityBrush copy = new GravityBrush(this.size);
        copy.mask = this.mask;
        copy.range = this.range;
        copy.material = this.material;
        return copy;
    }

    public String getMask() {
        return mask;
    }

    public void setMask(String mask) {
        this.mask = mask;
    }

    public int getRange() {
        return range;
    }

    public void setRange(int range) {
        this.range = range;
    }
}

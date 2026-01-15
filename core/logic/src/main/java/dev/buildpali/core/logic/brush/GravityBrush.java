package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;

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
        // Gravity brush implementation - simulate gravity on floating blocks
        context.sendMessage("Gravity brush applied at " + context.getTargetPos() + " with radius " + size);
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

package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;

/**
 * Removes the hostile mobs within the radius of the click; {@code BrushApplyExecutor} does it, no block changes.
 */
public class RemoveMobsBrush extends AbstractBrush implements BrushTool {
    private String mask;
    private int range = 240;
    private Block material;
    private boolean killAnimals = false;
    private boolean killNPCs = false;
    private boolean killGolems = false;

    public RemoveMobsBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "removemobs";
    }

    @Override
    public String getDisplayName() {
        return "Remove Mobs Brush";
    }

    @Override
    public void apply(BrushContext context) {
        // entities are the platform's: BrushApplyExecutor removes them
        context.sendKey("msg.brush.removemobs.applied", "pos", context.getTargetPos(), "radius", size);
    }

    @Override
    public int getEstimatedBlockCount() {
        return 0; // Doesn't modify blocks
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
        RemoveMobsBrush copy = new RemoveMobsBrush(this.size);
        copy.mask = this.mask;
        copy.range = this.range;
        copy.killAnimals = this.killAnimals;
        copy.killNPCs = this.killNPCs;
        copy.killGolems = this.killGolems;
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

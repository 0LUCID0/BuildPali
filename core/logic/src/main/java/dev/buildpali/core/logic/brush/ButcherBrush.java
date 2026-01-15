package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;

/**
 * Butcher brush - kills hostile mobs in radius
 */
public class ButcherBrush extends AbstractBrush implements BrushTool {
    private String mask;
    private int range = 240;
    private Block material;
    private boolean killAnimals = false;
    private boolean killNPCs = false;
    private boolean killGolems = false;

    public ButcherBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "butcher";
    }

    @Override
    public String getDisplayName() {
        return "Butcher Brush";
    }

    @Override
    public void apply(BrushContext context) {
        // Butcher brush kills entities - platform-specific implementation needed
        context.sendMessage("Butcher brush applied at " + context.getTargetPos() + " with radius " + size);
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
        ButcherBrush copy = new ButcherBrush(this.size);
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

    public boolean isKillAnimals() {
        return killAnimals;
    }

    public void setKillAnimals(boolean killAnimals) {
        this.killAnimals = killAnimals;
    }

    public boolean isKillNPCs() {
        return killNPCs;
    }

    public void setKillNPCs(boolean killNPCs) {
        this.killNPCs = killNPCs;
    }

    public boolean isKillGolems() {
        return killGolems;
    }

    public void setKillGolems(boolean killGolems) {
        this.killGolems = killGolems;
    }
}

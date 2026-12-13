package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainCells;
import dev.buildpali.core.logic.edit.terrain.TerrainRaise;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Raise/Lower brush - raises or lowers terrain height in a circle around the click, through {@link TerrainRaise}
 * (the same operation {@code edit raise|lower} runs). Positive amount raises, negative lowers.
 */
public class RaiseBrush extends AbstractBrush implements BrushTool {

    private int amount; // Positive = raise, Negative = lower
    private Block material;

    public RaiseBrush(int radius, int amount) {
        this.size = Math.max(1, radius);
        this.amount = amount;
    }

    @Override
    public String getBrushId() {
        return amount >= 0 ? "raise" : "lower";
    }

    @Override
    public String getDisplayName() {
        return amount >= 0 ? "Raise Brush" : "Lower Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        // the brush's circle, searching from 5 above to 10 below the click (as the brush always did)
        TerrainArea area = TerrainArea.circle(center.getX(), center.getZ(), size, center.getY() + 5, center.getY() - 10);
        int changed = TerrainRaise.apply(area, new TerrainCells() {
            @Override public Block get(BlockPos3i pos) { return context.getBlock(pos); }
            @Override public void set(BlockPos3i pos, Block block) { context.setBlock(pos, block); }
            @Override public boolean inBounds(BlockPos3i pos) { return context.isWithinBounds(pos); }
        }, amount);
        String action = amount > 0 ? "Raised" : "Lowered";
        context.sendMessage(action + " " + changed + " blocks");
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size * Math.abs(amount));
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
        return new RaiseBrush(size, amount);
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }
}


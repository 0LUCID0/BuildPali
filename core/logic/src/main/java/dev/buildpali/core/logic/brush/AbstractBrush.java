package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.terrain.TerrainCells;
import dev.buildpali.core.logic.edit.terrain.TerrainPaint;

/**
 * Base brush with common size handling.
 */
public abstract class AbstractBrush {

    /** The brush's world as cells for the shared terrain operations ({@code null} writes air). */
    protected static TerrainCells cells(final BrushTool.BrushContext context) {
        return new TerrainCells() {
            @Override public Block get(BlockPos3i pos) { return context.getBlock(pos); }
            @Override public void set(BlockPos3i pos, Block block) { context.setBlock(pos, block); }
            @Override public boolean inBounds(BlockPos3i pos) { return context.isWithinBounds(pos); }
        };
    }

    /** Paints {@code block} through the brush's context. */
    protected static TerrainPaint paint(final BrushTool.BrushContext context, final Block block) {
        return block == null ? null : pos -> context.setBlock(pos, block);
    }
    protected int size = 1;

    /** Optional mask expression ("stone", "!air", …); null / empty = affect everything. */
    protected String mask;

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("Brush size must be positive");
        }
        this.size = size;
    }

    public String getMask() {
        return mask;
    }

    public void setMask(String mask) {
        String m = mask == null ? null : mask.trim();
        this.mask = (m == null || m.isEmpty()) ? null : m;
    }
}

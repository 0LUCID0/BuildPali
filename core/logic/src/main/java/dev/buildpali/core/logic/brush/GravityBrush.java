package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.ArrayList;
import java.util.List;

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
        // WorldEdit's gravity brush: in each column of the square under the brush, from the
        // brush's bottom up, every block that isn't air drops to the lowest free cell. This only
        // said "Gravity brush applied" and changed nothing.
        BlockPos3i c = context.getTargetPos();
        int bottom = c.getY() - size, top = c.getY() + size;
        for (int x = c.getX() - size; x <= c.getX() + size; x++) {
            for (int z = c.getZ() - size; z <= c.getZ() + size; z++) {
                List<Block> column = new ArrayList<Block>();
                List<Block> before = new ArrayList<Block>();
                for (int y = bottom; y <= top; y++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    Block b = context.isWithinBounds(p) ? context.getBlock(p) : null;
                    before.add(b);
                    if (!SculptSnapshot.isAir(b)) column.add(b);
                }
                for (int i = 0; i < before.size(); i++) {
                    Block now = i < column.size() ? column.get(i) : null;
                    if (SculptSnapshot.same(before.get(i), now)) continue;
                    BlockPos3i p = BlockPos3i.of(x, bottom + i, z);
                    if (context.isWithinBounds(p)) context.setBlock(p, now);
                }
            }
        }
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

package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Blend brush (Axiom's): frays the seam between materials. Each solid block in the sphere
 * becomes a random pick from the solid blocks around it (itself included, weighted by how
 * many there are), all read before the dab — so a hard line between stone and dirt turns
 * into a ragged mix. Air and fluids stay as they are: the shape of the build doesn't change,
 * only what it is made of.
 */
public class BlendBrush extends AbstractBrush implements BrushTool {

    public BlendBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "blend";
    }

    @Override
    public String getDisplayName() {
        return "Blend Brush";
    }

    static boolean solid(Block b) {
        if (b == null) return false;
        String id = b.getId();
        return !(id.endsWith(":air") || id.endsWith(":cave_air") || id.endsWith(":void_air")
            || id.endsWith(":water") || id.endsWith(":lava") || "air".equals(id));
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i c = context.getTargetPos();
        int r = size;
        // the world as it was: picks read this, not blocks this dab already changed
        Map<BlockPos3i, Block> before = new HashMap<BlockPos3i, Block>();
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int y = -r - 1; y <= r + 1; y++) {
                for (int z = -r - 1; z <= r + 1; z++) {
                    BlockPos3i p = BlockPos3i.of(c.getX() + x, c.getY() + y, c.getZ() + z);
                    before.put(p, context.getBlock(p));
                }
            }
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double r2 = (double) r * r;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if ((double) x * x + (double) y * y + (double) z * z > r2) continue;
                    BlockPos3i p = BlockPos3i.of(c.getX() + x, c.getY() + y, c.getZ() + z);
                    Block self = before.get(p);
                    if (!solid(self) || !context.isWithinBounds(p)) continue;
                    List<Block> around = new ArrayList<Block>(27);
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                Block n = before.get(BlockPos3i.of(p.getX() + dx, p.getY() + dy, p.getZ() + dz));
                                if (solid(n)) around.add(n);
                            }
                        }
                    }
                    Block pick = around.get(rnd.nextInt(around.size()));
                    if (!pick.getId().equals(self.getId()) || !pick.getProperties().equals(self.getProperties())) {
                        context.setBlock(p, pick);
                    }
                }
            }
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) ((4.0 / 3.0) * Math.PI * size * size * size);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // takes its blocks from the world
    }

    @Override
    public BrushTool copy() {
        return new BlendBrush(size);
    }
}

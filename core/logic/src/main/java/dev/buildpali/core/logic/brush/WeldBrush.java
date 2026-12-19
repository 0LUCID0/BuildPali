package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;

/**
 * Weld brush (Axiom's): closes gaps. Every air block in the sphere that is mostly enclosed —
 * at least {@link #ENCLOSED} of its 26 neighbours solid — is filled with the commonest solid
 * block around it, read before the dab. Cracks and pits in a surface fill in; the air just
 * above a flat surface has only the 9 blocks under it, so nothing grows upward.
 */
public class WeldBrush extends AbstractBrush implements BrushTool {

    /** Solid neighbours (of 26) an air block needs to be filled. */
    public static final int ENCLOSED = 14;

    public WeldBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "weld";
    }

    @Override
    public String getDisplayName() {
        return "Weld Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i c = context.getTargetPos();
        int r = size;
        Map<BlockPos3i, Block> before = new HashMap<BlockPos3i, Block>();
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int y = -r - 1; y <= r + 1; y++) {
                for (int z = -r - 1; z <= r + 1; z++) {
                    BlockPos3i p = BlockPos3i.of(c.getX() + x, c.getY() + y, c.getZ() + z);
                    before.put(p, context.getBlock(p));
                }
            }
        }
        double r2 = BlockSampling.reachSquared(r);
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if ((double) x * x + (double) y * y + (double) z * z > r2) continue;
                    BlockPos3i p = BlockPos3i.of(c.getX() + x, c.getY() + y, c.getZ() + z);
                    Block self = before.get(p);
                    if (BlendBrush.solid(self) || !context.isWithinBounds(p)) continue;
                    Map<String, Integer> count = new HashMap<String, Integer>();
                    Map<String, Block> sample = new HashMap<String, Block>();
                    int solid = 0;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                if (dx == 0 && dy == 0 && dz == 0) continue;
                                Block n = before.get(BlockPos3i.of(p.getX() + dx, p.getY() + dy, p.getZ() + dz));
                                if (!BlendBrush.solid(n)) continue;
                                solid++;
                                Integer k = count.get(n.getId());
                                count.put(n.getId(), k == null ? 1 : k + 1);
                                if (!sample.containsKey(n.getId())) sample.put(n.getId(), n);
                            }
                        }
                    }
                    if (solid < ENCLOSED) continue;
                    String best = null;
                    int bestCount = 0;
                    for (Map.Entry<String, Integer> e : count.entrySet()) {
                        if (e.getValue() > bestCount) { best = e.getKey(); bestCount = e.getValue(); }
                    }
                    if (best != null) context.setBlock(p, sample.get(best));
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
        return new WeldBrush(size);
    }
}

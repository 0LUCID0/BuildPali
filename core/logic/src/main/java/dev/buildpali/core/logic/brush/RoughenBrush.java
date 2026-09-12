package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Roughen brush (Axiom's): breaks up a smooth surface. In remove mode, each solid block in the
 * sphere with at least {@code minFaces} faces open to air goes, with {@code ratio}% chance;
 * in add mode, each air block with at least {@code minFaces} solid faces fills with the
 * commonest block around it, with the same chance. Reads the blocks as they were before.
 */
public class RoughenBrush extends AbstractBrush implements BrushTool {

    private final boolean add;
    private final int minFaces;
    private final int ratio;

    public RoughenBrush(int radius, boolean add, int minFaces, int ratio) {
        this.size = Math.max(1, radius);
        this.add = add;
        this.minFaces = Math.max(1, Math.min(6, minFaces));
        this.ratio = Math.max(1, Math.min(100, ratio));
    }

    /** {@code "add:3:50"} / {@code "remove:2:30"} (mode, min faces, ratio %); bad parts fall back to remove:2:50. */
    public static RoughenBrush fromSpec(int radius, String spec) {
        String[] p = (spec == null ? "" : spec.trim()).split(":");
        boolean add = p.length > 0 && "add".equalsIgnoreCase(p[0].trim());
        return new RoughenBrush(radius, add, intAt(p, 1, 2), intAt(p, 2, 50));
    }

    private static int intAt(String[] parts, int i, int fallback) {
        try {
            return i < parts.length ? Integer.parseInt(parts[i].trim()) : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public String getBrushId() {
        return "roughen";
    }

    @Override
    public String getDisplayName() {
        return "Roughen Brush";
    }

    @Override
    public void apply(BrushContext context) {
        SculptSnapshot snap = new SculptSnapshot(context, size);
        Map<BlockPos3i, Block> after = new HashMap<BlockPos3i, Block>(snap.blocks);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (BlockPos3i p : snap.sphere) {
            Block b = snap.blocks.get(p);
            if (add) {
                if (!SculptSnapshot.isAir(b) || SculptSnapshot.solidFaces(snap.blocks, p) < minFaces) continue;
                if (rnd.nextInt(100) >= ratio) continue;
                Block fill = SculptSnapshot.commonestSolidNeighbour(snap.blocks, p);
                if (fill != null) after.put(p, fill);
            } else {
                if (!BlendBrush.solid(b) || SculptSnapshot.airFaces(snap.blocks, p) < minFaces) continue;
                if (rnd.nextInt(100) >= ratio) continue;
                after.put(p, null);
            }
        }
        snap.writeChanges(context, after);
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) ((4.0 / 3.0) * Math.PI * size * size * size * ratio / 100.0);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // works on what is there
    }

    @Override
    public BrushTool copy() {
        return new RoughenBrush(size, add, minFaces, ratio);
    }
}

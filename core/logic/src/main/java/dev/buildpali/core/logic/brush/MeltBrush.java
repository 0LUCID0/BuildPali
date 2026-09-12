package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;

/**
 * Melt brush (Axiom's; WorldEdit's "melt" erosion preset): the sphere's exposed blocks wear
 * away — any solid block with {@link #ERODE_FACES} or more faces open to air goes — and then
 * any air left almost enclosed ({@link #FILL_FACES} solid faces) fills with the commonest
 * block around it. Edges and corners round off; one-block pits close. Both passes read the
 * blocks as they were before the dab.
 */
public class MeltBrush extends AbstractBrush implements BrushTool {

    public static final int ERODE_FACES = 2;
    public static final int FILL_FACES = 5;

    public MeltBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "melt";
    }

    @Override
    public String getDisplayName() {
        return "Melt Brush";
    }

    @Override
    public void apply(BrushContext context) {
        SculptSnapshot snap = new SculptSnapshot(context, size);
        Map<BlockPos3i, Block> eroded = new HashMap<BlockPos3i, Block>(snap.blocks);
        for (BlockPos3i p : snap.sphere) {
            Block b = snap.blocks.get(p);
            if (BlendBrush.solid(b) && SculptSnapshot.airFaces(snap.blocks, p) >= ERODE_FACES) {
                eroded.put(p, null);
            }
        }
        Map<BlockPos3i, Block> filled = new HashMap<BlockPos3i, Block>(eroded);
        for (BlockPos3i p : snap.sphere) {
            if (!SculptSnapshot.isAir(eroded.get(p))) continue;
            if (SculptSnapshot.solidFaces(eroded, p) >= FILL_FACES) {
                Block fill = SculptSnapshot.commonestSolidNeighbour(eroded, p);
                if (fill != null) filled.put(p, fill);
            }
        }
        snap.writeChanges(context, filled);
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
        // works on what is there
    }

    @Override
    public BrushTool copy() {
        return new MeltBrush(size);
    }
}

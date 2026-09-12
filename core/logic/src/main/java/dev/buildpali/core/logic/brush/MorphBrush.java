package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;

/**
 * WorldEdit's morph brush, and its erode and dilate presets: {@code erodeIterations} passes in
 * which every solid block of the sphere with at least {@code erodeFaces} faces open to air
 * goes, then {@code dilateIterations} passes in which every air cell with at least
 * {@code dilateFaces} solid faces fills with the commonest block around it. Each pass reads
 * the result of the one before; the first reads the blocks as they were before the dab.
 * Erode (2, 1, 5, 1) rounds edges off and closes pits — {@link MeltBrush}; dilate (5, 1, 2, 1)
 * grows the surface outward by a block.
 */
public class MorphBrush extends AbstractBrush implements BrushTool {

    private final int erodeFaces, erodeIterations, dilateFaces, dilateIterations;

    public MorphBrush(int radius, int erodeFaces, int erodeIterations, int dilateFaces, int dilateIterations) {
        this.size = Math.max(1, radius);
        this.erodeFaces = clampFaces(erodeFaces);
        this.erodeIterations = Math.max(0, Math.min(10, erodeIterations));
        this.dilateFaces = clampFaces(dilateFaces);
        this.dilateIterations = Math.max(0, Math.min(10, dilateIterations));
    }

    /** WorldEdit's /brush erode. */
    public static MorphBrush erode(int radius) {
        return new MorphBrush(radius, 2, 1, 5, 1);
    }

    /** WorldEdit's /brush dilate. */
    public static MorphBrush dilate(int radius) {
        return new MorphBrush(radius, 5, 1, 2, 1);
    }

    private static int clampFaces(int faces) {
        return Math.max(1, Math.min(6, faces));
    }

    @Override
    public String getBrushId() {
        return "morph";
    }

    @Override
    public String getDisplayName() {
        return "Morph Brush (" + erodeFaces + "x" + erodeIterations + ", " + dilateFaces + "x" + dilateIterations + ")";
    }

    @Override
    public void apply(BrushContext context) {
        SculptSnapshot snap = new SculptSnapshot(context, size);
        Map<BlockPos3i, Block> state = new HashMap<BlockPos3i, Block>(snap.blocks);
        for (int i = 0; i < erodeIterations; i++) {
            Map<BlockPos3i, Block> next = new HashMap<BlockPos3i, Block>(state);
            for (BlockPos3i p : snap.sphere) {
                if (BlendBrush.solid(state.get(p)) && SculptSnapshot.airFaces(state, p) >= erodeFaces) next.put(p, null);
            }
            state = next;
        }
        for (int i = 0; i < dilateIterations; i++) {
            Map<BlockPos3i, Block> next = new HashMap<BlockPos3i, Block>(state);
            for (BlockPos3i p : snap.sphere) {
                if (!SculptSnapshot.isAir(state.get(p))) continue;
                if (SculptSnapshot.solidFaces(state, p) >= dilateFaces) {
                    Block fill = SculptSnapshot.commonestSolidNeighbour(state, p);
                    if (fill != null) next.put(p, fill);
                }
            }
            state = next;
        }
        snap.writeChanges(context, state);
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
        MorphBrush b = new MorphBrush(size, erodeFaces, erodeIterations, dilateFaces, dilateIterations);
        b.setMask(getMask());
        return b;
    }
}

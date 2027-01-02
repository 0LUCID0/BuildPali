package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainMorph;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;


/**
 * WorldEdit's morph brush, and its erode and fillgaps presets: {@code erodeIterations} passes in
 * which every solid block of the sphere with at least {@code erodeFaces} faces open to air
 * goes, then {@code growIterations} passes in which every air cell with at least
 * {@code growFaces} solid faces fills with the commonest block around it. Each pass reads
 * the result of the one before; the first reads the blocks as they were before the dab.
 * Erode (2, 1, 5, 1) rounds edges off and closes pits — {@link MeltBrush}; fillgaps (5, 1, 2, 1)
 * grows the surface outward by a block.
 */
public class MorphBrush extends AbstractBrush implements BrushTool {

    private final int erodeFaces, erodeIterations, growFaces, growIterations;

    public MorphBrush(int radius, int erodeFaces, int erodeIterations, int growFaces, int growIterations) {
        this.size = Math.max(1, radius);
        this.erodeFaces = clampFaces(erodeFaces);
        this.erodeIterations = Math.max(0, Math.min(10, erodeIterations));
        this.growFaces = clampFaces(growFaces);
        this.growIterations = Math.max(0, Math.min(10, growIterations));
    }

    /** WorldEdit's /brush erode. */
    public static MorphBrush erode(int radius) {
        return new MorphBrush(radius, 2, 1, 5, 1);
    }

    /** WorldEdit's /brush dilate: fills hollows and inside corners, and leaves flat faces flat. */
    public static MorphBrush fillGaps(int radius) {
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
        return "Morph Brush (" + erodeFaces + "x" + erodeIterations + ", " + growFaces + "x" + growIterations + ")";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i c = context.getTargetPos();
        TerrainMorph.apply(TerrainArea.sphere(c.getX(), c.getY(), c.getZ(), size, 0), cells(context),
            erodeFaces, erodeIterations, growFaces, growIterations);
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
        MorphBrush b = new MorphBrush(size, erodeFaces, erodeIterations, growFaces, growIterations);
        b.setMask(getMask());
        return b;
    }
}

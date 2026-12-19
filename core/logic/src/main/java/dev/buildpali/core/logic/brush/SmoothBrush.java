package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.terrain.SurfaceSmoothing;
import dev.buildpali.core.logic.edit.terrain.TerrainArea;

/**
 * Smooth brush: removes small surface defects in its sphere without shrinking the ground or build, by running
 * {@link SurfaceSmoothing} (the same rule as {@code edit smooth}) with a falloff toward the rim.
 */
public class SmoothBrush extends AbstractBrush implements BrushTool {

    /** Larger spheres are refused by the smoothing; the brush clamps to this. */
    public static final int MAX_RADIUS = 32;
    /** Passes per click; the smoothing stops earlier once the surface stops getting smoother. */
    static final int PASSES = 4;

    private Block material;
    private SurfaceSmoothing.Mode mode = SurfaceSmoothing.Mode.AUTO;

    public SmoothBrush(int radius) {
        this.size = Math.max(1, Math.min(MAX_RADIUS, radius));
    }

    /** How the surface is read; {@code AUTO} picks columns for plain ground and 3D where there is an overhang. */
    public SmoothBrush withMode(SurfaceSmoothing.Mode mode) {
        this.mode = mode == null ? SurfaceSmoothing.Mode.AUTO : mode;
        return this;
    }

    @Override
    public String getBrushId() {
        return "smooth";
    }

    @Override
    public String getDisplayName() {
        return "Smooth Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i c = context.getTargetPos();
        TerrainArea area = TerrainArea.sphere(c.getX(), c.getY(), c.getZ(), size, 1.0);
        int changed = Math.max(0, SurfaceSmoothing.apply(area, cells(context), mode, PASSES));
        context.sendKey("msg.brush.smooth.done", "count", changed);
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size);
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
        return new SmoothBrush(size).withMode(mode);
    }
}

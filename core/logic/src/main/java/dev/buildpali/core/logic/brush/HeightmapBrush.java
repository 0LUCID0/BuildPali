package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Random;
import java.util.Locale;

/**
 * WorldEdit's heightmap brush: a grey image laid over the disc under the brush (its pixels
 * spread evenly over the disc's columns) raises each column's ground by {@code intensity}
 * blocks where the image is white, proportionally where it's grey. The ground block stays on
 * top and the block that was under it fills the rise. {@link Mode#ERASE} lowers the ground
 * instead, {@link Mode#FLATTEN} only raises a column to the clicked height plus the image's
 * rise (never higher). With {@code randomRotation} each dab turns the image by a random
 * quarter turn.
 */
public class HeightmapBrush extends AbstractBrush implements BrushTool {

    public enum Mode { RAISE, ERASE, FLATTEN }

    private final String imageName;
    /** grey[x][z], 0 (black) to 1 (white). */
    private final double[][] grey;
    private final int intensity;
    private final Mode mode;
    private final boolean randomRotation;
    private final Random random = new Random();

    public HeightmapBrush(int radius, String imageName, double[][] grey, int intensity, Mode mode, boolean randomRotation) {
        if (grey == null || grey.length == 0 || grey[0].length == 0) throw new InputException("msg.parse.image.empty_image", "empty image");
        this.size = Math.max(1, radius);
        this.imageName = imageName;
        this.grey = grey;
        this.intensity = Math.max(1, Math.min(64, intensity));
        this.mode = mode == null ? Mode.RAISE : mode;
        this.randomRotation = randomRotation;
    }

    @Override
    public String getBrushId() {
        return "heightmap";
    }

    @Override
    public String getDisplayName() {
        return "Heightmap Brush (" + imageName + ", " + intensity + ", " + mode.name().toLowerCase(Locale.ROOT) + ")";
    }

    /** The image's value for column (dx, dz) of a disc of radius r, after {@code turns} quarter turns. */
    double sample(int dx, int dz, int r, int turns) {
        return sampleImage(grey, dx, dz, r, turns);
    }

    /** {@link #sample} for any grey image (the stencil brush's too). */
    static double sampleImage(double[][] grey, int dx, int dz, int r, int turns) {
        int w = grey.length, h = grey[0].length;
        double u = (dx + r) / (2.0 * r + 1), v = (dz + r) / (2.0 * r + 1);
        for (int t = 0; t < (turns & 3); t++) {
            double nu = 1 - v - 1e-9, nv = u;   // a quarter turn of the unit square
            u = Math.max(0, nu);
            v = nv;
        }
        int ix = (int) Math.min(w - 1, Math.floor(u * w)), iz = (int) Math.min(h - 1, Math.floor(v * h));
        return grey[ix][iz];
    }

    @Override
    public void apply(BrushContext ctx) {
        BlockPos3i c = ctx.getTargetPos();
        int r = size;
        int turns = randomRotation ? random.nextInt(4) : 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > BlockSampling.reachSquared(r)) continue;
                int rise = (int) Math.round(sample(dx, dz, r, turns) * intensity);
                if (rise <= 0) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                // the ground: the highest solid block with air above, within the brush's height
                int top = Integer.MIN_VALUE;
                for (int y = c.getY() + r; y >= c.getY() - r; y--) {
                    if (!SculptSnapshot.isAir(ctx.getBlock(BlockPos3i.of(x, y, z)))
                            && SculptSnapshot.isAir(ctx.getBlock(BlockPos3i.of(x, y + 1, z)))) {
                        top = y;
                        break;
                    }
                }
                if (top == Integer.MIN_VALUE) continue;
                Block surface = ctx.getBlock(BlockPos3i.of(x, top, z));
                Block under = ctx.getBlock(BlockPos3i.of(x, top - 1, z));
                if (SculptSnapshot.isAir(under)) under = surface;
                if (mode == Mode.ERASE) {
                    int newTop = Math.max(c.getY() - r, top - rise);
                    for (int y = top; y > newTop; y--) ctx.setBlock(BlockPos3i.of(x, y, z), null);
                    if (newTop < top) ctx.setBlock(BlockPos3i.of(x, newTop, z), surface);
                    continue;
                }
                int newTop = mode == Mode.FLATTEN ? Math.min(top + rise, c.getY() + rise) : top + rise;
                if (newTop <= top) continue;
                for (int y = top; y < newTop; y++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    if (ctx.isWithinBounds(p)) ctx.setBlock(p, under);
                }
                BlockPos3i crown = BlockPos3i.of(x, newTop, z);
                if (ctx.isWithinBounds(crown)) ctx.setBlock(crown, surface);
            }
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size * intensity);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // moves the ground that is there
    }

    @Override
    public BrushTool copy() {
        HeightmapBrush b = new HeightmapBrush(size, imageName, grey, intensity, mode, randomRotation);
        b.setMask(getMask());
        return b;
    }
}

package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * FastAsyncWorldEdit's circle brush: a ring of the pattern (a disc with {@code filled}) around
 * the clicked block, square to the way you look — a halo, an arch or a portal frame facing you.
 */
public final class CircleBrush implements BrushTool {

    private final Pattern pattern;
    private final boolean filled;
    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");

    public CircleBrush(int radius, Pattern pattern, boolean filled) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
        this.filled = filled;
    }

    @Override
    public String getBrushId() {
        return "circle";
    }

    @Override
    public String getDisplayName() {
        return filled ? "Disc brush" : "Circle brush";
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx) || ctx.player() == null || pattern == null) return;
        Vec3d n = ctx.player().getRotationVec(1f).normalize();
        Vec3d u = n.crossProduct(new Vec3d(0, 1, 0));
        if (u.lengthSquared() < 1e-6) u = new Vec3d(1, 0, 0);   // looking straight up or down: a flat ring
        u = u.normalize();
        Vec3d v = n.crossProduct(u).normalize();
        BlockPos3i c = ctx.getTargetPos();
        Vec3d centre = new Vec3d(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5);
        Set<BlockPos3i> cells = new LinkedHashSet<>();
        for (double r = filled ? 0 : size; r <= size + 1e-9; r += 0.5) {
            int steps = Math.max(8, (int) Math.ceil(2 * Math.PI * Math.max(r, 0.5) * 3));
            for (int i = 0; i < steps; i++) {
                double a = 2 * Math.PI * i / steps;
                Vec3d p = centre.add(u.multiply(r * Math.cos(a))).add(v.multiply(r * Math.sin(a)));
                cells.add(BlockPos3i.of((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)));
            }
        }
        for (BlockPos3i p : cells) {
            if (!ctx.isWithinBounds(p)) continue;
            Block chosen = pattern.apply(null, p, ctx.getBlock(p));
            if (chosen != null) ctx.setBlock(p, chosen);
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return filled ? (int) (Math.PI * size * size) : (int) (2 * Math.PI * size);
    }

    @Override
    public int getSize() {
        return size;
    }

    @Override
    public void setSize(int size) {
        this.size = Math.max(1, size);
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        if (block != null) material = block;
    }

    @Override
    public BrushTool copy() {
        CircleBrush b = new CircleBrush(size, pattern, filled);
        b.setMask(getMask());
        return b;
    }
}

package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FastAsyncWorldEdit's pull brush: each dab pulls what is under the brush one block toward
 * you — every block of the sphere takes the block one step further away along the line from
 * your eyes — so terrain can be dragged out of a hillside or a wall bent toward you. All
 * sources are read before anything is written.
 */
public final class PullBrush implements BrushTool {

    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");

    public PullBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "pull";
    }

    @Override
    public String getDisplayName() {
        return "Pull Brush";
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx) || ctx.player() == null) return;
        Vec3d eye = ctx.player().getCameraPosVec(1f);
        BlockPos3i c = ctx.getTargetPos();
        Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        long r2 = BlockSampling.reachSquared(size);
        for (int dx = -size; dx <= size; dx++) {
            for (int dy = -size; dy <= size; dy++) {
                for (int dz = -size; dz <= size; dz++) {
                    if ((long) dx * dx + (long) dy * dy + (long) dz * dz > r2) continue;
                    BlockPos3i at = BlockPos3i.of(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (!ctx.isWithinBounds(at)) continue;
                    Vec3d away = new Vec3d(at.getX() + 0.5 - eye.x, at.getY() + 0.5 - eye.y, at.getZ() + 0.5 - eye.z);
                    if (away.lengthSquared() < 1e-6) continue;
                    away = away.normalize();
                    BlockPos3i from = BlockPos3i.of(at.getX() + (int) Math.round(away.x), at.getY() + (int) Math.round(away.y),
                        at.getZ() + (int) Math.round(away.z));
                    if (from.equals(at)) continue;
                    writes.put(at, ctx.getBlock(from));
                }
            }
        }
        for (Map.Entry<BlockPos3i, Block> e : writes.entrySet()) {
            Block now = ctx.getBlock(e.getKey());
            Block next = e.getValue();
            boolean nextAir = next == null || next.getId().endsWith("air");
            boolean nowAir = now == null || now.getId().endsWith("air");
            if (nowAir && nextAir) continue;
            if (!nowAir && !nextAir && now.getId().equals(next.getId()) && now.getProperties().equals(next.getProperties())) continue;
            ctx.setBlock(e.getKey(), nextAir ? null : next);
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) ((4.0 / 3.0) * Math.PI * size * size * size);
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
        PullBrush b = new PullBrush(size);
        b.setMask(getMask());
        return b;
    }
}

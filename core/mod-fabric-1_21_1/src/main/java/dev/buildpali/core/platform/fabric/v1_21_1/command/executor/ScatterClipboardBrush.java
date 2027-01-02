package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardPool;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * FastAsyncWorldEdit's populateschematic brush: each dab pastes your clipboard, air left out,
 * on {@code points} random ground blocks under the brush at least {@code spacing} apart — rocks,
 * bushes or ruins scattered over terrain. Each paste is an edit of its own, undone like one.
 */
public final class ScatterClipboardBrush implements BrushTool {

    private final int points, spacing;
    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");
    private final Random random = new Random();

    public ScatterClipboardBrush(int radius, int points, int spacing) {
        this.size = Math.max(1, radius);
        this.points = Math.max(1, Math.min(32, points));
        this.spacing = Math.max(0, spacing);
    }

    @Override
    public String getBrushId() {
        return "scatterclipboard";
    }

    @Override
    public String getDisplayName() {
        return "Scatter clipboard brush (" + points + " pastes)";
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx) || ctx.player() == null) return;
        BlockPos3i c = ctx.getTargetPos();
        List<BlockPos3i> at = new ArrayList<>();
        for (int tries = 0; tries < points * 20 && at.size() < points; tries++) {
            int dx = random.nextInt(2 * size + 1) - size, dz = random.nextInt(2 * size + 1) - size;
            if (dx * dx + dz * dz > size * size) continue;
            BlockPos3i ground = null;
            for (int y = c.getY() + size; y >= c.getY() - size; y--) {
                Block b = ctx.getBlock(BlockPos3i.of(c.getX() + dx, y, c.getZ() + dz));
                Block above = ctx.getBlock(BlockPos3i.of(c.getX() + dx, y + 1, c.getZ() + dz));
                if (b != null && !b.getId().endsWith("air") && (above == null || above.getId().endsWith("air"))) {
                    ground = BlockPos3i.of(c.getX() + dx, y + 1, c.getZ() + dz);
                    break;
                }
            }
            if (ground == null) continue;
            boolean near = false;
            for (BlockPos3i p : at) {
                long ddx = p.getX() - ground.getX(), ddz = p.getZ() - ground.getZ();
                if (ddx * ddx + ddz * ddz < (long) spacing * spacing) { near = true; break; }
            }
            if (!near) at.add(ground);
        }
        String id = ctx.player().getUuidAsString();
        List<Clipboard> picked = new ArrayList<>();
        long blocks = 0;
        for (int i = 0; i < at.size(); i++) {
            Clipboard one = ClipboardPool.forPaste(id);
            picked.add(one);
            blocks += one == null ? 0 : one.getBlockCount();
        }
        // one dab is one edit for the group's limit, however many copies it puts down
        if (!SessionEditRunner.allows(ctx.player(), (int) Math.min(blocks, Integer.MAX_VALUE))) return;
        for (int i = 0; i < at.size(); i++) ClipboardEngine.pasteWithEntities(ctx.player(), picked.get(i), at.get(i), true);
    }

    @Override
    public int getEstimatedBlockCount() {
        return 0;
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
        ScatterClipboardBrush b = new ScatterClipboardBrush(size, points, spacing);
        b.setMask(getMask());
        return b;
    }
}

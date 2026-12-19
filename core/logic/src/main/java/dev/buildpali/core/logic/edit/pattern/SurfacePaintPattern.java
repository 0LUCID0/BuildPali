package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.paint.PaintPreset;
import dev.buildpali.core.logic.edit.paint.SurfacePaint;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * {@code surfacepaint(preset, seed=, depth=, shade=)}: paints the surface of whatever the edit covers with
 * {@link SurfacePaint}, keeping one painter per edit so its tiles are read once and the player's colours apply.
 *
 * <p>The seed is the pattern's own (0 unless given), not the command's fresh one, so separate strokes of one preset
 * meet without a seam.
 */
public final class SurfacePaintPattern implements Pattern {

    private final PaintPreset preset;
    private final long seed;
    private final int depth;
    private final boolean shade;
    private final PatternParser.BlockResolver blocks;
    private final Map<PatternContext, SurfacePaint> painters = new WeakHashMap<PatternContext, SurfacePaint>();

    public SurfacePaintPattern(PaintPreset preset, long seed, int depth, boolean shade, PatternParser.BlockResolver blocks) {
        this.preset = preset;
        this.seed = seed;
        this.depth = depth;
        this.shade = shade;
        this.blocks = blocks;
    }

    @Override
    public String getId() {
        return "surfacepaint";
    }

    @Override
    public int readDistance() {
        return SurfacePaint.READ_DISTANCE;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (ctx == null || ctx.getWorld() == null) return null;
        SurfacePaint painter;
        synchronized (painters) {
            painter = painters.get(ctx);
            if (painter == null) {
                String player = ctx.getPlayer() != null ? ctx.getPlayer().getUniqueId().toString() : null;
                painter = new SurfacePaint(preset, seed, depth, shade, BlockColorTable.forPlayer(player), blocks::resolve);
                painters.put(ctx, painter);
            }
        }
        WorldAccess world = ctx.getWorld();
        return painter.paint((x, y, z) -> world.getBlock(BlockPos3i.of(x, y, z)), pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public String toString() {
        return "surfacepaint(" + preset.name + ",seed=" + seed + ",depth=" + depth + (shade ? ",shade=compensate" : "") + ")";
    }
}

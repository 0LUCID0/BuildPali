package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.BlockColors;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.SlopeMask;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FastAsyncWorldEdit's colour patterns: each block becomes the building block whose colour is
 * nearest a colour worked out from its own —
 * <ul>
 *   <li>{@code #darken} / {@code #lighten}: the nearest one darker / lighter;</li>
 *   <li>{@code #desaturate[percent]}: that much greyer;</li>
 *   <li>{@code #saturate[r][g][b]}: multiplied by the colour (tinted);</li>
 *   <li>{@code #averagecolor[r][g][b]}: halfway to the colour;</li>
 *   <li>{@code #anglecolor[distance]}: darker the steeper the ground (a slope of 45 degrees and up
 *       is half as bright).</li>
 * </ul>
 * Colours are the game's map colours; the choice keeps to the player's //gtexture when set. A
 * block without a colour, or with nothing nearer, stays as it is.
 */
public class ShadePattern implements Pattern {

    public enum Op { DARKEN, LIGHTEN, DESATURATE, SATURATE, AVERAGE, ANGLE }

    private final Op op;
    private final int color;
    private final double amount;
    private final PatternParser.BlockResolver resolver;
    private final Map<String, Block> resolved = new ConcurrentHashMap<>();
    private final SlopeMask slope;
    private volatile WorldAccess slopeWorld;

    /** {@code color} for SATURATE / AVERAGE; {@code amount}: DESATURATE's fraction. */
    public ShadePattern(Op op, int color, double amount, PatternParser.BlockResolver resolver) {
        this.op = op;
        this.color = color;
        this.amount = amount;
        this.resolver = resolver;
        this.slope = op == Op.ANGLE ? new SlopeMask(SlopeMask.Kind.ANGLE, 0, Double.MAX_VALUE, false) : null;
    }

    @Override
    public String getId() {
        return op.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public boolean readsCurrentBlock() {
        return true;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (currentBlock == null || currentBlock.getId() == null) return null;
        String current = PlatformBlockInfo.namespaced(currentBlock.getId());
        final int c = PlatformBlockInfo.get().colorOf(current);
        if (c < 0) return null;
        String player = ctx != null && ctx.getPlayer() != null ? ctx.getPlayer().getUniqueId().toString() : null;
        String id;
        switch (op) {
            case DARKEN: {
                final double lum = BlockColors.luminance(c);
                id = BlockColors.nearest(c, col -> BlockColors.luminance(col) < lum - 1, player);
                break;
            }
            case LIGHTEN: {
                final double lum = BlockColors.luminance(c);
                id = BlockColors.nearest(c, col -> BlockColors.luminance(col) > lum + 1, player);
                break;
            }
            case DESATURATE: {
                double l = 0.3 * BlockColors.r(c) + 0.6 * BlockColors.g(c) + 0.1 * BlockColors.b(c);
                int target = BlockColors.rgb(BlockColors.r(c) + amount * (l - BlockColors.r(c)),
                    BlockColors.g(c) + amount * (l - BlockColors.g(c)), BlockColors.b(c) + amount * (l - BlockColors.b(c)));
                id = BlockColors.nearest(target, null, player);
                break;
            }
            case SATURATE:
                id = BlockColors.nearest(BlockColors.rgb(BlockColors.r(c) * BlockColors.r(color) / 255.0,
                    BlockColors.g(c) * BlockColors.g(color) / 255.0, BlockColors.b(c) * BlockColors.b(color) / 255.0), null, player);
                break;
            case AVERAGE:
                id = BlockColors.nearest(BlockColors.rgb((BlockColors.r(c) + BlockColors.r(color)) / 2.0,
                    (BlockColors.g(c) + BlockColors.g(color)) / 2.0, (BlockColors.b(c) + BlockColors.b(color)) / 2.0), null, player);
                break;
            default: {
                WorldAccess w = ctx == null ? null : ctx.getWorld();
                if (w == null) return null;
                if (slopeWorld != w) {
                    synchronized (this) {
                        if (slopeWorld != w) {
                            MaskBinding.bind(slope, w, null, null);
                            slopeWorld = w;
                        }
                    }
                }
                double f = 1 - Math.min(1, slope.value(pos.getX(), pos.getY(), pos.getZ())) * 0.5;
                id = BlockColors.nearest(BlockColors.rgb(BlockColors.r(c) * f, BlockColors.g(c) * f, BlockColors.b(c) * f), null, player);
            }
        }
        if (id == null || id.equals(current)) return null;
        Block b = resolved.get(id);
        if (b == null) {
            try {
                b = resolver.resolve(id);
            } catch (RuntimeException e) {
                return null;
            }
            if (b == null) return null;
            resolved.put(id, b);
        }
        return b;
    }

    @Override
    public String toString() {
        return "#" + getId();
    }
}
